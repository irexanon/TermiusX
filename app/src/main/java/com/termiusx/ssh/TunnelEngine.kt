package com.termiusx.ssh

import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.local.PortForwardType
import com.jcraft.jsch.ChannelDirectTCPIP
import com.jcraft.jsch.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
    private val socksJob: Job? = null
) {
    fun isRunning(): Boolean = primarySession.isConnected && (socksServerSocket == null || !socksServerSocket.isClosed)

    fun stop() {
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

    fun startTunnel(
        rule: PortForwardEntity,
        sessionsChain: List<Session>,
        primarySession: Session
    ): ActiveTunnelHandle {
        val type = runCatching { PortForwardType.valueOf(rule.type) }.getOrDefault(PortForwardType.LOCAL)
        return when (type) {
            PortForwardType.LOCAL -> {
                primarySession.setPortForwardingL(
                    rule.bindHost.ifBlank { "127.0.0.1" },
                    rule.bindPort,
                    rule.targetHost,
                    rule.targetPort
                )
                ActiveTunnelHandle(rule, sessionsChain, primarySession)
            }
            PortForwardType.REMOTE -> {
                primarySession.setPortForwardingR(
                    rule.bindHost.ifBlank { "127.0.0.1" },
                    rule.bindPort,
                    rule.targetHost,
                    rule.targetPort
                )
                ActiveTunnelHandle(rule, sessionsChain, primarySession)
            }
            PortForwardType.DYNAMIC -> {
                val bindAddr = InetAddress.getByName(rule.bindHost.ifBlank { "127.0.0.1" })
                val server = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(bindAddr, rule.bindPort), 32)
                }
                val job = scope.launch {
                    while (isActive && !server.isClosed && primarySession.isConnected) {
                        val client = runCatching { server.accept() }.getOrNull() ?: break
                        launch { handleSocks5Client(client, primarySession) }
                    }
                }
                ActiveTunnelHandle(rule, sessionsChain, primarySession, server, job)
            }
        }
    }

    private fun handleSocks5Client(client: Socket, session: Session) {
        try {
            client.use { sock ->
                val inp = sock.getInputStream()
                val out = sock.getOutputStream()
                val ver = inp.read()
                if (ver != 0x05) return
                val nMethods = inp.read()
                if (nMethods <= 0) return
                val methods = ByteArray(nMethods)
                inp.readFullyCompat(methods)
                // Accept NO AUTH (0x00)
                out.write(byteArrayOf(0x05, 0x00))
                out.flush()

                // Request header: VER CMD RSV ATYP
                val reqHead = ByteArray(4)
                inp.readFullyCompat(reqHead)
                if (reqHead[1].toInt() != 0x01) {
                    // Only CONNECT supported
                    out.write(byteArrayOf(0x05, 0x07, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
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
                    else -> return
                }
                val portBytes = ByteArray(2)
                inp.readFullyCompat(portBytes)
                val targetPort = ((portBytes[0].toInt() and 0xFF) shl 8) or (portBytes[1].toInt() and 0xFF)

                val channel = session.openChannel("direct-tcpip") as ChannelDirectTCPIP
                channel.setHost(targetHost)
                channel.setPort(targetPort)
                channel.connect(10_000)

                // Reply success
                out.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                out.flush()

                val chIn = channel.inputStream
                val chOut = channel.outputStream
                val pumpUp = Thread {
                    pipeStreams(inp, chOut)
                    runCatching { channel.disconnect() }
                }
                pumpUp.start()
                pipeStreams(chIn, out)
                runCatching { channel.disconnect() }
                runCatching { pumpUp.join(500) }
            }
        } catch (_: Throwable) {
            // Client closed or unreachable
        }
    }

    private fun InputStream.readFullyCompat(buf: ByteArray) {
        var offset = 0
        while (offset < buf.size) {
            val read = read(buf, offset, buf.size - offset)
            if (read <= 0) throw java.io.EOFException("Unexpected EOF")
            offset += read
        }
    }

    private fun pipeStreams(src: InputStream, dst: OutputStream) {
        val buf = ByteArray(8192)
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
