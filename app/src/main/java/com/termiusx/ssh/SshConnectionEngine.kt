package com.termiusx.ssh

import android.content.Context
import android.util.Base64
import com.termiusx.data.local.ProxyType
import com.termiusx.data.repository.ResolvedHostConfig
import com.termiusx.data.repository.VaultRepository
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.ProxyHTTP
import com.jcraft.jsch.ProxySOCKS5
import com.jcraft.jsch.Session
import com.jcraft.jsch.UIKeyboardInteractive
import com.jcraft.jsch.UserInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest

data class HostKeyVerificationPrompt(
    val hostAddress: String,
    val port: Int,
    val keyType: String,
    val fingerprintSha256: String,
    val publicKeyBase64: String,
    val isMismatchWarning: Boolean,
    val previousFingerprint: String? = null,
    val decision: CompletableDeferred<Boolean> = CompletableDeferred()
)

interface ConnectionTransport {
    val inputStream: InputStream
    val outputStream: OutputStream
    fun resizePty(cols: Int, rows: Int)
    fun isConnected(): Boolean
    fun close()
}

class SshTransport(
    val sessionsChain: List<Session>,
    val primarySession: Session,
    private val shellChannel: ChannelShell
) : ConnectionTransport {
    override val inputStream: InputStream = shellChannel.inputStream
    override val outputStream: OutputStream = shellChannel.outputStream

    override fun resizePty(cols: Int, rows: Int) {
        runCatching {
            if (shellChannel.isConnected) {
                shellChannel.setPtySize(cols.coerceAtLeast(20), rows.coerceAtLeast(8), cols * 16, rows * 32)
            }
        }
    }

    override fun isConnected(): Boolean = primarySession.isConnected && shellChannel.isConnected

    override fun close() {
        runCatching { shellChannel.disconnect() }
        sessionsChain.asReversed().forEach { session ->
            runCatching { session.disconnect() }
        }
    }
}

class TelnetTransport(
    private val socket: Socket
) : ConnectionTransport {
    override val inputStream: InputStream = socket.getInputStream()
    override val outputStream: OutputStream = socket.getOutputStream()

    override fun resizePty(cols: Int, rows: Int) {
        // Send Telnet NAWS (Negotiate About Window Size) subnegotiation
        runCatching {
            if (!socket.isClosed) {
                val packet = byteArrayOf(
                    255.toByte(), 250.toByte(), 31.toByte(),
                    ((cols shr 8) and 0xFF).toByte(), (cols and 0xFF).toByte(),
                    ((rows shr 8) and 0xFF).toByte(), (rows and 0xFF).toByte(),
                    255.toByte(), 240.toByte()
                )
                outputStream.write(packet)
                outputStream.flush()
            }
        }
    }

    override fun isConnected(): Boolean = socket.isConnected && !socket.isClosed

    override fun close() {
        runCatching { socket.close() }
    }
}

class LocalShellTransport(
    private val process: Process
) : ConnectionTransport {
    override val inputStream: InputStream = process.inputStream
    override val outputStream: OutputStream = process.outputStream

    override fun resizePty(cols: Int, rows: Int) {
        // Standard Android ProcessBuilder pipes do not expose ioctl TIOCSWINSZ without JNI;
        // stty columns/rows hint can be ignored silently to keep prompt clean.
    }

    override fun isConnected(): Boolean = runCatching { process.isAlive }.getOrDefault(false)

    override fun close() {
        runCatching { process.destroy() }
    }
}

object SshConnectionEngine {
    suspend fun openSshSessionChain(
        config: ResolvedHostConfig,
        repository: VaultRepository,
        fallbackThemeId: String,
        onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
        visitedIds: MutableSet<Long> = mutableSetOf()
    ): Pair<List<Session>, Session> = withContext(Dispatchers.IO) {
        SshSecurityInit.ensureInitialized()
        val sessions = mutableListOf<Session>()
        var connectHost = config.host.address.trim()
        var connectPort = config.effectivePort

        // Recursively establish Jump Host (ProxyJump) chain if configured
        val jumpId = config.effectiveJumpHostId
        if (jumpId != null && jumpId != config.host.id && visitedIds.add(config.host.id)) {
            val jumpHostEntity = repository.getHostById(jumpId)
                ?: error("Configured jump host #$jumpId no longer exists.")
            val jumpConfig = repository.resolveHostConfig(jumpHostEntity, fallbackThemeId)
            val (jumpChain, jumpSession) = openSshSessionChain(
                config = jumpConfig,
                repository = repository,
                fallbackThemeId = fallbackThemeId,
                onVerifyHostKey = onVerifyHostKey,
                visitedIds = visitedIds
            )
            sessions.addAll(jumpChain)
            val localForwardedPort = jumpSession.setPortForwardingL(
                "127.0.0.1",
                0,
                connectHost,
                connectPort
            )
            connectHost = "127.0.0.1"
            connectPort = localForwardedPort
        }

        val jsch = JSch()
        if (config.decryptedPrivateKey.isNotBlank()) {
            val passphraseBytes = config.decryptedPassphrase
                .takeIf { it.isNotEmpty() }
                ?.toByteArray(Charsets.UTF_8)
            jsch.addIdentity(
                config.effectiveKeychain?.label ?: "key_${config.host.id}",
                config.decryptedPrivateKey.toByteArray(Charsets.UTF_8),
                config.effectiveKeychain?.publicKey?.takeIf { it.isNotBlank() }?.toByteArray(Charsets.UTF_8),
                passphraseBytes
            )
        }

        val session = jsch.getSession(config.effectiveUsername, connectHost, connectPort)
        if (config.effectivePassword.isNotEmpty()) {
            session.setPassword(config.effectivePassword)
        }

        // Configure HTTP / SOCKS5 proxy on first hop if enabled
        if (config.proxyType != ProxyType.NONE && config.host.proxyHost.isNotBlank()) {
            when (config.proxyType) {
                ProxyType.HTTP -> {
                    val proxy = ProxyHTTP(config.host.proxyHost.trim(), config.host.proxyPort)
                    if (config.host.proxyUsername.isNotBlank()) {
                        proxy.setUserPasswd(config.host.proxyUsername, config.proxyPassword)
                    }
                    session.setProxy(proxy)
                }
                ProxyType.SOCKS5 -> {
                    val proxy = ProxySOCKS5(config.host.proxyHost.trim(), config.host.proxyPort)
                    if (config.host.proxyUsername.isNotBlank()) {
                        proxy.setUserPasswd(config.host.proxyUsername, config.proxyPassword)
                    }
                    session.setProxy(proxy)
                }
                ProxyType.NONE -> Unit
            }
        }

        session.setConfig("PreferredAuthentications", "publickey,keyboard-interactive,password")
        session.setConfig("StrictHostKeyChecking", "yes")
        session.serverAliveInterval = (config.host.keepAliveSeconds.coerceAtLeast(10)) * 1000
        session.serverAliveCountMax = 3

        session.userInfo = object : UserInfo, UIKeyboardInteractive {
            override fun getPassphrase(): String = config.decryptedPassphrase
            override fun getPassword(): String = config.effectivePassword
            override fun promptPassword(message: String?): Boolean = config.effectivePassword.isNotEmpty()
            override fun promptPassphrase(message: String?): Boolean = config.decryptedPassphrase.isNotEmpty()
            override fun promptYesNo(message: String?): Boolean = false
            override fun showMessage(message: String?) = Unit
            override fun promptKeyboardInteractive(
                destination: String?,
                name: String?,
                instruction: String?,
                prompt: Array<out String>?,
                echo: BooleanArray?
            ): Array<String>? {
                if (prompt == null || config.effectivePassword.isEmpty()) return null
                return Array(prompt.size) { config.effectivePassword }
            }
        }

        session.hostKeyRepository = object : com.jcraft.jsch.HostKeyRepository {
            override fun check(host: String?, key: ByteArray?): Int {
                if (key == null) return com.jcraft.jsch.HostKeyRepository.NOT_INCLUDED
                val fp = computeFingerprint(key)
                val existing = kotlinx.coroutines.runBlocking {
                    repository.findKnownHost(config.host.address.trim(), config.effectivePort)
                }
                return when {
                    existing == null -> {
                        val b64 = Base64.encodeToString(key, Base64.NO_WRAP)
                        val keyType = guessKeyType(key)
                        val prompt = HostKeyVerificationPrompt(
                            hostAddress = config.host.address.trim(),
                            port = config.effectivePort,
                            keyType = keyType,
                            fingerprintSha256 = fp,
                            publicKeyBase64 = b64,
                            isMismatchWarning = false
                        )
                        val accepted = kotlinx.coroutines.runBlocking { onVerifyHostKey(prompt) }
                        if (accepted) {
                            kotlinx.coroutines.runBlocking {
                                repository.trustKnownHost(
                                    address = config.host.address.trim(),
                                    port = config.effectivePort,
                                    keyType = keyType,
                                    fingerprintSha256 = fp,
                                    publicKeyBase64 = b64
                                )
                            }
                            com.jcraft.jsch.HostKeyRepository.OK
                        } else {
                            com.jcraft.jsch.HostKeyRepository.NOT_INCLUDED
                        }
                    }
                    existing.fingerprintSha256 == fp -> com.jcraft.jsch.HostKeyRepository.OK
                    else -> {
                        val b64 = Base64.encodeToString(key, Base64.NO_WRAP)
                        val keyType = guessKeyType(key)
                        val prompt = HostKeyVerificationPrompt(
                            hostAddress = config.host.address.trim(),
                            port = config.effectivePort,
                            keyType = keyType,
                            fingerprintSha256 = fp,
                            publicKeyBase64 = b64,
                            isMismatchWarning = true,
                            previousFingerprint = existing.fingerprintSha256
                        )
                        val accepted = kotlinx.coroutines.runBlocking { onVerifyHostKey(prompt) }
                        if (accepted) {
                            kotlinx.coroutines.runBlocking {
                                repository.trustKnownHost(
                                    address = config.host.address.trim(),
                                    port = config.effectivePort,
                                    keyType = keyType,
                                    fingerprintSha256 = fp,
                                    publicKeyBase64 = b64
                                )
                            }
                            com.jcraft.jsch.HostKeyRepository.OK
                        } else {
                            com.jcraft.jsch.HostKeyRepository.CHANGED
                        }
                    }
                }
            }

            override fun add(hostkey: com.jcraft.jsch.HostKey?, ui: UserInfo?) = Unit
            override fun remove(host: String?, type: String?) = Unit
            override fun remove(host: String?, type: String?, key: ByteArray?) = Unit
            override fun getKnownHostsRepositoryID(): String = "termivault_tofu"
            override fun getHostKey(): Array<com.jcraft.jsch.HostKey> = emptyArray()
            override fun getHostKey(host: String?, type: String?): Array<com.jcraft.jsch.HostKey> = emptyArray()
        }

        try {
            session.connect(15_000)
        } catch (t: Throwable) {
            sessions.asReversed().forEach { runCatching { it.disconnect() } }
            throw t
        }
        sessions.add(session)
        sessions to session
    }

    suspend fun openSshShell(
        config: ResolvedHostConfig,
        repository: VaultRepository,
        fallbackThemeId: String,
        cols: Int,
        rows: Int,
        onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean
    ): SshTransport = withContext(Dispatchers.IO) {
        val (chain, primary) = openSshSessionChain(
            config = config,
            repository = repository,
            fallbackThemeId = fallbackThemeId,
            onVerifyHostKey = onVerifyHostKey
        )
        val channel = try {
            val ch = primary.openChannel("shell") as ChannelShell
            ch.setPty(true)
            ch.setPtyType("xterm-256color", cols.coerceAtLeast(20), rows.coerceAtLeast(8), cols * 16, rows * 32)
            ch.setAgentForwarding(config.host.agentForwarding)
            config.effectiveEnvVars.forEach { (k, v) ->
                val cleanKey = k.replace("[^A-Za-z0-9_]".toRegex(), "")
                if (cleanKey.isNotEmpty()) {
                    runCatching { ch.setEnv(cleanKey, v) }
                }
            }
            ch.connect(10_000)
            ch
        } catch (t: Throwable) {
            chain.asReversed().forEach { runCatching { it.disconnect() } }
            throw t
        }

        config.effectiveStartupSnippet?.let { snippet ->
            val cmd = snippet.command.trimEnd()
            if (cmd.isNotEmpty()) {
                val out = channel.outputStream
                out.write("$cmd\n".toByteArray(Charsets.UTF_8))
                out.flush()
            }
        }

        SshTransport(chain, primary, channel)
    }

    suspend fun openTelnet(
        address: String,
        port: Int
    ): TelnetTransport = withContext(Dispatchers.IO) {
        val socket = Socket()
        socket.connect(InetSocketAddress(address.trim(), port), 12_000)
        socket.tcpNoDelay = true
        TelnetTransport(socket)
    }

    suspend fun openLocalShell(context: Context): LocalShellTransport = withContext(Dispatchers.IO) {
        val pb = ProcessBuilder("/system/bin/sh", "-i")
        pb.directory(context.filesDir)
        pb.redirectErrorStream(true)
        val env = pb.environment()
        env["TERM"] = "xterm-256color"
        env["HOME"] = context.filesDir.absolutePath
        env["PS1"] = "\\u@android:\\w\\$ "
        val process = pb.start()
        LocalShellTransport(process)
    }

    private fun computeFingerprint(keyBlob: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(keyBlob)
        val b64 = Base64.encodeToString(digest, Base64.NO_WRAP or Base64.NO_PADDING)
        return "SHA256:$b64"
    }

    private fun guessKeyType(keyBlob: ByteArray): String {
        val header = runCatching {
            if (keyBlob.size > 4) {
                val len = ((keyBlob[0].toInt() and 0xFF) shl 24) or
                    ((keyBlob[1].toInt() and 0xFF) shl 16) or
                    ((keyBlob[2].toInt() and 0xFF) shl 8) or
                    (keyBlob[3].toInt() and 0xFF)
                if (len in 1..64 && 4 + len <= keyBlob.size) {
                    String(keyBlob, 4, len, Charsets.US_ASCII)
                } else "ssh-key"
            } else "ssh-key"
        }.getOrDefault("ssh-key")
        return header
    }

    fun formatConnectionError(t: Throwable): String {
        val raw = t.message.orEmpty()
        val causeMsg = t.cause?.message.orEmpty()
        val combined = "$raw $causeMsg".lowercase()
        return when {
            t is java.net.UnknownHostException || "unknownhost" in combined ->
                "Cannot resolve hostname. Check server address and DNS."
            t is java.net.SocketTimeoutException || "timeout" in combined || "timed out" in combined ->
                "Connection timed out. Verify host IP, port, and firewall."
            t is java.net.ConnectException || "connection refused" in combined ->
                "Connection refused by remote host."
            "auth fail" in combined || "userauth" in combined ->
                "Authentication failed. Verify username, password, or SSH key."
            "reject hostkey" in combined || "hostkey has been changed" in combined || "host key" in combined ->
                "Host key verification rejected."
            raw.isNotBlank() -> raw
            else -> "Connection failed"
        }
    }
}
