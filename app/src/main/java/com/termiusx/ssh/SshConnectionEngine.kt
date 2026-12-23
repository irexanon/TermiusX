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
    fun isCleanRemoteExit(): Boolean = false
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
                val safeCols = cols.coerceAtLeast(20)
                val safeRows = rows.coerceAtLeast(8)
                shellChannel.setPtySize(safeCols, safeRows, safeCols * 16, safeRows * 32)
            }
        }
    }

    override fun isConnected(): Boolean = primarySession.isConnected && shellChannel.isConnected

    /**
     * Returns true when the remote shell exited normally (e.g. user typed `exit`)
     * while the underlying SSH TCP transport remained healthy.
     */
    override fun isCleanRemoteExit(): Boolean =
        primarySession.isConnected && (shellChannel.isEOF || shellChannel.exitStatus == 0)

    fun detectRemoteOs(): String? = SshConnectionEngine.detectRemoteOsOnSession(primarySession)

    override fun close() {
        runCatching { shellChannel.disconnect() }
        sessionsChain.asReversed().forEach { session ->
            runCatching { session.disconnect() }
        }
    }
}

/**
 * Stateful RFC 854 / RFC 1073 (NAWS) / RFC 1091 (TTYPE) Telnet IAC stream processor.
 * Properly handles IAC sequences split across TCP chunks, escaped IAC IAC (255 255),
 * and SB ... SE subnegotiations without leaking protocol bytes into the terminal screen.
 */
class TelnetIacProcessor(
    private val terminalType: String = "xterm-256color",
    private val onRequestNaws: () -> Unit = {}
) {
    private enum class State { DATA, IAC, WILL, WONT, DO, DONT, SB, SB_IAC }

    private var state = State.DATA
    private val sbBuffer = ByteArrayOutputStream()

    fun process(buf: ByteArray, len: Int, out: OutputStream): ByteArray {
        val clean = ByteArrayOutputStream(len)
        for (i in 0 until len) {
            val b = buf[i].toInt() and 0xFF
            when (state) {
                State.DATA -> {
                    if (b == 255) { // IAC
                        state = State.IAC
                    } else {
                        clean.write(b)
                    }
                }
                State.IAC -> {
                    when (b) {
                        255 -> { // Escaped literal 0xFF
                            clean.write(255)
                            state = State.DATA
                        }
                        251 -> state = State.WILL
                        252 -> state = State.WONT
                        253 -> state = State.DO
                        254 -> state = State.DONT
                        250 -> { // SB
                            sbBuffer.reset()
                            state = State.SB
                        }
                        else -> state = State.DATA // 2-byte commands (NOP, GA, AYT, etc.)
                    }
                }
                State.DO -> {
                    val replyCmd = when (b) {
                        31, 24, 3 -> 251 // WILL NAWS (31), TTYPE (24), SUPPRESS-GA (3)
                        else -> 252 // WONT
                    }
                    sendIac3(out, replyCmd, b)
                    if (b == 31) onRequestNaws()
                    state = State.DATA
                }
                State.DONT -> {
                    sendIac3(out, 252, b) // WONT
                    state = State.DATA
                }
                State.WILL -> {
                    val replyCmd = when (b) {
                        1, 3 -> 253 // DO ECHO (1), SUPPRESS-GA (3)
                        else -> 254 // DONT
                    }
                    sendIac3(out, replyCmd, b)
                    state = State.DATA
                }
                State.WONT -> {
                    sendIac3(out, 254, b) // DONT
                    state = State.DATA
                }
                State.SB -> {
                    if (b == 255) {
                        state = State.SB_IAC
                    } else if (sbBuffer.size() < 512) {
                        sbBuffer.write(b)
                    }
                }
                State.SB_IAC -> {
                    when (b) {
                        240 -> { // SE - end of subnegotiation
                            handleSubnegotiation(sbBuffer.toByteArray(), out)
                            sbBuffer.reset()
                            state = State.DATA
                        }
                        255 -> { // Escaped 255 inside SB
                            if (sbBuffer.size() < 512) sbBuffer.write(255)
                            state = State.SB
                        }
                        else -> state = State.DATA
                    }
                }
            }
        }
        return clean.toByteArray()
    }

    private fun handleSubnegotiation(payload: ByteArray, out: OutputStream) {
        // RFC 1091: IAC SB TTYPE (24) SEND (1) IAC SE -> IAC SB TTYPE (24) IS (0) <TERM> IAC SE
        if (payload.size >= 2 && (payload[0].toInt() and 0xFF) == 24 && (payload[1].toInt() and 0xFF) == 1) {
            val termBytes = terminalType.ifBlank { "xterm-256color" }.toByteArray(Charsets.US_ASCII)
            val reply = ByteArrayOutputStream().apply {
                write(255); write(250); write(24); write(0)
                write(termBytes)
                write(255); write(240)
            }.toByteArray()
            runCatching {
                synchronized(out) {
                    out.write(reply)
                    out.flush()
                }
            }
        }
    }

    private fun sendIac3(out: OutputStream, cmd: Int, opt: Int) {
        runCatching {
            synchronized(out) {
                out.write(byteArrayOf(255.toByte(), cmd.toByte(), opt.toByte()))
                out.flush()
            }
        }
    }
}

class TelnetTransport(
    private val socket: Socket
) : ConnectionTransport {
    override val inputStream: InputStream = socket.getInputStream()
    override val outputStream: OutputStream = socket.getOutputStream()

    @Volatile
    private var lastCols: Int = 80
    @Volatile
    private var lastRows: Int = 24

    fun sendCurrentNaws() = resizePty(lastCols, lastRows)

    override fun resizePty(cols: Int, rows: Int) {
        lastCols = cols.coerceIn(20, 240)
        lastRows = rows.coerceIn(8, 120)
        runCatching {
            if (!socket.isClosed) {
                val packet = byteArrayOf(
                    255.toByte(), 250.toByte(), 31.toByte(),
                    ((lastCols shr 8) and 0xFF).toByte(), (lastCols and 0xFF).toByte(),
                    ((lastRows shr 8) and 0xFF).toByte(), (lastRows and 0xFF).toByte(),
                    255.toByte(), 240.toByte()
                )
                synchronized(outputStream) {
                    outputStream.write(packet)
                    outputStream.flush()
                }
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

    private fun isProcessAliveCompat(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            runCatching { process.isAlive }.getOrDefault(false)
        } else {
            try {
                process.exitValue()
                false
            } catch (_: IllegalThreadStateException) {
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    override fun isConnected(): Boolean = isProcessAliveCompat()

    override fun isCleanRemoteExit(): Boolean = true

    override fun close() {
        runCatching { outputStream.close() }
        runCatching { inputStream.close() }
        runCatching { process.destroy() }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            runCatching {
                if (process.isAlive) {
                    process.destroyForcibly()
                }
            }
        }
    }
}

object SshConnectionEngine {

    suspend fun openSshSessionChain(
        config: ResolvedHostConfig,
        repository: VaultRepository,
        fallbackThemeId: String,
        defaultCompression: Boolean = false,
        defaultKeepAliveIntervalSec: Int = 60,
        defaultKeepAliveMaxCount: Int = 3,
        onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
        onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>? = { null },
        onBannerMessage: (String) -> Unit = {},
        visitedIds: MutableSet<Long> = mutableSetOf()
    ): Pair<List<Session>, Session> = withContext(Dispatchers.IO) {
        SshSecurityInit.ensureInitialized()
        val sessions = mutableListOf<Session>()
        try {
            var connectHost = config.host.address.trim()
            require(connectHost.isNotBlank()) { "Host address cannot be empty." }
            var connectPort = config.effectivePort

            if (config.host.id > 0 && !visitedIds.add(config.host.id)) {
                error("Circular Jump Host configuration detected for '${config.host.label.ifBlank { connectHost }}'.")
            }

            // Recursively establish Jump Host (ProxyJump) chain if configured
            val jumpId = config.effectiveJumpHostId
            if (jumpId != null && jumpId != config.host.id) {
                if (jumpId in visitedIds) {
                    error("Circular Jump Host loop detected (host #$jumpId).")
                }
                val jumpHostEntity = repository.getHostById(jumpId)
                    ?: error("Configured jump host #$jumpId no longer exists.")
                val jumpConfig = repository.resolveHostConfig(jumpHostEntity, fallbackThemeId)
                val (jumpChain, jumpSession) = openSshSessionChain(
                    config = jumpConfig,
                    repository = repository,
                    fallbackThemeId = fallbackThemeId,
                    defaultCompression = defaultCompression,
                    defaultKeepAliveIntervalSec = defaultKeepAliveIntervalSec,
                    defaultKeepAliveMaxCount = defaultKeepAliveMaxCount,
                    onVerifyHostKey = onVerifyHostKey,
                    onKeyboardInteractive = onKeyboardInteractive,
                    onBannerMessage = onBannerMessage,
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
                val privBytes = config.decryptedPrivateKey.toByteArray(Charsets.UTF_8)
                var passphraseBytes = config.decryptedPassphrase
                    .takeIf { it.isNotEmpty() }
                    ?.toByteArray(Charsets.UTF_8)

                // If the key is encrypted and no passphrase is stored, prompt interactively like Termius
                val probeKey = runCatching { com.jcraft.jsch.KeyPair.load(jsch, privBytes, null) }.getOrNull()
                if (probeKey != null) {
                    val needsPass = probeKey.isEncrypted &&
                        (passphraseBytes == null || !probeKey.decrypt(passphraseBytes))
                    probeKey.dispose()
                    if (needsPass) {
                        val prompt = KeyboardInteractivePrompt(
                            hostLabel = config.host.label.ifBlank { config.host.address },
                            title = "SSH Key Passphrase",
                            instruction = "Enter passphrase for key '${kc?.label ?: "SSH Key"}'",
                            prompts = listOf("Passphrase: "),
                            echoFlags = listOf(false)
                        )
                        val entered = onKeyboardInteractive(prompt)?.firstOrNull()
                        if (!entered.isNullOrEmpty()) {
                            passphraseBytes = entered.toByteArray(Charsets.UTF_8)
                        }
                    }
                }

                // Pass null for publicKey so JSch derives it reliably across OpenSSH, PEM, and PuTTY PPK
                jsch.addIdentity(
                    kc?.label ?: "key_${config.host.id}",
                    privBytes,
                    null,
                    passphraseBytes
                )
            }

            val session = jsch.getSession(config.effectiveUsername, connectHost, connectPort)
            if (config.effectivePassword.isNotEmpty()) {
                session.setPassword(config.effectivePassword.toByteArray(Charsets.UTF_8))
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
            session.setConfig("MaxAuthTries", "6")

            if (config.host.compressionEnabled || defaultCompression) {
                session.setConfig("compression.s2c", "zlib@openssh.com,zlib,none")
                session.setConfig("compression.c2s", "zlib@openssh.com,zlib,none")
                session.setConfig("compression_level", "6")
            }

            if (config.host.legacyAlgorithms) {
                session.setConfig(
                    "kex",
                    "curve25519-sha256,curve25519-sha256@libssh.org,ecdh-sha2-nistp256,ecdh-sha2-nistp384,ecdh-sha2-nistp521,diffie-hellman-group-exchange-sha256,diffie-hellman-group16-sha512,diffie-hellman-group14-sha256,diffie-hellman-group14-sha1,diffie-hellman-group-exchange-sha1,diffie-hellman-group1-sha1"
                )
                session.setConfig(
                    "server_host_key",
                    "ssh-ed25519,ecdsa-sha2-nistp256,ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,rsa-sha2-512,rsa-sha2-256,ssh-rsa"
                )
                session.setConfig(
                    "PubkeyAcceptedAlgorithms",
                    "ssh-ed25519,ecdsa-sha2-nistp256,ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,rsa-sha2-512,rsa-sha2-256,ssh-rsa"
                )
                session.setConfig(
                    "cipher.s2c",
                    "chacha20-poly1305@openssh.com,aes128-gcm@openssh.com,aes256-gcm@openssh.com,aes128-ctr,aes192-ctr,aes256-ctr,aes128-cbc,aes192-cbc,aes256-cbc,3des-cbc"
                )
                session.setConfig(
                    "cipher.c2s",
                    "chacha20-poly1305@openssh.com,aes128-gcm@openssh.com,aes256-gcm@openssh.com,aes128-ctr,aes192-ctr,aes256-ctr,aes128-cbc,aes192-cbc,aes256-cbc,3des-cbc"
                )
                session.setConfig(
                    "mac.s2c",
                    "hmac-sha2-256-etm@openssh.com,hmac-sha2-512-etm@openssh.com,hmac-sha2-256,hmac-sha2-512,hmac-sha1,hmac-sha1-96,hmac-md5"
                )
                session.setConfig(
                    "mac.c2s",
                    "hmac-sha2-256-etm@openssh.com,hmac-sha2-512-etm@openssh.com,hmac-sha2-256,hmac-sha2-512,hmac-sha1,hmac-sha1-96,hmac-md5"
                )
            } else {
                // Match Termius FilterUnstableKexMethodsUseCase: exclude oversized unstable PQC KEX
                // methods that stall behind certain mobile NAT/firewalls while prioritizing Curve25519 + ECDH.
                session.setConfig(
                    "kex",
                    "curve25519-sha256,curve25519-sha256@libssh.org,ecdh-sha2-nistp256,ecdh-sha2-nistp384,ecdh-sha2-nistp521,diffie-hellman-group-exchange-sha256,diffie-hellman-group16-sha512,diffie-hellman-group18-sha512,diffie-hellman-group14-sha256"
                )
                session.setConfig(
                    "server_host_key",
                    "ssh-ed25519,ecdsa-sha2-nistp256,ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,rsa-sha2-512,rsa-sha2-256"
                )
                session.setConfig(
                    "PubkeyAcceptedAlgorithms",
                    "ssh-ed25519,ecdsa-sha2-nistp256,ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,rsa-sha2-512,rsa-sha2-256"
                )
                session.setConfig(
                    "cipher.s2c",
                    "chacha20-poly1305@openssh.com,aes128-gcm@openssh.com,aes256-gcm@openssh.com,aes128-ctr,aes192-ctr,aes256-ctr"
                )
                session.setConfig(
                    "cipher.c2s",
                    "chacha20-poly1305@openssh.com,aes128-gcm@openssh.com,aes256-gcm@openssh.com,aes128-ctr,aes192-ctr,aes256-ctr"
                )
                session.setConfig(
                    "mac.s2c",
                    "hmac-sha2-256-etm@openssh.com,hmac-sha2-512-etm@openssh.com,hmac-sha2-256,hmac-sha2-512"
                )
                session.setConfig(
                    "mac.c2s",
                    "hmac-sha2-256-etm@openssh.com,hmac-sha2-512-etm@openssh.com,hmac-sha2-256,hmac-sha2-512"
                )
            }

            // Respect both host-level and global keep-alive preferences (0 disables keep-alive)
            val effectiveKeepAliveSec = when {
                config.host.keepAliveSeconds > 0 -> config.host.keepAliveSeconds
                defaultKeepAliveIntervalSec > 0 -> defaultKeepAliveIntervalSec
                else -> 0
            }
            if (effectiveKeepAliveSec > 0) {
                session.serverAliveInterval = effectiveKeepAliveSec.coerceIn(5, 3600) * 1000
                session.serverAliveCountMax = defaultKeepAliveMaxCount.coerceIn(1, 20)
            } else {
                session.serverAliveInterval = 0
            }

            var dynamicPassword = config.effectivePassword
            var dynamicPassphrase = config.decryptedPassphrase
            // session.setPassword(...) already tries config.effectivePassword once before calling promptPassword
            var triedSavedPassword = config.effectivePassword.isNotEmpty()
            var triedSavedPassphrase = false
            var passwordSentViaKbdInt = false
            val hostDisplay = config.host.label.ifBlank { config.host.address }

            session.userInfo = object : UserInfo, UIKeyboardInteractive {
                override fun getPassphrase(): String = dynamicPassphrase
                override fun getPassword(): String = dynamicPassword

                override fun promptPassword(message: String?): Boolean {
                    if (!triedSavedPassword && dynamicPassword.isNotEmpty()) {
                        triedSavedPassword = true
                        return true
                    }
                    // Interactive password fallback (just like Termius when password is missing or rejected)
                    val interactivePrompt = KeyboardInteractivePrompt(
                        hostLabel = hostDisplay,
                        title = "Password Authentication",
                        instruction = message?.takeIf { it.isNotBlank() }
                            ?: "Enter password for ${config.effectiveUsername}@${config.host.address}",
                        prompts = listOf("Password: "),
                        echoFlags = listOf(false)
                    )
                    val answer = kotlinx.coroutines.runBlocking { onKeyboardInteractive(interactivePrompt) }
                    val entered = answer?.firstOrNull() ?: return false
                    dynamicPassword = entered
                    return true
                }

                override fun promptPassphrase(message: String?): Boolean {
                    if (!triedSavedPassphrase && dynamicPassphrase.isNotEmpty()) {
                        triedSavedPassphrase = true
                        return true
                    }
                    val interactivePrompt = KeyboardInteractivePrompt(
                        hostLabel = hostDisplay,
                        title = "SSH Key Passphrase",
                        instruction = message?.takeIf { it.isNotBlank() } ?: "Enter passphrase for private key",
                        prompts = listOf("Passphrase: "),
                        echoFlags = listOf(false)
                    )
                    val answer = kotlinx.coroutines.runBlocking { onKeyboardInteractive(interactivePrompt) }
                    val entered = answer?.firstOrNull() ?: return false
                    dynamicPassphrase = entered
                    return true
                }

                override fun promptYesNo(message: String?): Boolean = false

                override fun showMessage(message: String?) {
                    if (!message.isNullOrBlank()) {
                        onBannerMessage(message)
                    }
                }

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
                    val p0Lower = prompt[0].lowercase()
                    val isSinglePasswordPrompt = prompt.size == 1 &&
                        !passwordSentViaKbdInt &&
                        dynamicPassword.isNotEmpty() &&
                        p0Lower.contains("password") &&
                        !p0Lower.contains("verification") &&
                        !p0Lower.contains("otp") &&
                        !p0Lower.contains("code") &&
                        !p0Lower.contains("token") &&
                        !p0Lower.contains("authenticator")
                    if (isSinglePasswordPrompt) {
                        passwordSentViaKbdInt = true
                        return arrayOf(dynamicPassword)
                    }
                    val interactivePrompt = KeyboardInteractivePrompt(
                        hostLabel = hostDisplay,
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
                    val targetAddr = config.host.address.trim()
                    val targetPort = config.effectivePort
                    val existing = kotlinx.coroutines.runBlocking {
                        repository.findKnownHost(targetAddr, targetPort)
                    }
                    return when {
                        existing == null -> {
                            val b64 = Base64.encodeToString(key, Base64.NO_WRAP)
                            val keyType = guessKeyType(key)
                            val prompt = HostKeyVerificationPrompt(
                                hostAddress = targetAddr,
                                port = targetPort,
                                keyType = keyType,
                                fingerprintSha256 = fp,
                                publicKeyBase64 = b64,
                                isMismatchWarning = false
                            )
                            val accepted = kotlinx.coroutines.runBlocking { onVerifyHostKey(prompt) }
                            if (accepted) {
                                kotlinx.coroutines.runBlocking {
                                    repository.trustKnownHost(
                                        address = targetAddr,
                                        port = targetPort,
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
                                hostAddress = targetAddr,
                                port = targetPort,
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
                                        address = targetAddr,
                                        port = targetPort,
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
            session.connect(timeoutMs)
            sessions.add(session)
            sessions to session
        } catch (t: Throwable) {
            sessions.asReversed().forEach { runCatching { it.disconnect() } }
            throw t
        }
    }

    suspend fun openSshShell(
        config: ResolvedHostConfig,
        repository: VaultRepository,
        fallbackThemeId: String,
        cols: Int,
        rows: Int,
        terminalType: String = "xterm-256color",
        defaultCompression: Boolean = false,
        defaultKeepAliveIntervalSec: Int = 60,
        defaultKeepAliveMaxCount: Int = 3,
        onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
        onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>? = { null },
        onBannerMessage: (String) -> Unit = {}
    ): SshTransport = withContext(Dispatchers.IO) {
        val (chain, primary) = openSshSessionChain(
            config = config,
            repository = repository,
            fallbackThemeId = fallbackThemeId,
            defaultCompression = defaultCompression,
            defaultKeepAliveIntervalSec = defaultKeepAliveIntervalSec,
            defaultKeepAliveMaxCount = defaultKeepAliveMaxCount,
            onVerifyHostKey = onVerifyHostKey,
            onKeyboardInteractive = onKeyboardInteractive,
            onBannerMessage = onBannerMessage
        )
        val channel = try {
            val ch = primary.openChannel("shell") as ChannelShell
            val safeCols = cols.coerceAtLeast(20)
            val safeRows = rows.coerceAtLeast(8)
            val term = terminalType.ifBlank { "xterm-256color" }
            ch.setPty(true)
            ch.setPtyType(term, safeCols, safeRows, safeCols * 16, safeRows * 32)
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
                    out.write("$cmd\r".toByteArray(Charsets.UTF_8))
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
        defaultKeepAliveIntervalSec: Int = 60,
        defaultKeepAliveMaxCount: Int = 3,
        timeoutMs: Long = 120_000L,
        onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
        onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>? = { null }
    ): RemoteExecResult = withContext(Dispatchers.IO) {
        val (chain, primary) = openSshSessionChain(
            config = config,
            repository = repository,
            fallbackThemeId = fallbackThemeId,
            defaultCompression = defaultCompression,
            defaultKeepAliveIntervalSec = defaultKeepAliveIntervalSec,
            defaultKeepAliveMaxCount = defaultKeepAliveMaxCount,
            onVerifyHostKey = onVerifyHostKey,
            onKeyboardInteractive = onKeyboardInteractive
        )
        try {
            val channel = primary.openChannel("exec") as ChannelExec
            channel.setCommand(command)
            // Prevent remote command from hanging on stdin
            channel.inputStream = null
            val stdoutBuf = ByteArrayOutputStream()
            val stderrBuf = ByteArrayOutputStream()
            channel.setErrStream(stderrBuf)
            val input = channel.inputStream
            channel.connect(10_000)

            val deadline = System.currentTimeMillis() + timeoutMs
            val readBuf = ByteArray(4096)
            val maxBytes = 4 * 1024 * 1024
            while (System.currentTimeMillis() < deadline) {
                if (input.available() > 0) {
                    val n = input.read(readBuf)
                    if (n > 0) {
                        val remaining = maxBytes - stdoutBuf.size()
                        if (remaining > 0) stdoutBuf.write(readBuf, 0, minOf(n, remaining))
                    } else if (n < 0) {
                        break
                    }
                } else if (channel.isClosed) {
                    while (input.available() > 0) {
                        val n = input.read(readBuf)
                        if (n <= 0) break
                        val remaining = maxBytes - stdoutBuf.size()
                        if (remaining > 0) stdoutBuf.write(readBuf, 0, minOf(n, remaining))
                    }
                    break
                } else {
                    Thread.sleep(20)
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
        socket.keepAlive = true
        TelnetTransport(socket)
    }

    suspend fun openLocalShell(context: Context, terminalType: String = "xterm-256color"): LocalShellTransport =
        withContext(Dispatchers.IO) {
            val shellBin = if (java.io.File("/system/bin/sh").exists()) "/system/bin/sh" else "/bin/sh"
            val pb = ProcessBuilder(shellBin, "-i")
            pb.directory(context.filesDir)
            pb.redirectErrorStream(true)
            val env = pb.environment()
            env["TERM"] = terminalType.ifBlank { "xterm-256color" }
            env["HOME"] = context.filesDir.absolutePath
            env["PS1"] = "\\u@android:\\w\\$ "
            val process = pb.start()
            LocalShellTransport(process)
        }

    /**
     * Lightweight OS/Distro probe matching Termius OSTypeExecCommand over an already-connected
     * SSH session, returning a normalized icon identifier ("ubuntu", "debian", "alpine", etc.).
     */
    fun detectRemoteOsOnSession(session: Session): String? {
        if (!session.isConnected) return null
        return runCatching {
            val ch = session.openChannel("exec") as ChannelExec
            try {
                ch.setCommand(
                    "sh -c 'HISTFILE=; SA_OS_TYPE=\"Linux\"; REAL_OS_NAME=`uname 2>/dev/null`; " +
                        "if [ \"\$REAL_OS_NAME\" != \"\$SA_OS_TYPE\" ]; then echo \"\$REAL_OS_NAME\"; " +
                        "else echo \"\$REAL_OS_NAME\"; cat /etc/*release 2>/dev/null; fi'"
                )
                ch.inputStream = null
                val input = ch.inputStream
                ch.connect(4_000)
                val out = ByteArrayOutputStream()
                val buf = ByteArray(1024)
                val deadline = System.currentTimeMillis() + 4_000L
                while (System.currentTimeMillis() < deadline) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    if (out.size() > 8192) break
                }
                val text = out.toString(Charsets.UTF_8.name()).lowercase()
                when {
                    "raspbian" in text || "raspberry" in text -> "pi"
                    "ubuntu" in text -> "ubuntu"
                    "debian" in text -> "debian"
                    "openwrt" in text || "vyos" in text || "mikrotik" in text -> "router"
                    "linux" in text -> "linux"
                    else -> null
                }
            } finally {
                runCatching { ch.disconnect() }
            }
        }.getOrNull()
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
            "auth cancel" in combined ->
                "Authentication cancelled."
            "auth fail" in combined || "userauth" in combined ->
                "Authentication failed. Verify username, password, 2FA code, or SSH key."
            "reject hostkey" in combined || "hostkey has been changed" in combined || "host key" in combined ->
                "Host key verification rejected."
            "algorithm negotiation fail" in combined ->
                "SSH algorithm mismatch. Try enabling Legacy Algorithms in host settings."
            "address already in use" in combined ->
                "Local port is already in use by another tunnel or app."
            raw.isNotBlank() -> raw
            else -> "Connection failed"
        }
    }
}
