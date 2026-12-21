package com.termiusx.terminal

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.local.SessionLogEntity
import com.termiusx.data.repository.ResolvedHostConfig
import com.termiusx.data.repository.VaultRepository
import com.termiusx.service.SessionForegroundService
import com.termiusx.ssh.ActiveTunnelHandle
import com.termiusx.ssh.ConnectionTransport
import com.termiusx.ssh.HostKeyVerificationPrompt
import com.termiusx.ssh.KeyboardInteractivePrompt
import com.termiusx.ssh.SftpClientSession
import com.termiusx.ssh.SftpFileItem
import com.termiusx.ssh.SshConnectionEngine
import com.termiusx.ssh.TunnelEngine
import com.jcraft.jsch.ChannelSftp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

enum class SessionStatus(val label: String) {
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    RECONNECTING("Reconnecting"),
    DISCONNECTED("Disconnected"),
    ERROR("Error")
}

enum class ArrowDirection { UP, DOWN, LEFT, RIGHT }

enum class MultiHostExecStatus { RUNNING, SUCCESS, FAILED }

data class MultiHostExecResult(
    val hostId: Long,
    val hostLabel: String,
    val hostAddress: String,
    val status: MultiHostExecStatus,
    val exitCode: Int? = null,
    val stdout: String = "",
    val stderr: String = "",
    val errorMessage: String? = null
)

data class TerminalTabState(
    val id: String,
    val hostId: Long?,
    val title: String,
    val subtitle: String,
    val protocol: ConnectionProtocol,
    val status: SessionStatus,
    val themeId: String,
    val fontSizeSp: Float?,
    val isRecordingLog: Boolean,
    val currentWorkingDir: String = "",
    val errorMessage: String? = null,
    val connectedAt: Long = System.currentTimeMillis()
)

data class SftpTabState(
    val id: String,
    val hostId: Long,
    val hostLabel: String,
    val hostAddress: String,
    val currentPath: String,
    val files: List<SftpFileItem> = emptyList(),
    val isLoading: Boolean = true,
    val showHidden: Boolean = false,
    val errorMessage: String? = null
)

enum class TransferDirection { UPLOAD, DOWNLOAD, COPY }
enum class TransferState { IN_PROGRESS, COMPLETED, FAILED, CANCELLED }

data class SftpTransferItem(
    val id: String,
    val hostLabel: String,
    val fileName: String,
    val remotePath: String,
    val direction: TransferDirection,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val state: TransferState,
    val errorMessage: String? = null,
    val cancelFlag: AtomicBoolean = AtomicBoolean(false)
)

class LiveTerminalRuntime(
    val tabId: String,
    val hostId: Long?,
    val emulator: TerminalEmulator,
    val transcriptBuffer: StringBuilder = StringBuilder(),
    val inputLineBuffer: StringBuilder = StringBuilder(),
    var transport: ConnectionTransport? = null,
    var readerJob: Job? = null,
    var flushJob: Job? = null,
    var resolvedConfig: ResolvedHostConfig? = null,
    var sourceHost: HostEntity? = null,
    val startedAt: Long = System.currentTimeMillis()
) {
    fun sendBytes(bytes: ByteArray) {
        val out: OutputStream = transport?.outputStream ?: return
        runCatching {
            out.write(bytes)
            out.flush()
        }
    }

    fun sendText(text: String) {
        sendBytes(text.toByteArray(Charsets.UTF_8))
    }

    fun resize(cols: Int, rows: Int) {
        emulator.resize(cols, rows)
        transport?.resizePty(cols, rows)
    }

    fun close() {
        readerJob?.cancel()
        flushJob?.cancel()
        transport?.close()
        transport = null
    }
}

class TerminalSessionManager(
    private val appContext: Context,
    private val repository: VaultRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _terminalTabs = MutableStateFlow<List<TerminalTabState>>(emptyList())
    val terminalTabs: StateFlow<List<TerminalTabState>> = _terminalTabs.asStateFlow()

    private val _activeTerminalTabId = MutableStateFlow<String?>(null)
    val activeTerminalTabId: StateFlow<String?> = _activeTerminalTabId.asStateFlow()

    private val _broadcastTabIds = MutableStateFlow<Set<String>>(emptySet())
    val broadcastTabIds: StateFlow<Set<String>> = _broadcastTabIds.asStateFlow()

    private val _sftpTabs = MutableStateFlow<List<SftpTabState>>(emptyList())
    val sftpTabs: StateFlow<List<SftpTabState>> = _sftpTabs.asStateFlow()

    private val _activeSftpTabId = MutableStateFlow<String?>(null)
    val activeSftpTabId: StateFlow<String?> = _activeSftpTabId.asStateFlow()

    private val _transfers = MutableStateFlow<List<SftpTransferItem>>(emptyList())
    val transfers: StateFlow<List<SftpTransferItem>> = _transfers.asStateFlow()

    private val _activeTunnels = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val activeTunnels: StateFlow<Map<Long, Boolean>> = _activeTunnels.asStateFlow()

    private val _hostKeyPrompt = MutableStateFlow<HostKeyVerificationPrompt?>(null)
    val hostKeyPrompt: StateFlow<HostKeyVerificationPrompt?> = _hostKeyPrompt.asStateFlow()

    private val _keyboardInteractivePrompt = MutableStateFlow<KeyboardInteractivePrompt?>(null)
    val keyboardInteractivePrompt: StateFlow<KeyboardInteractivePrompt?> = _keyboardInteractivePrompt.asStateFlow()

    private val _multiHostResults = MutableStateFlow<List<MultiHostExecResult>>(emptyList())
    val multiHostResults: StateFlow<List<MultiHostExecResult>> = _multiHostResults.asStateFlow()

    private val _isRunningMultiHost = MutableStateFlow(false)
    val isRunningMultiHost: StateFlow<Boolean> = _isRunningMultiHost.asStateFlow()

    private val _commandHistory = MutableStateFlow<List<String>>(emptyList())
    val commandHistory: StateFlow<List<String>> = _commandHistory.asStateFlow()

    private val runtimes = ConcurrentHashMap<String, LiveTerminalRuntime>()
    private val sftpSessions = ConcurrentHashMap<String, SftpClientSession>()
    private val tunnelHandles = ConcurrentHashMap<Long, ActiveTunnelHandle>()

    @Volatile
    var onBellCallback: () -> Unit = {}

    @Volatile
    var defaultCompressionEnabled: Boolean = false

    @Volatile
    var autoReconnectOnNetworkChange: Boolean = true

    @Volatile
    var defaultScrollbackLines: Int = 4000

    @Volatile
    var defaultThemeIdProvider: () -> String = { "termius_dark" }

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        SessionForegroundService.onDisconnectAllRequested = { disconnectAll() }
        scope.launch {
            repository.commandHistory.collect { rows ->
                _commandHistory.value = rows.map { it.command }
            }
        }
        registerNetworkMonitor()
    }

    private fun registerNetworkMonitor() {
        runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (!autoReconnectOnNetworkChange) return
                    val droppedTabs = _terminalTabs.value.filter {
                        (it.status == SessionStatus.DISCONNECTED || it.status == SessionStatus.ERROR) &&
                            it.protocol != ConnectionProtocol.LOCAL
                    }
                    if (droppedTabs.isNotEmpty()) {
                        scope.launch {
                            delay(900)
                            droppedTabs.forEach { tab ->
                                val rt = runtimes[tab.id]
                                if (rt != null && rt.resolvedConfig != null &&
                                    (tab.protocol == ConnectionProtocol.RESILIENT_SSH || tab.protocol == ConnectionProtocol.SSH)
                                ) {
                                    reconnectTerminalTab(tab.id, defaultThemeIdProvider())
                                }
                            }
                        }
                    }
                }
            }
            cm.registerNetworkCallback(request, cb)
            networkCallback = cb
        }
    }

    private fun syncForegroundService() {
        val activeTerms = _terminalTabs.value.count {
            it.status == SessionStatus.CONNECTED ||
                it.status == SessionStatus.CONNECTING ||
                it.status == SessionStatus.RECONNECTING
        }
        val activeSftp = _sftpTabs.value.size
        val activeTuns = _activeTunnels.value.count { it.value }
        val activeTx = _transfers.value.count { it.state == TransferState.IN_PROGRESS }
        SessionForegroundService.syncState(
            context = appContext,
            terminals = activeTerms,
            sftp = activeSftp,
            tunnels = activeTuns,
            transfers = activeTx
        )
    }

    fun getEmulator(tabId: String): TerminalEmulator? = runtimes[tabId]?.emulator

    fun getTabHost(tabId: String): HostEntity? = runtimes[tabId]?.sourceHost ?: runtimes[tabId]?.resolvedConfig?.host

    fun clearCommandHistory() {
        scope.launch {
            repository.clearCommandHistory()
        }
    }

    fun selectTerminalTab(tabId: String) {
        if (runtimes.containsKey(tabId)) {
            _activeTerminalTabId.value = tabId
        }
    }

    fun selectSftpTab(tabId: String) {
        if (sftpSessions.containsKey(tabId) || _sftpTabs.value.any { it.id == tabId }) {
            _activeSftpTabId.value = tabId
        }
    }

    // --- Broadcast Input Mode ---

    fun toggleBroadcastTab(tabId: String) {
        _broadcastTabIds.update { current ->
            if (tabId in current) current - tabId else current + tabId
        }
    }

    fun toggleBroadcastModeForAll() {
        _broadcastTabIds.update { current ->
            if (current.isNotEmpty()) emptySet()
            else _terminalTabs.value.filter { it.status == SessionStatus.CONNECTED }.map { it.id }.toSet()
        }
    }

    fun clearBroadcastMode() {
        _broadcastTabIds.value = emptySet()
    }

    // --- Interactive Prompts (TOFU + 2FA/PAM Keyboard-Interactive) ---

    fun resolveHostKeyPrompt(trusted: Boolean) {
        val current = _hostKeyPrompt.value ?: return
        current.decision.complete(trusted)
        _hostKeyPrompt.value = null
    }

    private suspend fun verifyHostKeyInteractive(prompt: HostKeyVerificationPrompt): Boolean {
        _hostKeyPrompt.value = prompt
        return prompt.decision.await()
    }

    fun resolveKeyboardInteractivePrompt(answers: Array<String>?) {
        val current = _keyboardInteractivePrompt.value ?: return
        current.response.complete(answers)
        _keyboardInteractivePrompt.value = null
    }

    private suspend fun handleKeyboardInteractive(prompt: KeyboardInteractivePrompt): Array<String>? {
        _keyboardInteractivePrompt.value = prompt
        return prompt.response.await()
    }

    // --- Terminal Sessions ---

    fun openLocalShell(themeId: String, autoRecordLog: Boolean): String {
        val tabId = "term_${UUID.randomUUID()}"
        val tab = TerminalTabState(
            id = tabId,
            hostId = null,
            title = "Local Shell",
            subtitle = "/system/bin/sh",
            protocol = ConnectionProtocol.LOCAL,
            status = SessionStatus.CONNECTING,
            themeId = themeId,
            fontSizeSp = null,
            isRecordingLog = autoRecordLog
        )
        val runtime = createRuntime(tabId, null, null)
        runtimes[tabId] = runtime
        _terminalTabs.update { it + tab }
        _activeTerminalTabId.value = tabId
        syncForegroundService()

        scope.launch {
            try {
                val transport = SshConnectionEngine.openLocalShell(appContext)
                runtime.transport = transport
                updateTabStatus(tabId, SessionStatus.CONNECTED, null)
                runtime.emulator.feedLocalText("TermiusX Local Shell (/system/bin/sh)\n")
                startReaderLoop(tabId, runtime, isTelnet = false, isResilient = false, fallbackThemeId = themeId)
            } catch (t: Throwable) {
                updateTabStatus(tabId, SessionStatus.ERROR, t.message ?: "Local shell failed")
                runtime.emulator.feedLocalText("\r\n[Error: ${t.message}]\r\n")
            }
        }
        return tabId
    }

    fun openHostSession(
        host: HostEntity,
        defaultThemeId: String,
        autoRecordLog: Boolean
    ): String {
        val protocol = runCatching { ConnectionProtocol.valueOf(host.protocol) }
            .getOrDefault(ConnectionProtocol.SSH)
        if (protocol == ConnectionProtocol.LOCAL) {
            return openLocalShell(host.themeId.ifBlank { defaultThemeId }, autoRecordLog)
        }

        val tabId = "term_${UUID.randomUUID()}"
        val tab = TerminalTabState(
            id = tabId,
            hostId = host.id.takeIf { it > 0 },
            title = host.label.ifBlank { host.address },
            subtitle = "${host.username.ifBlank { "root" }}@${host.address}",
            protocol = protocol,
            status = SessionStatus.CONNECTING,
            themeId = host.themeId.ifBlank { defaultThemeId },
            fontSizeSp = host.fontSizeSp,
            isRecordingLog = autoRecordLog
        )
        val runtime = createRuntime(tabId, host.id.takeIf { it > 0 }, host)
        runtimes[tabId] = runtime
        _terminalTabs.update { it + tab }
        _activeTerminalTabId.value = tabId
        syncForegroundService()

        scope.launch {
            connectHostIntoRuntime(tabId, runtime, host, defaultThemeId)
        }
        return tabId
    }

    fun cloneTerminalTab(tabId: String, defaultThemeId: String, autoRecordLog: Boolean): String? {
        val tab = _terminalTabs.value.firstOrNull { it.id == tabId } ?: return null
        if (tab.protocol == ConnectionProtocol.LOCAL) {
            return openLocalShell(tab.themeId, autoRecordLog)
        }
        val host = runtimes[tabId]?.sourceHost ?: runtimes[tabId]?.resolvedConfig?.host ?: return null
        return openHostSession(host, defaultThemeId, autoRecordLog)
    }

    private suspend fun connectHostIntoRuntime(
        tabId: String,
        runtime: LiveTerminalRuntime,
        host: HostEntity,
        defaultThemeId: String
    ) {
        try {
            val resolved = repository.resolveHostConfig(host, defaultThemeId)
            runtime.resolvedConfig = resolved
            _terminalTabs.update { list ->
                list.map {
                    if (it.id == tabId) it.copy(
                        subtitle = "${resolved.effectiveUsername}@${host.address}:${resolved.effectivePort}",
                        themeId = resolved.effectiveThemeId
                    ) else it
                }
            }

            if (host.id > 0) {
                repository.touchHostConnected(host.id)
            }

            val snap = runtime.emulator.snapshot.value
            val transport = when (resolved.protocol) {
                ConnectionProtocol.TELNET -> {
                    runtime.emulator.feedLocalText("Connecting via Telnet to ${host.address}:${resolved.effectivePort}...\n")
                    SshConnectionEngine.openTelnet(host.address, resolved.effectivePort, host.connectTimeoutSec)
                }
                ConnectionProtocol.LOCAL -> SshConnectionEngine.openLocalShell(appContext)
                ConnectionProtocol.SSH, ConnectionProtocol.RESILIENT_SSH -> {
                    runtime.emulator.feedLocalText(
                        "Connecting to ${resolved.effectiveUsername}@${host.address}:${resolved.effectivePort}...\n"
                    )
                    SshConnectionEngine.openSshShell(
                        config = resolved,
                        repository = repository,
                        fallbackThemeId = defaultThemeId,
                        cols = snap.cols,
                        rows = snap.rows,
                        defaultCompression = defaultCompressionEnabled,
                        onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) },
                        onKeyboardInteractive = { prompt -> handleKeyboardInteractive(prompt) }
                    )
                }
            }

            runtime.transport = transport
            updateTabStatus(tabId, SessionStatus.CONNECTED, null)

            // Auto-start port forwards bound to this host when SSH connects
            if (host.id > 0 && (resolved.protocol == ConnectionProtocol.SSH || resolved.protocol == ConnectionProtocol.RESILIENT_SSH)) {
                launchAutoStartTunnels(host.id, defaultThemeId)
            }

            startReaderLoop(
                tabId = tabId,
                runtime = runtime,
                isTelnet = resolved.protocol == ConnectionProtocol.TELNET,
                isResilient = resolved.protocol == ConnectionProtocol.RESILIENT_SSH,
                fallbackThemeId = defaultThemeId
            )
        } catch (t: Throwable) {
            val msg = SshConnectionEngine.formatConnectionError(t)
            updateTabStatus(tabId, SessionStatus.ERROR, msg)
            runtime.emulator.feedLocalText("\r\n\u001B[31m[Connection Error: $msg]\u001B[0m\r\n")
        }
    }

    private fun launchAutoStartTunnels(hostId: Long, defaultThemeId: String) {
        scope.launch {
            val rules = repository.getAutoStartTunnelsForHost(hostId)
            rules.forEach { rule ->
                if (!tunnelHandles.containsKey(rule.id)) {
                    toggleTunnel(rule, defaultThemeId) {}
                }
            }
        }
    }

    private fun createRuntime(
        tabId: String,
        hostId: Long?,
        sourceHost: HostEntity?
    ): LiveTerminalRuntime {
        var runtimeRef: LiveTerminalRuntime? = null
        val emulator = TerminalEmulator(
            maxScrollback = defaultScrollbackLines,
            onBell = { onBellCallback() },
            onTitleChange = { newTitle ->
                if (newTitle.isNotBlank()) {
                    _terminalTabs.update { list ->
                        list.map { if (it.id == tabId) it.copy(title = newTitle) else it }
                    }
                }
            },
            onCwdChange = { newCwd ->
                if (newCwd.isNotBlank()) {
                    _terminalTabs.update { list ->
                        list.map { if (it.id == tabId) it.copy(currentWorkingDir = newCwd) else it }
                    }
                }
            },
            onTranscriptLine = { line ->
                val isRec = _terminalTabs.value.firstOrNull { it.id == tabId }?.isRecordingLog == true
                if (isRec) {
                    val buf = runtimeRef?.transcriptBuffer
                    if (buf != null && buf.length < 300_000) {
                        buf.appendLine(line)
                    }
                }
            },
            onDeviceResponse = { resp ->
                runtimeRef?.sendBytes(resp)
            }
        )
        runtimeRef = LiveTerminalRuntime(
            tabId = tabId,
            hostId = hostId,
            emulator = emulator,
            sourceHost = sourceHost
        )
        return runtimeRef
    }

    private fun startReaderLoop(
        tabId: String,
        runtime: LiveTerminalRuntime,
        isTelnet: Boolean,
        isResilient: Boolean,
        fallbackThemeId: String
    ) {
        runtime.readerJob?.cancel()
        runtime.flushJob?.cancel()

        // Coalesced frame flusher ensures tail bytes always hit Compose within ~30ms
        runtime.flushJob = scope.launch {
            while (isActive) {
                delay(32)
                runtime.emulator.flushIfDirty()
            }
        }

        runtime.readerJob = scope.launch {
            val transport = runtime.transport ?: return@launch
            val inp = transport.inputStream
            val buf = ByteArray(16384)
            try {
                while (isActive) {
                    val read = inp.read(buf)
                    if (read <= 0) break
                    if (isTelnet) {
                        val cleaned = stripAndReplyTelnetIac(buf, read, transport.outputStream)
                        if (cleaned.isNotEmpty()) {
                            runtime.emulator.feedBytes(cleaned, cleaned.size)
                        }
                    } else {
                        runtime.emulator.feedBytes(buf, read)
                    }
                }
            } catch (_: Throwable) {
                // Stream closed
            } finally {
                runtime.emulator.flushIfDirty()
                runtime.flushJob?.cancel()
            }

            if (isResilient && runtime.resolvedConfig != null && runtimes.containsKey(tabId)) {
                updateTabStatus(tabId, SessionStatus.RECONNECTING, "Network dropped — reconnecting...")
                runtime.emulator.feedLocalText("\r\n\u001B[33m[Resilient SSH: Reconnecting...]\u001B[0m\r\n")
                delay(1800)
                val host = runtime.resolvedConfig!!.host
                runCatching { transport.close() }
                connectHostIntoRuntime(tabId, runtime, host, fallbackThemeId)
            } else {
                updateTabStatus(tabId, SessionStatus.DISCONNECTED, null)
                runtime.emulator.feedLocalText("\r\n\u001B[90m[Session disconnected]\u001B[0m\r\n")
            }
        }
    }

    private fun stripAndReplyTelnetIac(buf: ByteArray, len: Int, out: OutputStream): ByteArray {
        val clean = java.io.ByteArrayOutputStream(len)
        var i = 0
        while (i < len) {
            val b = buf[i].toInt() and 0xFF
            if (b == 255 && i + 2 < len) {
                val cmd = buf[i + 1].toInt() and 0xFF
                val opt = buf[i + 2].toInt() and 0xFF
                if (cmd == 253) {
                    val replyCmd = if (opt == 31) 251 else 252
                    runCatching {
                        out.write(byteArrayOf(255.toByte(), replyCmd.toByte(), opt.toByte()))
                        out.flush()
                    }
                } else if (cmd == 251) {
                    val replyCmd = if (opt == 1 || opt == 3) 253 else 254
                    runCatching {
                        out.write(byteArrayOf(255.toByte(), replyCmd.toByte(), opt.toByte()))
                        out.flush()
                    }
                }
                i += 3
            } else {
                clean.write(b)
                i++
            }
        }
        return clean.toByteArray()
    }

    private fun resolveTargetTabIds(primaryTabId: String): List<String> {
        val bcast = _broadcastTabIds.value
        return if (bcast.isNotEmpty() && primaryTabId in bcast) {
            bcast.filter { runtimes.containsKey(it) }
        } else {
            listOf(primaryTabId)
        }
    }

    private fun trackCommandInput(runtime: LiveTerminalRuntime, text: String) {
        val buf = runtime.inputLineBuffer
        for (ch in text) {
            when (ch) {
                '\r', '\n' -> {
                    val cmd = buf.toString().trim()
                    buf.setLength(0)
                    if (cmd.length in 2..200 && !cmd.startsWith(" ")) {
                        scope.launch {
                            repository.recordCommandHistory(cmd, runtime.hostId)
                        }
                    }
                }
                '\u0008', '\u007F' -> {
                    if (buf.isNotEmpty()) buf.deleteCharAt(buf.length - 1)
                }
                '\u0003', '\u0015', '\u0004' -> { // Ctrl+C, Ctrl+U, Ctrl+D
                    buf.setLength(0)
                }
                else -> {
                    if (ch >= ' ' && buf.length < 256) {
                        buf.append(ch)
                    }
                }
            }
        }
    }

    fun sendToTerminal(tabId: String, text: String, recordHistory: Boolean = false) {
        val targets = resolveTargetTabIds(tabId)
        if (recordHistory) {
            val trimmed = text.trim()
            if (trimmed.isNotEmpty()) {
                val hostId = runtimes[tabId]?.hostId
                scope.launch { repository.recordCommandHistory(trimmed, hostId) }
            }
        } else if (!text.startsWith("\u001B")) {
            runtimes[tabId]?.let { trackCommandInput(it, text) }
        }
        scope.launch {
            targets.forEach { id ->
                runtimes[id]?.sendText(text)
            }
        }
    }

    fun pasteToTerminal(tabId: String, text: String) {
        if (text.isEmpty()) return
        val targets = resolveTargetTabIds(tabId)
        scope.launch {
            targets.forEach { id ->
                val rt = runtimes[id] ?: return@forEach
                val payload = if (rt.emulator.isBracketedPasteEnabled()) {
                    "\u001B[200~$text\u001B[201~"
                } else {
                    text
                }
                rt.sendText(payload)
            }
        }
    }

    fun sendArrowKey(
        tabId: String,
        direction: ArrowDirection,
        ctrl: Boolean = false,
        alt: Boolean = false
    ) {
        val targets = resolveTargetTabIds(tabId)
        scope.launch {
            targets.forEach { id ->
                val rt = runtimes[id] ?: return@forEach
                val code = when (direction) {
                    ArrowDirection.UP -> "A"
                    ArrowDirection.DOWN -> "B"
                    ArrowDirection.RIGHT -> "C"
                    ArrowDirection.LEFT -> "D"
                }
                val sequence = if (ctrl || alt) {
                    val mod = 1 + (if (alt) 2 else 0) + (if (ctrl) 4 else 0)
                    "\u001B[1;$mod$code"
                } else {
                    val prefix = if (rt.emulator.isApplicationCursorKeys()) "\u001BO" else "\u001B["
                    prefix + code
                }
                rt.sendText(sequence)
            }
        }
    }

    fun sendBytesToTerminal(tabId: String, bytes: ByteArray) {
        val targets = resolveTargetTabIds(tabId)
        scope.launch {
            targets.forEach { id ->
                runtimes[id]?.sendBytes(bytes)
            }
        }
    }

    fun broadcastToTerminals(tabIds: List<String>, text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) {
            scope.launch { repository.recordCommandHistory(trimmed, null) }
        }
        scope.launch {
            tabIds.forEach { id ->
                runtimes[id]?.sendText(text)
            }
        }
    }

    fun resizeTerminal(tabId: String, cols: Int, rows: Int) {
        scope.launch {
            runtimes[tabId]?.resize(cols, rows)
        }
    }

    fun setTabTheme(tabId: String, themeId: String) {
        _terminalTabs.update { list ->
            list.map { if (it.id == tabId) it.copy(themeId = themeId) else it }
        }
    }

    fun toggleTabRecording(tabId: String) {
        _terminalTabs.update { list ->
            list.map { if (it.id == tabId) it.copy(isRecordingLog = !it.isRecordingLog) else it }
        }
    }

    fun reconnectTerminalTab(tabId: String, fallbackThemeId: String) {
        val tab = _terminalTabs.value.firstOrNull { it.id == tabId } ?: return
        val runtime = runtimes[tabId] ?: return
        runtime.close()
        if (tab.protocol == ConnectionProtocol.LOCAL) {
            updateTabStatus(tabId, SessionStatus.CONNECTING, null)
            scope.launch {
                try {
                    val transport = SshConnectionEngine.openLocalShell(appContext)
                    runtime.transport = transport
                    updateTabStatus(tabId, SessionStatus.CONNECTED, null)
                    runtime.emulator.feedLocalText("\r\nTermiusX Local Shell (/system/bin/sh)\n")
                    startReaderLoop(tabId, runtime, false, false, fallbackThemeId)
                } catch (t: Throwable) {
                    updateTabStatus(tabId, SessionStatus.ERROR, t.message ?: "Local shell failed")
                }
            }
        } else {
            val host = runtime.resolvedConfig?.host ?: runtime.sourceHost ?: return
            updateTabStatus(tabId, SessionStatus.CONNECTING, null)
            scope.launch {
                connectHostIntoRuntime(tabId, runtime, host, fallbackThemeId)
            }
        }
    }

    fun closeTerminalTab(tabId: String) {
        val tab = _terminalTabs.value.firstOrNull { it.id == tabId }
        val runtime = runtimes.remove(tabId)
        _broadcastTabIds.update { it - tabId }
        if (runtime != null) {
            if (tab?.isRecordingLog == true) {
                val fullLog = runtime.emulator.fullTranscriptText()
                if (fullLog.isNotBlank()) {
                    scope.launch {
                        repository.saveSessionLog(
                            SessionLogEntity(
                                hostLabel = tab.title,
                                hostAddress = tab.subtitle,
                                protocol = tab.protocol.label,
                                startedAt = runtime.startedAt,
                                endedAt = System.currentTimeMillis(),
                                transcript = fullLog
                            )
                        )
                    }
                }
            }
            scope.launch { runtime.close() }
        }
        _terminalTabs.update { list -> list.filterNot { it.id == tabId } }
        if (_activeTerminalTabId.value == tabId) {
            _activeTerminalTabId.value = _terminalTabs.value.lastOrNull()?.id
        }
        syncForegroundService()
    }

    // --- Headless Multi-Host Snippet Execution ---

    fun clearMultiHostResults() {
        _multiHostResults.value = emptyList()
    }

    fun runSnippetOnHosts(hosts: List<HostEntity>, command: String, defaultThemeId: String) {
        if (hosts.isEmpty() || command.isBlank()) return
        _isRunningMultiHost.value = true
        _multiHostResults.value = hosts.map { h ->
            MultiHostExecResult(
                hostId = h.id,
                hostLabel = h.label.ifBlank { h.address },
                hostAddress = h.address,
                status = MultiHostExecStatus.RUNNING
            )
        }
        scope.launch {
            try {
                hosts.map { host ->
                    async(Dispatchers.IO) {
                        try {
                            val resolved = repository.resolveHostConfig(host, defaultThemeId)
                            val exec = SshConnectionEngine.execCommandOnHost(
                                config = resolved,
                                repository = repository,
                                fallbackThemeId = defaultThemeId,
                                command = command,
                                defaultCompression = defaultCompressionEnabled,
                                onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) },
                                onKeyboardInteractive = { prompt -> handleKeyboardInteractive(prompt) }
                            )
                            updateMultiHostResult(host.id) {
                                it.copy(
                                    status = if (exec.exitCode == 0) MultiHostExecStatus.SUCCESS else MultiHostExecStatus.FAILED,
                                    exitCode = exec.exitCode,
                                    stdout = exec.stdout,
                                    stderr = exec.stderr
                                )
                            }
                        } catch (t: Throwable) {
                            updateMultiHostResult(host.id) {
                                it.copy(
                                    status = MultiHostExecStatus.FAILED,
                                    errorMessage = SshConnectionEngine.formatConnectionError(t)
                                )
                            }
                        }
                    }
                }.awaitAll()
            } finally {
                _isRunningMultiHost.value = false
            }
        }
    }

    private fun updateMultiHostResult(hostId: Long, transform: (MultiHostExecResult) -> MultiHostExecResult) {
        _multiHostResults.update { list -> list.map { if (it.hostId == hostId) transform(it) else it } }
    }

    suspend fun exportPublicKeyToHost(
        publicKeyOpenSsh: String,
        host: HostEntity,
        defaultThemeId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolved = repository.resolveHostConfig(host, defaultThemeId)
            val res = SshConnectionEngine.exportPublicKeyToHost(
                publicKeyOpenSsh = publicKeyOpenSsh,
                config = resolved,
                repository = repository,
                fallbackThemeId = defaultThemeId,
                onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) },
                onKeyboardInteractive = { prompt -> handleKeyboardInteractive(prompt) }
            )
            if (res.exitCode == 0) {
                "Public key installed on ${host.label.ifBlank { host.address }}"
            } else {
                error(res.stderr.ifBlank { "Exit code ${res.exitCode}" })
            }
        }
    }

    // --- SFTP Sessions & Transfers ---

    fun openSftpSession(
        host: HostEntity,
        defaultThemeId: String,
        initialPath: String? = null
    ): String {
        val existing = _sftpTabs.value.firstOrNull { it.hostId == host.id }
        if (existing != null && sftpSessions[existing.id]?.isConnected() == true) {
            _activeSftpTabId.value = existing.id
            if (!initialPath.isNullOrBlank()) {
                navigateSftp(existing.id, initialPath)
            }
            return existing.id
        }

        val tabId = "sftp_${UUID.randomUUID()}"
        val tab = SftpTabState(
            id = tabId,
            hostId = host.id,
            hostLabel = host.label.ifBlank { host.address },
            hostAddress = host.address,
            currentPath = initialPath?.ifBlank { "/" } ?: "/",
            isLoading = true
        )
        _sftpTabs.update { it + tab }
        _activeSftpTabId.value = tabId
        syncForegroundService()

        scope.launch {
            try {
                val resolved = repository.resolveHostConfig(host, defaultThemeId)
                val (chain, primary) = SshConnectionEngine.openSshSessionChain(
                    config = resolved,
                    repository = repository,
                    fallbackThemeId = defaultThemeId,
                    defaultCompression = defaultCompressionEnabled,
                    onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) },
                    onKeyboardInteractive = { prompt -> handleKeyboardInteractive(prompt) }
                )
                val channel = try {
                    val ch = primary.openChannel("sftp") as ChannelSftp
                    ch.connect(10_000)
                    ch
                } catch (t: Throwable) {
                    chain.asReversed().forEach { runCatching { it.disconnect() } }
                    throw t
                }
                val sftp = SftpClientSession(chain, primary, channel)
                sftpSessions[tabId] = sftp
                val startDir = if (!initialPath.isNullOrBlank() && sftp.exists(initialPath)) {
                    initialPath
                } else {
                    sftp.pwd()
                }
                val items = sftp.listDirectory(startDir)
                _sftpTabs.update { list ->
                    list.map {
                        if (it.id == tabId) it.copy(
                            currentPath = startDir,
                            files = items,
                            isLoading = false,
                            errorMessage = null
                        ) else it
                    }
                }
            } catch (t: Throwable) {
                val msg = SshConnectionEngine.formatConnectionError(t)
                _sftpTabs.update { list ->
                    list.map {
                        if (it.id == tabId) it.copy(
                            isLoading = false,
                            errorMessage = msg
                        ) else it
                    }
                }
            }
        }
        return tabId
    }

    fun navigateSftp(tabId: String, path: String) {
        val sftp = sftpSessions[tabId] ?: return
        _sftpTabs.update { list ->
            list.map { if (it.id == tabId) it.copy(isLoading = true, errorMessage = null) else it }
        }
        scope.launch {
            try {
                val items = sftp.listDirectory(path)
                _sftpTabs.update { list ->
                    list.map {
                        if (it.id == tabId) it.copy(
                            currentPath = path,
                            files = items,
                            isLoading = false
                        ) else it
                    }
                }
            } catch (t: Throwable) {
                _sftpTabs.update { list ->
                    list.map {
                        if (it.id == tabId) it.copy(
                            isLoading = false,
                            errorMessage = t.message ?: "Directory error"
                        ) else it
                    }
                }
            }
        }
    }

    fun toggleSftpHidden(tabId: String) {
        _sftpTabs.update { list ->
            list.map { if (it.id == tabId) it.copy(showHidden = !it.showHidden) else it }
        }
    }

    fun sftpMkdir(tabId: String, folderName: String) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        val newPath = sftp.joinRemotePath(tab.currentPath, folderName)
        scope.launch {
            runCatching { sftp.mkdir(newPath) }
            navigateSftp(tabId, tab.currentPath)
        }
    }

    fun sftpRename(tabId: String, item: SftpFileItem, newName: String) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        val parent = item.fullPath.substringBeforeLast('/', "")
        val newPath = if (parent.isEmpty()) "/$newName" else "$parent/$newName"
        scope.launch {
            runCatching { sftp.rename(item.fullPath, newPath) }
            navigateSftp(tabId, tab.currentPath)
        }
    }

    fun sftpChmod(tabId: String, item: SftpFileItem, octalString: String) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        val mode = octalString.toIntOrNull(8) ?: return
        scope.launch {
            runCatching { sftp.chmod(mode, item.fullPath) }
            navigateSftp(tabId, tab.currentPath)
        }
    }

    fun sftpDelete(tabId: String, item: SftpFileItem) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        scope.launch {
            runCatching { sftp.delete(item.fullPath, item.isDirectory && !item.isSymlink) }
            navigateSftp(tabId, tab.currentPath)
        }
    }

    fun sftpBatchDelete(tabId: String, items: List<SftpFileItem>) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        scope.launch {
            items.forEach { item ->
                runCatching { sftp.delete(item.fullPath, item.isDirectory && !item.isSymlink) }
            }
            navigateSftp(tabId, tab.currentPath)
        }
    }

    suspend fun sftpCheckConflict(tabId: String, fileName: String): Boolean {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return false
        val sftp = sftpSessions[tabId] ?: return false
        return sftp.exists(sftp.joinRemotePath(tab.currentPath, fileName))
    }

    suspend fun sftpResolveUniqueName(tabId: String, fileName: String): String {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return fileName
        val sftp = sftpSessions[tabId] ?: return fileName
        return sftp.resolveUniquePath(tab.currentPath, fileName).substringAfterLast('/')
    }

    suspend fun sftpReadText(tabId: String, remotePath: String): Result<String> = withContext(Dispatchers.IO) {
        val sftp = sftpSessions[tabId] ?: return@withContext Result.failure(IllegalStateException("SFTP disconnected"))
        runCatching { sftp.readTextFile(remotePath) }
    }

    suspend fun sftpWriteText(tabId: String, remotePath: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        val sftp = sftpSessions[tabId] ?: return@withContext Result.failure(IllegalStateException("SFTP disconnected"))
        runCatching { sftp.writeTextFile(remotePath, content) }
    }

    suspend fun downloadRemoteFileToShareCache(tabId: String, item: SftpFileItem): Result<File> = withContext(Dispatchers.IO) {
        val sftp = sftpSessions[tabId] ?: return@withContext Result.failure(IllegalStateException("SFTP disconnected"))
        runCatching {
            val sharedDir = File(appContext.cacheDir, "shared").apply { mkdirs() }
            val safeName = item.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val target = File(sharedDir, safeName)
            sftp.downloadToFile(
                remotePath = item.fullPath,
                targetFile = target,
                totalBytesHint = item.sizeBytes,
                cancelled = AtomicBoolean(false)
            ) { _, _ -> }
            target
        }
    }

    fun enqueueSftpUpload(tabId: String, uri: android.net.Uri, overrideFileName: String? = null) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        val name = overrideFileName ?: SftpClientSession.resolveDisplayName(appContext.contentResolver, uri) ?: "upload"
        val size = SftpClientSession.resolveFileSize(appContext.contentResolver, uri).coerceAtLeast(1L)
        val transferId = "tx_${UUID.randomUUID()}"
        val cancelFlag = AtomicBoolean(false)
        val item = SftpTransferItem(
            id = transferId,
            hostLabel = tab.hostLabel,
            fileName = name,
            remotePath = tab.currentPath,
            direction = TransferDirection.UPLOAD,
            bytesTransferred = 0L,
            totalBytes = size,
            state = TransferState.IN_PROGRESS,
            cancelFlag = cancelFlag
        )
        _transfers.update { listOf(item) + it }
        syncForegroundService()

        scope.launch {
            try {
                sftp.uploadFromUri(
                    contentResolver = appContext.contentResolver,
                    sourceUri = uri,
                    remoteDir = tab.currentPath,
                    overrideFileName = name,
                    cancelled = cancelFlag
                ) { done, total ->
                    updateTransfer(transferId) {
                        it.copy(bytesTransferred = done, totalBytes = total)
                    }
                }
                val finalState = if (cancelFlag.get()) TransferState.CANCELLED else TransferState.COMPLETED
                updateTransfer(transferId) { it.copy(state = finalState) }
                navigateSftp(tabId, tab.currentPath)
            } catch (t: Throwable) {
                updateTransfer(transferId) {
                    if (cancelFlag.get()) it.copy(state = TransferState.CANCELLED, errorMessage = null)
                    else it.copy(state = TransferState.FAILED, errorMessage = SshConnectionEngine.formatConnectionError(t))
                }
            } finally {
                syncForegroundService()
            }
        }
    }

    fun enqueueSftpDownload(tabId: String, remoteItem: SftpFileItem, targetUri: android.net.Uri) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        val transferId = "tx_${UUID.randomUUID()}"
        val cancelFlag = AtomicBoolean(false)
        val item = SftpTransferItem(
            id = transferId,
            hostLabel = tab.hostLabel,
            fileName = remoteItem.name,
            remotePath = remoteItem.fullPath,
            direction = TransferDirection.DOWNLOAD,
            bytesTransferred = 0L,
            totalBytes = remoteItem.sizeBytes.coerceAtLeast(1L),
            state = TransferState.IN_PROGRESS,
            cancelFlag = cancelFlag
        )
        _transfers.update { listOf(item) + it }
        syncForegroundService()

        scope.launch {
            try {
                sftp.downloadToUri(
                    contentResolver = appContext.contentResolver,
                    remotePath = remoteItem.fullPath,
                    targetUri = targetUri,
                    totalBytesHint = remoteItem.sizeBytes,
                    cancelled = cancelFlag
                ) { done, total ->
                    updateTransfer(transferId) {
                        it.copy(bytesTransferred = done, totalBytes = total)
                    }
                }
                val finalState = if (cancelFlag.get()) TransferState.CANCELLED else TransferState.COMPLETED
                updateTransfer(transferId) { it.copy(state = finalState) }
            } catch (t: Throwable) {
                updateTransfer(transferId) {
                    if (cancelFlag.get()) it.copy(state = TransferState.CANCELLED, errorMessage = null)
                    else it.copy(state = TransferState.FAILED, errorMessage = SshConnectionEngine.formatConnectionError(t))
                }
            } finally {
                syncForegroundService()
            }
        }
    }

    fun copySftpFileBetweenTabs(srcTabId: String, item: SftpFileItem, dstTabId: String) {
        val srcTab = _sftpTabs.value.firstOrNull { it.id == srcTabId } ?: return
        val dstTab = _sftpTabs.value.firstOrNull { it.id == dstTabId } ?: return
        val srcSftp = sftpSessions[srcTabId] ?: return
        val dstSftp = sftpSessions[dstTabId] ?: return
        if (item.isDirectory) return

        val destPath = dstSftp.joinRemotePath(dstTab.currentPath, item.name)
        val transferId = "tx_${UUID.randomUUID()}"
        val cancelFlag = AtomicBoolean(false)
        val tx = SftpTransferItem(
            id = transferId,
            hostLabel = "${srcTab.hostLabel} -> ${dstTab.hostLabel}",
            fileName = item.name,
            remotePath = destPath,
            direction = TransferDirection.COPY,
            bytesTransferred = 0L,
            totalBytes = item.sizeBytes.coerceAtLeast(1L),
            state = TransferState.IN_PROGRESS,
            cancelFlag = cancelFlag
        )
        _transfers.update { listOf(tx) + it }
        syncForegroundService()

        scope.launch {
            try {
                srcSftp.copyFileToSession(
                    sourceRemotePath = item.fullPath,
                    destSession = dstSftp,
                    destRemotePath = destPath,
                    totalBytesHint = item.sizeBytes,
                    cancelled = cancelFlag
                ) { done, total ->
                    updateTransfer(transferId) {
                        it.copy(bytesTransferred = done, totalBytes = total)
                    }
                }
                val finalState = if (cancelFlag.get()) TransferState.CANCELLED else TransferState.COMPLETED
                updateTransfer(transferId) { it.copy(state = finalState) }
                navigateSftp(dstTabId, dstTab.currentPath)
            } catch (t: Throwable) {
                updateTransfer(transferId) {
                    if (cancelFlag.get()) it.copy(state = TransferState.CANCELLED, errorMessage = null)
                    else it.copy(state = TransferState.FAILED, errorMessage = SshConnectionEngine.formatConnectionError(t))
                }
            } finally {
                syncForegroundService()
            }
        }
    }

    fun cancelTransfer(transferId: String) {
        _transfers.value.firstOrNull { it.id == transferId }?.cancelFlag?.set(true)
        updateTransfer(transferId) { it.copy(state = TransferState.CANCELLED) }
        syncForegroundService()
    }

    fun clearCompletedTransfers() {
        _transfers.update { list -> list.filter { it.state == TransferState.IN_PROGRESS } }
    }

    fun closeSftpTab(tabId: String) {
        val sftp = sftpSessions.remove(tabId)
        scope.launch { sftp?.close() }
        _sftpTabs.update { list -> list.filterNot { it.id == tabId } }
        if (_activeSftpTabId.value == tabId) {
            _activeSftpTabId.value = _sftpTabs.value.lastOrNull()?.id
        }
        syncForegroundService()
    }

    // --- Port Forwarding Tunnels ---

    fun toggleTunnel(rule: PortForwardEntity, defaultThemeId: String, onError: (String) -> Unit) {
        val existing = tunnelHandles[rule.id]
        if (existing != null) {
            tunnelHandles.remove(rule.id)
            _activeTunnels.update { it - rule.id }
            syncForegroundService()
            scope.launch { existing.stop() }
            return
        }

        scope.launch {
            try {
                val host = repository.getHostById(rule.hostId)
                    ?: error("Parent SSH host not found")
                val resolved = repository.resolveHostConfig(host, defaultThemeId)
                val (chain, primary) = SshConnectionEngine.openSshSessionChain(
                    config = resolved,
                    repository = repository,
                    fallbackThemeId = defaultThemeId,
                    defaultCompression = defaultCompressionEnabled,
                    onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) },
                    onKeyboardInteractive = { prompt -> handleKeyboardInteractive(prompt) }
                )
                val handle = TunnelEngine.startTunnel(rule, chain, primary)
                tunnelHandles[rule.id] = handle
                _activeTunnels.update { it + (rule.id to true) }
                syncForegroundService()
            } catch (t: Throwable) {
                withContext(Dispatchers.Main) {
                    onError(SshConnectionEngine.formatConnectionError(t))
                }
            }
        }
    }

    fun disconnectAll() {
        val termIds = _terminalTabs.value.map { it.id }
        termIds.forEach { closeTerminalTab(it) }
        val sftpIds = _sftpTabs.value.map { it.id }
        sftpIds.forEach { closeSftpTab(it) }
        val activeHandles = tunnelHandles.values.toList()
        tunnelHandles.clear()
        _activeTunnels.value = emptyMap()
        _transfers.value.forEach { it.cancelFlag.set(true) }
        _broadcastTabIds.value = emptySet()
        scope.launch {
            activeHandles.forEach { runCatching { it.stop() } }
        }
        syncForegroundService()
    }

    fun shutdown() {
        runCatching {
            val cb = networkCallback
            if (cb != null) {
                val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                cm?.unregisterNetworkCallback(cb)
            }
        }
        disconnectAll()
        scope.cancel()
    }

    private fun updateTransfer(id: String, transform: (SftpTransferItem) -> SftpTransferItem) {
        _transfers.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun updateTabStatus(tabId: String, status: SessionStatus, error: String?) {
        _terminalTabs.update { list ->
            list.map { if (it.id == tabId) it.copy(status = status, errorMessage = error) else it }
        }
        syncForegroundService()
    }
}
