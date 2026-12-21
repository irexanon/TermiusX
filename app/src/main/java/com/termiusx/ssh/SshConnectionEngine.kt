package com.termiusx.ssh

import android.content.Context
import android.util.Base64
import com.termiusx.data.local.KeychainEntryType
import com.termiusx.data.local.ProxyType
import com.termiusx.data.repository.ResolvedHostConfig
import com.termiusx.data.repository.VaultRepository
import com.jcraft.jsch.ChannelExec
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
import java.io.ByteArrayOutputStream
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

data class KeyboardInteractivePrompt(
    val hostLabel: String,
    val title: String,
    val instruction: String,
    val prompts: List<String>,
    val echoFlags: List<Boolean>,
    val response: CompletableDeferred<Array<String>?> = CompletableDeferred()
)

data class RemoteExecResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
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

    override fun resizePty(cols: Int, rows: Int) = Unit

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
        defaultCompression: Boolean = false,
        onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
        onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>? = { null },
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
                defaultCompression = defaultCompression,
                onVerifyHostKey = onVerifyHostKey,
                onKeyboardInteractive = onKeyboardInteractive,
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
        val kc = config.effectiveKeychain
        if (kc != null && kc.entryType == KeychainEntryType.HARDWARE_KEY.name && kc.keystoreAlias.isNotBlank()) {
            jsch.addIdentity(HardwareKeyIdentity(kc.keystoreAlias, kc.label), null)
        } else if (config.decryptedPrivateKey.isNotBlank()) {
            val passphraseBytes = config.decryptedPassphrase
                .takeIf { it.isNotEmpty() }
                ?.toByteArray(Charsets.UTF_8)
            jsch.addIdentity(
                kc?.label ?: "key_${config.host.id}",
                config.decryptedPrivateKey.toByteArray(Charsets.UTF_8),
                kc?.publicKey?.takeIf { it.isNotBlank() }?.toByteArray(Charsets.UTF_8),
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

        if (config.host.compressionEnabled || defaultCompression) {
            session.setConfig("compression.s2c", "zlib@openssh.com,zlib,none")
            session.setConfig("compression.c2s", "zlib@openssh.com,zlib,none")
            session.setConfig("compression_level", "6")
        }

        if (config.host.legacyAlgorithms) {
            session.setConfig(
                "kex",
                "curve25519-sha256,curve25519-sha256@libssh.org,ecdh-sha2-nistp256,diffie-hellman-group14-sha256,diffie-hellman-group14-sha1,diffie-hellman-group1-sha1"
            )
            session.setConfig(
                "server_host_key",
                "ssh-ed25519,ecdsa-sha2-nistp256,rsa-sha2-512,rsa-sha2-256,ssh-rsa"
            )
            session.setConfig(
                "PubkeyAcceptedAlgorithms",
                "ssh-ed25519,ecdsa-sha2-nistp256,rsa-sha2-512,rsa-sha2-256,ssh-rsa"
            )
        }

        session.serverAliveInterval = (config.host.keepAliveSeconds.coerceAtLeast(10)) * 1000
        session.serverAliveCountMax = 3

        var passwordSentViaKbdInt = false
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
                if (prompt == null || prompt.isEmpty()) return emptyArray()
                // Single plain password challenge can auto-fill saved password once;
                // 2FA / OTP / multi-prompt challenges always prompt user interactively.
                val isSinglePasswordPrompt = prompt.size == 1 &&
                    !passwordSentViaKbdInt &&
                    config.effectivePassword.isNotEmpty() &&
                    prompt[0].lowercase().contains("password") &&
                    !prompt[0].lowercase().contains("verification") &&
                    !prompt[0].lowercase().contains("otp") &&
                    !prompt[0].lowercase().contains("code") &&
                    !prompt[0].lowercase().contains("token")
                if (isSinglePasswordPrompt) {
                    passwordSentViaKbdInt = true
                    return arrayOf(config.effectivePassword)
                }
                val interactivePrompt = KeyboardInteractivePrompt(
                    hostLabel = config.host.label.ifBlank { config.host.address },
                    title = name?.takeIf { it.isNotBlank() } ?: "Authentication Challenge",
                    instruction = instruction.orEmpty(),
                    prompts = prompt.map { it },
                    echoFlags = prompt.indices.map { i -> echo?.getOrNull(i) ?: false }
                )
                return kotlinx.coroutines.runBlocking { onKeyboardInteractive(interactivePrompt) }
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

        val timeoutMs = (config.host.connectTimeoutSec.coerceIn(5, 120)) * 1000
        try {
            session.connect(timeoutMs)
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
        defaultCompression: Boolean = false,
        onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
        onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>? = { null }
    ): SshTransport = withContext(Dispatchers.IO) {
        val (chain, primary) = openSshSessionChain(
            config = config,
            repository = repository,
            fallbackThemeId = fallbackThemeId,
            defaultCompression = defaultCompression,
            onVerifyHostKey = onVerifyHostKey,
            onKeyboardInteractive = onKeyboardInteractive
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
            val vars = SshConfigParser.extractSnippetVariables(snippet.command)
            if (vars.isEmpty()) {
                val cmd = snippet.command.trimEnd()
                if (cmd.isNotEmpty()) {
                    val out = channel.outputStream
                    out.write("$cmd\n".toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            }
        }
        SshTransport(chain, primary, channel)
    }

    /**
     * Executes a one-shot command on a remote SSH host via ChannelExec (used for multi-host snippet runner).
     */
    suspend fun execCommandOnHost(
        config: ResolvedHostConfig,
        repository: VaultRepository,
        fallbackThemeId: String,
        command: String,
        defaultCompression: Boolean = false,
        onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
        onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>? = { null }
    ): RemoteExecResult = withContext(Dispatchers.IO) {
        val (chain, primary) = openSshSessionChain(
            config = config,
            repository = repository,
            fallbackThemeId = fallbackThemeId,
            defaultCompression = defaultCompression,
            onVerifyHostKey = onVerifyHostKey,
            onKeyboardInteractive = onKeyboardInteractive
        )
        try {
            val channel = primary.openChannel("exec") as ChannelExec
            channel.setCommand(command)
            val stdoutBuf = ByteArrayOutputStream()
            val stderrBuf = ByteArrayOutputStream()
            channel.outputStream = stdoutBuf
            channel.setErrStream(stderrBuf)
            val input = channel.inputStream
            channel.connect(10_000)
            val readBuf = ByteArray(4096)
            while (true) {
                val n = input.read(readBuf)
                if (n > 0) {
                    stdoutBuf.write(readBuf, 0, n)
                } else if (channel.isClosed) {
                    break
                } else {
                    Thread.sleep(40)
                }
            }
            val exitCode = channel.exitStatus
            channel.disconnect()
            RemoteExecResult(
                exitCode = exitCode,
                stdout = stdoutBuf.toString(Charsets.UTF_8.name()),
                stderr = stderrBuf.toString(Charsets.UTF_8.name())
            )
        } finally {
            chain.asReversed().forEach { runCatching { it.disconnect() } }
        }
    }

    /**
     * Appends an OpenSSH public key safely into ~/.ssh/authorized_keys on the target host (ssh-copy-id).
     */
    suspend fun exportPublicKeyToHost(
        publicKeyOpenSsh: String,
        config: ResolvedHostConfig,
        repository: VaultRepository,
        fallbackThemeId: String,
        onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
        onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>? = { null }
    ): RemoteExecResult {
        val cleaned = publicKeyOpenSsh.trim().replace("\n", "").replace("\r", "")
        require(cleaned.isNotBlank()) { "Public key is empty" }
        val b64Key = Base64.encodeToString(cleaned.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val cmd = """
            umask 077 && mkdir -p ~/.ssh && chmod 700 ~/.ssh &&
            KEY="$(printf '%s' '$b64Key' | base64 -d)" &&
            touch ~/.ssh/authorized_keys && chmod 600 ~/.ssh/authorized_keys &&
            (grep -qxF "${'$'}KEY" ~/.ssh/authorized_keys || printf '%s\n' "${'$'}KEY" >> ~/.ssh/authorized_keys)
        """.trimIndent().replace("\n", " ")
        return execCommandOnHost(
            config = config,
            repository = repository,
            fallbackThemeId = fallbackThemeId,
            command = cmd,
            onVerifyHostKey = onVerifyHostKey,
            onKeyboardInteractive = onKeyboardInteractive
        )
    }

    suspend fun openTelnet(
        address: String,
        port: Int,
        timeoutSec: Int = 12
    ): TelnetTransport = withContext(Dispatchers.IO) {
        val socket = Socket()
        socket.connect(InetSocketAddress(address.trim(), port), timeoutSec.coerceIn(5, 60) * 1000)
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
        return runCatching {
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
                "Authentication failed. Verify username, password, 2FA code, or SSH key."
            "reject hostkey" in combined || "hostkey has been changed" in combined || "host key" in combined ->
                "Host key verification rejected."
            "algorithm negotiation fail" in combined ->
                "SSH algorithm mismatch. Try enabling Legacy Algorithms in host settings."
            raw.isNotBlank() -> raw
            else -> "Connection failed"
        }
    }
}
