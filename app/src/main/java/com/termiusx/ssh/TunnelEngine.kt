package com.termiusx.ssh

import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.local.PortForwardType
import com.jcraft.jsch.ChannelDirectTCPIP
import com.jcraft.jsch.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

class ActiveTunnelHandle(
    val rule: PortForwardEntity,
    private val sessionsChain: List<Session>,
    private val primarySession: Session,
    private val socksServerSocket: ServerSocket? = null,
    private val socksJob: Job? = null,
    private val monitorJob: Job? = null
) {
    fun isRunning(): Boolean = primarySession.isConnected && (socksServerSocket == null || !socksServerSocket.isClosed)

    fun stop() {
        monitorJob?.cancel()
        runCatching {
            val effBindHost = rule.bindHost.ifBlank { "127.0.0.1" }
            val type = PortForwardType.valueOf(rule.type)
            when (type) {
                PortForwardType.LOCAL -> primarySession.delPortForwardingL(effBindHost, rule.bindPort)
                PortForwardType.REMOTE -> primarySession.delPortForwardingR(effBindHost, rule.bindPort)
                PortForwardType.DYNAMIC -> {
                    socksJob?.cancel()
                    socksServerSocket?.close()
                }
            }
        }
        sessionsChain.asReversed().forEach { runCatching { it.disconnect() } }
    }
}

object TunnelEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun isLoopbackBindHost(bindHost: String): Boolean {
        val trimmed = bindHost.trim().lowercase()
        return trimmed.isEmpty() ||
            trimmed == "127.0.0.1" ||
            trimmed == "localhost" ||
            trimmed == "::1" ||
            trimmed == "[::1]" ||
            trimmed == "0:0:0:0:0:0:0:1"
    }

    fun startTunnel(
        rule: PortForwardEntity,
        sessionsChain: List<Session>,
        primarySession: Session,
        onSessionDropped: () -> Unit = {}
    ): ActiveTunnelHandle {
        val type = runCatching { PortForwardType.valueOf(rule.type) }.getOrDefault(PortForwardType.LOCAL)
        var socksServer: ServerSocket? = null
        var socksJob: Job? = null

        try {
            when (type) {
                PortForwardType.LOCAL -> {
                    primarySession.setPortForwardingL(
                        rule.bindHost.ifBlank { "127.0.0.1" },
                        rule.bindPort,
                        rule.targetHost,
                        rule.targetPort
                    )
                }
                PortForwardType.REMOTE -> {
                    primarySession.setPortForwardingR(
                        rule.bindHost.ifBlank { "127.0.0.1" },
                        rule.bindPort,
                        rule.targetHost,
                        rule.targetPort
                    )
                }
                PortForwardType.DYNAMIC -> {
                    val bindAddr = InetAddress.getByName(rule.bindHost.ifBlank { "127.0.0.1" })
                    val server = ServerSocket().apply {
                        reuseAddress = true
                        bind(InetSocketAddress(bindAddr, rule.bindPort), 64)
                    }
                    socksServer = server
                    socksJob = scope.launch {
                        while (isActive && !server.isClosed && primarySession.isConnected) {
                            val client = runCatching { server.accept() }.getOrNull() ?: break
                            launch { handleSocks5Client(client, primarySession) }
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            socksJob?.cancel()
            runCatching { socksServer?.close() }
            throw t
        }

        val monitorJob = scope.launch {
            while (isActive) {
                delay(2500)
                if (!primarySession.isConnected) {
                    socksJob?.cancel()
                    runCatching { socksServer?.close() }
                    onSessionDropped()
                    break
                }
            }
        }

        return ActiveTunnelHandle(rule, sessionsChain, primarySession, socksServer, socksJob, monitorJob)
    }

    private suspend fun handleSocks5Client(client: Socket, session: Session) {
        try {
            client.tcpNoDelay = true
            client.soTimeout = 30_000
            client.use { sock ->
                val inp = sock.getInputStream()
                val out = sock.getOutputStream()

                // Greeting: VER NMETHODS METHODS...
                val ver = inp.read()
                if (ver != 0x05) return
                val nMethods = inp.read()
                if (nMethods <= 0) return
                val methods = ByteArray(nMethods)
                inp.readFullyCompat(methods)

                val supportsNoAuth = methods.any { (it.toInt() and 0xFF) == 0x00 }
                if (!supportsNoAuth) {
                    out.write(byteArrayOf(0x05, 0xFF.toByte()))
                    out.flush()
                    return
                }
                // Select NO AUTH (0x00)
                out.write(byteArrayOf(0x05, 0x00))
                out.flush()

                // Request header: VER CMD RSV ATYP
                val reqHead = ByteArray(4)
                inp.readFullyCompat(reqHead)
                if (reqHead[0].toInt() != 0x05) return
                if (reqHead[1].toInt() != 0x01) {
                    // Only CONNECT supported -> 0x07 Command not supported
                    sendSocks5Reply(out, 0x07)
                    return
                }
                val atyp = reqHead[3].toInt() and 0xFF
                val targetHost = when (atyp) {
                    0x01 -> {
                        val addr = ByteArray(4)
                        inp.readFullyCompat(addr)
                        InetAddress.getByAddress(addr).hostAddress ?: return
                    }
                    0x03 -> {
                        val len = inp.read()
                        if (len <= 0) return
                        val domain = ByteArray(len)
                        inp.readFullyCompat(domain)
                        String(domain, Charsets.UTF_8)
                    }
                    0x04 -> {
                        val addr = ByteArray(16)
                        inp.readFullyCompat(addr)
                        InetAddress.getByAddress(addr).hostAddress ?: return
                    }
                    else -> {
                        // 0x08 Address type not supported
                        sendSocks5Reply(out, 0x08)
                        return
                    }
                }
                val portBytes = ByteArray(2)
                inp.readFullyCompat(portBytes)
                val targetPort = ((portBytes[0].toInt() and 0xFF) shl 8) or (portBytes[1].toInt() and 0xFF)

                val channel = try {
                    (session.openChannel("direct-tcpip") as ChannelDirectTCPIP).apply {
                        setHost(targetHost)
                        setPort(targetPort)
                        setOrgIPAddress(sock.inetAddress?.hostAddress ?: "127.0.0.1")
                        setOrgPort(sock.port)
                        connect(10_000)
                    }
                } catch (t: Throwable) {
                    val msg = t.message.orEmpty().lowercase()
                    val rep = when {
                        "refused" in msg -> 0x05
                        "unreachable" in msg || "unknownhost" in msg -> 0x04
                        else -> 0x01
                    }
                    sendSocks5Reply(out, rep)
                    return
                }

                // Reply succeeded (0x00)
                sendSocks5Reply(out, 0x00)

                val chIn = channel.inputStream
                val chOut = channel.outputStream
                coroutineScope {
                    val uploadJob = launch(Dispatchers.IO) {
                        pipeStreams(inp, chOut)
                        // Send half-close EOF without killing the channel so remote server finishes its response
                        runCatching { chOut.close() }
                    }
                    try {
                        pipeStreams(chIn, out)
                        runCatching { sock.shutdownOutput() }
                    } finally {
                        uploadJob.cancel()
                        runCatching { channel.disconnect() }
                    }
                }
            }
        } catch (_: Throwable) {
            // Client closed or unreachable
        }
    }

    private fun sendSocks5Reply(out: OutputStream, replyCode: Int) {
        runCatching {
            out.write(byteArrayOf(0x05, replyCode.toByte(), 0x00, 0x01, 0, 0, 0, 0, 0, 0))
            out.flush()
        }
    }

    private fun InputStream.readFullyCompat(buf: ByteArray) {
        var offset = 0
        while (offset < buf.size) {
            val read = read(buf, offset, buf.size - offset)
            if (read <= 0) throw EOFException("Unexpected EOF")
            offset += read
        }
    }

    private fun pipeStreams(src: InputStream, dst: OutputStream) {
        val buf = ByteArray(16384)
        try {
            while (true) {
                val read = src.read(buf)
                if (read <= 0) break
                dst.write(buf, 0, read)
                dst.flush()
            }
        } catch (_: Throwable) {
            // Closed
        }
    }
}
