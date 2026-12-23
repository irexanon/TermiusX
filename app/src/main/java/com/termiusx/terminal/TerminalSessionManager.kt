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
import com.termiusx.monitor.ServerMonitorManager
import com.termiusx.service.SessionForegroundService
import com.termiusx.ssh.ActiveTunnelHandle
import com.termiusx.ssh.ConnectionTransport
import com.termiusx.ssh.HostKeyVerificationPrompt
import com.termiusx.ssh.KeyboardInteractivePrompt
import com.termiusx.ssh.LocalWorkspaceManager
import com.termiusx.ssh.SftpArchiveHelper
import com.termiusx.ssh.SftpClientSession
import com.termiusx.ssh.SftpFileItem
import com.termiusx.ssh.SshConnectionEngine
import com.termiusx.ssh.TelnetIacProcessor
import com.termiusx.ssh.TelnetTransport
import com.termiusx.ssh.TunnelEngine
import com.jcraft.jsch.ChannelSftp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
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
    val connectionSteps: List<String> = emptyList(),
    val connectedAt: Long = System.currentTimeMillis(),
    val isFirstTimeConnection: Boolean = false
)

data class SftpTabState(
    val id: String,
    val hostId: Long,
    val hostLabel: String,
    val hostAddress: String,
    val currentPath: String,
    val homePath: String = "/",
    val pathHistory: List<String> = emptyList(),
    val backStack: List<String> = emptyList(),
    val files: List<SftpFileItem> = emptyList(),
    val isLoading: Boolean = true,
    val showHidden: Boolean = false,
    val sudoEnabled: Boolean = false,
    val canUseSudo: Boolean = true,
    val needsSudoPassword: Boolean = false,
    val errorMessage: String? = null
)

enum class TransferDirection { UPLOAD, DOWNLOAD, COPY }
enum class TransferState { IN_PROGRESS, COMPLETED, FAILED, CANCELLED }
enum class TransferStage(val label: String) {
    PREPARING("Preparing"),
    CONNECTING("Connected"),
    TRANSFERRING("Transferring"),
    FINISHED("Completed"),
    CANCELLED("Cancelled"),
    ERROR("Error")
}

data class SftpTransferItem(
    val id: String,
    val hostLabel: String,
    val fileName: String,
    val remotePath: String,
    val localFilePath: String? = null,
    val localUriString: String? = null,
    val direction: TransferDirection,
    val stage: TransferStage = TransferStage.PREPARING,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long = 0L,
    val startedAtMs: Long = System.currentTimeMillis(),
    val finishedAtMs: Long? = null,
    val state: TransferState,
    val errorMessage: String? = null,
    val isDirectory: Boolean = false,
    val retryTabId: String? = null,
    val cancelFlag: AtomicBoolean = AtomicBoolean(false)
)

class LiveTerminalRuntime(
    val tabId: String,
    val hostId: Long?,
    val emulator: TerminalEmulator,
    val transcriptBuffer: StringBuilder = StringBuilder(),
    val inputLineBuffer: StringBuilder = StringBuilder(),
    @Volatile var transport: ConnectionTransport? = null,
    var connectJob: Job? = null,
    var readerJob: Job? = null,
    var writerJob: Job? = null,
    var flushJob: Job? = null,
    var resolvedConfig: ResolvedHostConfig? = null,
    var sourceHost: HostEntity? = null,
    @Volatile var allowAutoReconnect: Boolean = true,
    val startedAt: Long = System.currentTimeMillis()
) {
    // Strictly ordered FIFO byte queue prevents out-of-order keystrokes on Dispatchers.IO
    private var writeChannel: Channel<ByteArray> = Channel(Channel.UNLIMITED)

    fun startWriter(scope: CoroutineScope, onWriteFailure: (Throwable) -> Unit) {
        writerJob?.cancel()
        writeChannel.close()
        val channel = Channel<ByteArray>(Channel.UNLIMITED)
        writeChannel = channel
        writerJob = scope.launch(Dispatchers.IO) {
            for (bytes in channel) {
                val activeTransport = transport ?: continue
                try {
                    val out = activeTransport.outputStream
                    synchronized(out) {
                        out.write(bytes)
                        out.flush()
                    }
                } catch (t: Throwable) {
                    onWriteFailure(t)
                    break
                }
            }
        }
    }

    fun sendBytes(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        writeChannel.trySend(bytes)
    }

    fun sendText(text: String) {
        if (text.isEmpty()) return
        sendBytes(text.toByteArray(Charsets.UTF_8))
    }

    fun resize(cols: Int, rows: Int) {
        emulator.resize(cols, rows)
        transport?.resizePty(cols, rows)
    }

    fun cancelJobsAndTransport() {
        connectJob?.cancel()
        connectJob = null
        readerJob?.cancel()
        readerJob = null
        writerJob?.cancel()
        writerJob = null
        flushJob?.cancel()
        flushJob = null
        transport?.close()
        transport = null
    }

    fun close() {
        cancelJobsAndTransport()
        writeChannel.close()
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

    val localWorkspace = LocalWorkspaceManager(appContext)

    val serverMonitor = ServerMonitorManager(
        repository = repository,
        defaultThemeIdProvider = { defaultThemeIdProvider() },
        compressionProvider = { defaultCompressionEnabled },
        keepAliveIntervalProvider = { defaultKeepAliveIntervalSec },
        keepAliveMaxCountProvider = { defaultKeepAliveMaxCount },
        onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) },
        onKeyboardInteractive = { prompt -> handleKeyboardInteractive(prompt) }
    )

    private val _localRefreshTick = MutableStateFlow(0)
    val localRefreshTick: StateFlow<Int> = _localRefreshTick.asStateFlow()

    private val _commandHistory = MutableStateFlow<List<String>>(emptyList())
    val commandHistory: StateFlow<List<String>> = _commandHistory.asStateFlow()

    private val runtimes = ConcurrentHashMap<String, LiveTerminalRuntime>()
    private val sftpSessions = ConcurrentHashMap<String, SftpClientSession>()
    private val sftpHosts = ConcurrentHashMap<String, HostEntity>()
    private val sftpSudoPasswords = ConcurrentHashMap<String, String>()
    private val sftpConnectJobs = ConcurrentHashMap<String, Job>()
    private val transferSpeedSamples = ConcurrentHashMap<String, Pair<Long, Long>>()
    private val tunnelHandles = ConcurrentHashMap<Long, ActiveTunnelHandle>()
    private val startingTunnels = ConcurrentHashMap.newKeySet<Long>()

    // Serialize interactive prompts so concurrent Jump Hosts / Multi-Host runs never overwrite & deadlock
    private val hostKeyPromptMutex = Mutex()
    private val kbdIntPromptMutex = Mutex()
    private var networkReconnectJob: Job? = null
    @Volatile
    private var networkMonitorInitialized = false

    @Volatile
    var onBellCallback: () -> Unit = {}

    @Volatile
    var onClipboardCopyCallback: (String) -> Unit = {}

    @Volatile
    var defaultCompressionEnabled: Boolean = false

    @Volatile
    var defaultTerminalType: String = "xterm-256color"

    @Volatile
    var defaultKeepAliveIntervalSec: Int = 60

    @Volatile
    var defaultKeepAliveMaxCount: Int = 3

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
                    if (!networkMonitorInitialized) {
                        networkMonitorInitialized = true
                        return
                    }
                    if (!autoReconnectOnNetworkChange) return
                    // Debounce rapid Wi-Fi <-> Cellular transitions so we never double-reconnect
                    networkReconnectJob?.cancel()
                    networkReconnectJob = scope.launch {
                        delay(1100)
                        val droppedTabs = _terminalTabs.value.filter {
                            (it.status == SessionStatus.DISCONNECTED || it.status == SessionStatus.ERROR) &&
                                (it.protocol == ConnectionProtocol.RESILIENT_SSH || it.protocol == ConnectionProtocol.SSH)
                        }
                        droppedTabs.forEach { tab ->
                            val rt = runtimes[tab.id]
                            if (rt != null &&
                                rt.allowAutoReconnect &&
                                rt.resolvedConfig != null &&
                                rt.connectJob?.isActive != true
                            ) {
                                reconnectTerminalTab(tab.id, defaultThemeIdProvider())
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

    // --- Interactive Prompts (TOFU + 2FA/PAM/Password Keyboard-Interactive) ---

    fun resolveHostKeyPrompt(trusted: Boolean) {
        val current = _hostKeyPrompt.value ?: return
        current.decision.complete(trusted)
        _hostKeyPrompt.value = null
    }

    private suspend fun verifyHostKeyInteractive(prompt: HostKeyVerificationPrompt): Boolean =
        hostKeyPromptMutex.withLock {
            _hostKeyPrompt.value = prompt
            try {
                prompt.decision.await()
            } finally {
                if (_hostKeyPrompt.value === prompt) {
                    _hostKeyPrompt.value = null
                }
            }
        }

    fun resolveKeyboardInteractivePrompt(answers: Array<String>?) {
        val current = _keyboardInteractivePrompt.value ?: return
        current.response.complete(answers)
        _keyboardInteractivePrompt.value = null
    }

    private suspend fun handleKeyboardInteractive(prompt: KeyboardInteractivePrompt): Array<String>? =
        kbdIntPromptMutex.withLock {
            _keyboardInteractivePrompt.value = prompt
            try {
                prompt.response.await()
            } finally {
                if (_keyboardInteractivePrompt.value === prompt) {
                    _keyboardInteractivePrompt.value = null
                }
            }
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

        runtime.connectJob = scope.launch {
            try {
                val transport = SshConnectionEngine.openLocalShell(appContext, defaultTerminalType)
                if (!runtimes.containsKey(tabId)) {
                    transport.close()
                    return@launch
                }
                runtime.transport = transport
                runtime.startWriter(scope) {
                    runCatching { transport.close() }
                }
                updateTabStatus(tabId, SessionStatus.CONNECTED, null)
                runtime.emulator.feedLocalText("TermiusX Local Shell (/system/bin/sh)\n")
                startReaderLoop(tabId, runtime, isTelnet = false, isResilient = false, fallbackThemeId = themeId)
            } catch (c: CancellationException) {
                throw c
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
            isRecordingLog = autoRecordLog,
            connectionSteps = listOf(
                "Starting a new connection to: \"${host.username.ifBlank { "root" }}@${host.address}\" port \"${host.port ?: protocol.defaultPort}\""
            ),
            isFirstTimeConnection = host.lastConnectedAt == null
        )
        val runtime = createRuntime(tabId, host.id.takeIf { it > 0 }, host)
        runtimes[tabId] = runtime
        _terminalTabs.update { it + tab }
        _activeTerminalTabId.value = tabId
        syncForegroundService()

        runtime.connectJob = scope.launch {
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
        defaultThemeId: String,
        resilientAttempt: Int = 0
    ) {
        try {
            val resolved = repository.resolveHostConfig(host, defaultThemeId)
            runtime.resolvedConfig = resolved
            val initialSteps = listOf(
                "Starting a new connection to: \"${resolved.effectiveUsername}@${host.address}\" port \"${resolved.effectivePort}\"",
                "Starting address resolution of \"${host.address}\""
            )
            _terminalTabs.update { list ->
                list.map {
                    if (it.id == tabId) it.copy(
                        title = host.label.ifBlank { host.address },
                        subtitle = "${resolved.effectiveUsername}@${host.address}:${resolved.effectivePort}",
                        themeId = resolved.effectiveThemeId,
                        connectionSteps = if (resilientAttempt == 0) initialSteps else it.connectionSteps
                    ) else it
                }
            }

            val snap = runtime.emulator.snapshot.value
            val transport = when (resolved.protocol) {
                ConnectionProtocol.TELNET -> {
                    appendConnectionStep(tabId, "Opening Telnet socket to ${host.address}:${resolved.effectivePort}...")
                    SshConnectionEngine.openTelnet(host.address, resolved.effectivePort, host.connectTimeoutSec)
                }
                ConnectionProtocol.LOCAL -> SshConnectionEngine.openLocalShell(appContext, defaultTerminalType)
                ConnectionProtocol.SSH, ConnectionProtocol.RESILIENT_SSH -> {
                    if (resilientAttempt == 0) {
                        val viaMsg = if (resolved.effectiveJumpHostId != null) {
                            "Connecting via jump host..."
                        } else {
                            "SSH handshake & authentication..."
                        }
                        appendConnectionStep(tabId, viaMsg)
                    }
                    SshConnectionEngine.openSshShell(
                        config = resolved,
                        repository = repository,
                        fallbackThemeId = defaultThemeId,
                        cols = snap.cols,
                        rows = snap.rows,
                        terminalType = defaultTerminalType,
                        defaultCompression = defaultCompressionEnabled,
                        defaultKeepAliveIntervalSec = defaultKeepAliveIntervalSec,
                        defaultKeepAliveMaxCount = defaultKeepAliveMaxCount,
                        onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) },
                        onKeyboardInteractive = { prompt -> handleKeyboardInteractive(prompt) },
                        onBannerMessage = { banner ->
                            runtime.emulator.feedLocalText("\r\n$banner\r\n")
                        }
                    )
                }
            }

            // Tab may have been closed while SSH handshake was in flight
            if (!runtimes.containsKey(tabId)) {
                transport.close()
                return
            }

            runtime.transport = transport
            runtime.allowAutoReconnect = true

            // Sync latest measured UI viewport PTY size immediately after transport connects
            val latestSnap = runtime.emulator.snapshot.value
            transport.resizePty(latestSnap.cols, latestSnap.rows)

            runtime.startWriter(scope) {
                // Broken pipe / dead TCP socket detected on write -> close to wake reader loop
                runCatching { transport.close() }
            }

            updateTabStatus(tabId, SessionStatus.CONNECTED, null, clearConnectionSteps = true)
            if (host.id > 0) {
                repository.touchHostConnected(host.id)
            }

            // Auto-start port forwards bound to this host when SSH connects
            if (host.id > 0 && (resolved.protocol == ConnectionProtocol.SSH || resolved.protocol == ConnectionProtocol.RESILIENT_SSH)) {
                launchAutoStartTunnels(host.id, defaultThemeId)
                // Lightweight background OS detection (matching Termius OSTypeExecCommand)
                if (host.osIcon == "linux" && transport is com.termiusx.ssh.SshTransport) {
                    scope.launch {
                        val detected = transport.detectRemoteOs()
                        if (!detected.isNullOrBlank() && detected != host.osIcon) {
                            val fresh = repository.getHostById(host.id) ?: return@launch
                            if (fresh.osIcon == "linux") {
                                val updated = fresh.copy(osIcon = detected)
                                repository.saveHost(updated, rawPassword = null, rawProxyPassword = null)
                                runtime.sourceHost = updated
                            }
                        }
                    }
                }
            }

            startReaderLoop(
                tabId = tabId,
                runtime = runtime,
                isTelnet = resolved.protocol == ConnectionProtocol.TELNET,
                isResilient = resolved.protocol == ConnectionProtocol.RESILIENT_SSH,
                fallbackThemeId = defaultThemeId
            )
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (!runtimes.containsKey(tabId)) return
            val isResilient = host.protocol == ConnectionProtocol.RESILIENT_SSH.name
            val msg = SshConnectionEngine.formatConnectionError(t)
            val isAuthOrKeyRejection = "authentication" in msg.lowercase() || "host key" in msg.lowercase()
            if (isAuthOrKeyRejection) {
                runtime.allowAutoReconnect = false
            }
            if (isResilient && resilientAttempt in 1..4 && !isAuthOrKeyRejection) {
                val nextAttempt = resilientAttempt + 1
                val backoffMs = minOf(1500L * (1 shl (resilientAttempt - 1)), 15_000L)
                updateTabStatus(tabId, SessionStatus.RECONNECTING, "Retrying ($nextAttempt/5)...")
                appendConnectionStep(tabId, "Reconnect attempt $nextAttempt/5 in ${backoffMs / 1000}s: $msg")
                delay(backoffMs)
                if (runtimes.containsKey(tabId)) {
                    connectHostIntoRuntime(tabId, runtime, host, defaultThemeId, resilientAttempt = nextAttempt)
                }
            } else {
                appendConnectionStep(tabId, "Connection failed: $msg")
                updateTabStatus(tabId, SessionStatus.ERROR, msg)
            }
        }
    }

    private fun launchAutoStartTunnels(hostId: Long, defaultThemeId: String) {
        scope.launch {
            val rules = repository.getAutoStartTunnelsForHost(hostId)
            rules.forEach { rule ->
                if (!tunnelHandles.containsKey(rule.id) && rule.id !in startingTunnels) {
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
                    if (buf != null && buf.length < 400_000) {
                        synchronized(buf) { buf.appendLine(line) }
                    }
                }
            },
            onDeviceResponse = { resp ->
                runtimeRef?.sendBytes(resp)
            },
            onClipboardCopy = { text ->
                onClipboardCopyCallback(text)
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
            val telnetIac = if (isTelnet) {
                TelnetIacProcessor(
                    terminalType = defaultTerminalType,
                    onRequestNaws = { (transport as? TelnetTransport)?.sendCurrentNaws() }
                )
            } else null

            try {
                while (isActive) {
                    val read = inp.read(buf)
                    if (read <= 0) break
                    if (telnetIac != null) {
                        val cleaned = telnetIac.process(buf, read, transport.outputStream)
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

            if (!runtimes.containsKey(tabId)) return@launch

            val cleanExit = transport.isCleanRemoteExit()
            if (isResilient && !cleanExit && runtime.resolvedConfig != null) {
                updateTabStatus(tabId, SessionStatus.RECONNECTING, "Network dropped — reconnecting (1/5)...")
                runtime.emulator.feedLocalText("\r\n\u001B[33m[Resilient SSH: Reconnecting (1/5)...]\u001B[0m\r\n")
                delay(1500)
                if (!runtimes.containsKey(tabId)) return@launch
                val host = runtime.resolvedConfig!!.host
                runCatching { transport.close() }
                runtime.connectJob = scope.launch {
                    connectHostIntoRuntime(tabId, runtime, host, fallbackThemeId, resilientAttempt = 1)
                }
            } else {
                updateTabStatus(tabId, SessionStatus.DISCONNECTED, null)
                runtime.emulator.feedLocalText("\r\n\u001B[90m[Session disconnected]\u001B[0m\r\n")
            }
        }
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
        synchronized(buf) {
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
    }

    fun sendToTerminal(tabId: String, text: String, recordHistory: Boolean = false) {
        if (text.isEmpty()) return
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
        // Enqueue synchronously into each runtime's FIFO Channel so keystroke order is 100% preserved
        targets.forEach { id ->
            runtimes[id]?.sendText(text)
        }
    }

    fun pasteToTerminal(tabId: String, text: String) {
        if (text.isEmpty()) return
        val targets = resolveTargetTabIds(tabId)
        val normalized = text.replace("\r\n", "\r").replace("\n", "\r")
        targets.forEach { id ->
            val rt = runtimes[id] ?: return@forEach
            val payload = if (rt.emulator.isBracketedPasteEnabled()) {
                "\u001B[200~$normalized\u001B[201~"
            } else {
                normalized
            }
            rt.sendText(payload)
        }
    }

    fun sendArrowKey(
        tabId: String,
        direction: ArrowDirection,
        ctrl: Boolean = false,
        alt: Boolean = false
    ) {
        val targets = resolveTargetTabIds(tabId)
        val code = when (direction) {
            ArrowDirection.UP -> "A"
            ArrowDirection.DOWN -> "B"
            ArrowDirection.RIGHT -> "C"
            ArrowDirection.LEFT -> "D"
        }
        targets.forEach { id ->
            val rt = runtimes[id] ?: return@forEach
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

    /**
     * Sends SGR (1006) or X10 mouse click event when the remote TUI (`tmux`, `htop`, `vim`, `mc`)
     * has enabled terminal mouse reporting.
     */
    fun sendMouseClick(tabId: String, col1Based: Int, row1Based: Int, button: Int = 0) {
        sendMouseEvent(tabId, button, col1Based, row1Based, pressed = true)
        sendMouseEvent(tabId, button, col1Based, row1Based, pressed = false)
    }

    fun sendMouseEvent(tabId: String, button: Int, col1Based: Int, row1Based: Int, pressed: Boolean) {
        val rt = runtimes[tabId] ?: return
        if (!rt.emulator.isMouseReportingEnabled()) return
        val c = col1Based.coerceAtLeast(1)
        val r = row1Based.coerceAtLeast(1)
        if (rt.emulator.isSgrMouseMode()) {
            val suffix = if (pressed) 'M' else 'm'
            rt.sendText("\u001B[<$button;$c;$r$suffix")
        } else if (c <= 223 && r <= 223) {
            val code = if (pressed) button else 3
            val payload = byteArrayOf(
                0x1B, '['.code.toByte(), 'M'.code.toByte(),
                (32 + code).toByte(), (32 + c).toByte(), (32 + r).toByte()
            )
            rt.sendBytes(payload)
        }
    }

    fun sendMouseWheel(tabId: String, up: Boolean, col1Based: Int, row1Based: Int) {
        val button = if (up) 64 else 65
        sendMouseEvent(tabId, button, col1Based, row1Based, pressed = true)
    }

    fun sendFocusEvent(tabId: String, focused: Boolean) {
        val rt = runtimes[tabId] ?: return
        if (!rt.emulator.isFocusReportingEnabled()) return
        rt.sendText(if (focused) "\u001B[I" else "\u001B[O")
    }

    fun sendBytesToTerminal(tabId: String, bytes: ByteArray) {
        val targets = resolveTargetTabIds(tabId)
        targets.forEach { id ->
            runtimes[id]?.sendBytes(bytes)
        }
    }

    fun broadcastToTerminals(tabIds: List<String>, text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) {
            scope.launch { repository.recordCommandHistory(trimmed, null) }
        }
        tabIds.forEach { id ->
            runtimes[id]?.sendText(text)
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

    fun refreshHostForTabs(updatedHost: HostEntity) {
        if (updatedHost.id <= 0) return
        runtimes.values.forEach { rt ->
            if (rt.hostId == updatedHost.id) {
                rt.sourceHost = updatedHost
                rt.resolvedConfig = null
            }
        }
        _terminalTabs.update { list ->
            list.map { tab ->
                if (tab.hostId == updatedHost.id) {
                    tab.copy(
                        title = updatedHost.label.ifBlank { updatedHost.address },
                        subtitle = "${updatedHost.username.ifBlank { "root" }}@${updatedHost.address}"
                    )
                } else tab
            }
        }
    }

    fun reconnectTerminalTab(tabId: String, fallbackThemeId: String) {
        val tab = _terminalTabs.value.firstOrNull { it.id == tabId } ?: return
        val runtime = runtimes[tabId] ?: return
        runtime.allowAutoReconnect = true
        runtime.cancelJobsAndTransport()
        if (tab.protocol == ConnectionProtocol.LOCAL) {
            updateTabStatus(tabId, SessionStatus.CONNECTING, null)
            runtime.connectJob = scope.launch {
                try {
                    val transport = SshConnectionEngine.openLocalShell(appContext, defaultTerminalType)
                    if (!runtimes.containsKey(tabId)) {
                        transport.close()
                        return@launch
                    }
                    runtime.transport = transport
                    runtime.startWriter(scope) { runCatching { transport.close() } }
                    updateTabStatus(tabId, SessionStatus.CONNECTED, null, clearConnectionSteps = true)
                    runtime.emulator.feedLocalText("\r\nTermiusX Local Shell (/system/bin/sh)\n")
                    startReaderLoop(tabId, runtime, false, false, fallbackThemeId)
                } catch (c: CancellationException) {
                    throw c
                } catch (t: Throwable) {
                    updateTabStatus(tabId, SessionStatus.ERROR, t.message ?: "Local shell failed")
                }
            }
        } else {
            val host = runtime.sourceHost ?: runtime.resolvedConfig?.host ?: return
            updateTabStatus(tabId, SessionStatus.CONNECTING, null, clearConnectionSteps = true)
            runtime.connectJob = scope.launch {
                val freshHost = if (host.id > 0) repository.getHostById(host.id) ?: host else host
                runtime.sourceHost = freshHost
                connectHostIntoRuntime(tabId, runtime, freshHost, fallbackThemeId)
            }
        }
    }

    fun closeTerminalTab(tabId: String) {
        val tab = _terminalTabs.value.firstOrNull { it.id == tabId }
        val runtime = runtimes.remove(tabId)
        _broadcastTabIds.update { it - tabId }
        if (runtime != null) {
            if (tab?.isRecordingLog == true) {
                val recordedPrefix = synchronized(runtime.transcriptBuffer) {
                    runtime.transcriptBuffer.toString()
                }
                val screenTail = runtime.emulator.activeScreenPlainText()
                val fullLog = if (recordedPrefix.isNotBlank()) {
                    buildString {
                        append(recordedPrefix)
                        if (screenTail.isNotBlank()) append(screenTail)
                    }
                } else {
                    runtime.emulator.fullTranscriptText()
                }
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
                                defaultKeepAliveIntervalSec = defaultKeepAliveIntervalSec,
                                defaultKeepAliveMaxCount = defaultKeepAliveMaxCount,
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

        val tabId = existing?.id ?: "sftp_${UUID.randomUUID()}"
        sftpHosts[tabId] = host
        val canUseSudo = host.username.trim().lowercase() != "root"
        if (existing == null) {
            val tab = SftpTabState(
                id = tabId,
                hostId = host.id,
                hostLabel = host.label.ifBlank { host.address },
                hostAddress = host.address,
                currentPath = initialPath?.ifBlank { "/" } ?: "/",
                isLoading = true,
                canUseSudo = canUseSudo
            )
            _sftpTabs.update { it + tab }
        } else {
            _sftpTabs.update { list ->
                list.map {
                    if (it.id == tabId) it.copy(
                        isLoading = true,
                        errorMessage = null,
                        canUseSudo = canUseSudo
                    ) else it
                }
            }
        }
        _activeSftpTabId.value = tabId
        syncForegroundService()

        sftpConnectJobs.remove(tabId)?.cancel()
        sftpConnectJobs[tabId] = scope.launch {
            try {
                val resolved = repository.resolveHostConfig(host, defaultThemeId)
                val (chain, primary) = SshConnectionEngine.openSshSessionChain(
                    config = resolved,
                    repository = repository,
                    fallbackThemeId = defaultThemeId,
                    defaultCompression = defaultCompressionEnabled,
                    defaultKeepAliveIntervalSec = defaultKeepAliveIntervalSec,
                    defaultKeepAliveMaxCount = defaultKeepAliveMaxCount,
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
                if (_sftpTabs.value.none { it.id == tabId }) {
                    sftp.close()
                    return@launch
                }
                sftpSessions.put(tabId, sftp)?.close()
                val homeDir = runCatching { sftp.normalizeDir(sftp.pwd()) }.getOrDefault("/")
                val startDir = if (!initialPath.isNullOrBlank() && sftp.exists(initialPath)) {
                    sftp.normalizeDir(initialPath)
                } else {
                    homeDir
                }
                val items = sftp.listDirectory(startDir)
                val canSudoResolved = resolved.effectiveUsername.trim().lowercase() != "root"
                _sftpTabs.update { list ->
                    list.map {
                        if (it.id == tabId) it.copy(
                            currentPath = startDir,
                            homePath = homeDir,
                            pathHistory = (listOf(startDir) + it.pathHistory).distinct().take(16),
                            files = items,
                            isLoading = false,
                            canUseSudo = canSudoResolved,
                            errorMessage = null
                        ) else it
                    }
                }
            } catch (c: CancellationException) {
                throw c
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
            } finally {
                sftpConnectJobs.remove(tabId)
            }
        }
        return tabId
    }

    fun reconnectSftpTab(tabId: String, defaultThemeId: String) {
        val host = sftpHosts[tabId] ?: return
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId }
        sftpSessions.remove(tabId)?.close()
        openSftpSession(host, defaultThemeId, tab?.currentPath)
    }

    fun navigateSftp(tabId: String, path: String, recordBackStack: Boolean = true) {
        val sftp = sftpSessions[tabId]
        if (sftp == null || !sftp.isConnected()) {
            val host = sftpHosts[tabId]
            if (host != null) {
                openSftpSession(host, defaultThemeIdProvider(), path)
            } else {
                setSftpError(tabId, "SFTP session disconnected.")
            }
            return
        }
        val prevTab = _sftpTabs.value.firstOrNull { it.id == tabId }
        val normalizedTarget = sftp.normalizeDir(path)
        _sftpTabs.update { list ->
            list.map { if (it.id == tabId) it.copy(isLoading = true, errorMessage = null) else it }
        }
        scope.launch {
            try {
                val currentTab = _sftpTabs.value.firstOrNull { it.id == tabId }
                val sudoPwd = if (currentTab?.sudoEnabled == true) sftpSudoPasswords[tabId] else null
                val items = try {
                    if (sudoPwd != null) {
                        sftp.sudoListDirectory(normalizedTarget, sudoPwd)
                    } else {
                        sftp.listDirectory(normalizedTarget)
                    }
                } catch (err: Throwable) {
                    if (SftpArchiveHelper.isPermissionDeniedError(err) && currentTab?.canUseSudo == true) {
                        val cached = sftpSudoPasswords[tabId]
                        if (cached != null) {
                            _sftpTabs.update { l -> l.map { if (it.id == tabId) it.copy(sudoEnabled = true) else it } }
                            sftp.sudoListDirectory(normalizedTarget, cached)
                        } else {
                            _sftpTabs.update { l ->
                                l.map {
                                    if (it.id == tabId) it.copy(
                                        isLoading = false,
                                        needsSudoPassword = true,
                                        errorMessage = "Permission denied for $normalizedTarget. Enable Sudo Mode to access."
                                    ) else it
                                }
                            }
                            return@launch
                        }
                    } else {
                        throw err
                    }
                }
                _sftpTabs.update { list ->
                    list.map {
                        if (it.id == tabId) {
                            val nextBack = if (recordBackStack && prevTab != null && prevTab.currentPath != normalizedTarget) {
                                (it.backStack + prevTab.currentPath).takeLast(24)
                            } else it.backStack
                            it.copy(
                                currentPath = normalizedTarget,
                                pathHistory = (listOf(normalizedTarget) + it.pathHistory).distinct().take(16),
                                backStack = nextBack,
                                files = items,
                                isLoading = false,
                                needsSudoPassword = false,
                                errorMessage = null
                            )
                        } else it
                    }
                }
            } catch (t: Throwable) {
                setSftpError(tabId, SshConnectionEngine.formatConnectionError(t))
            }
        }
    }

    fun sftpGoBack(tabId: String) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val prev = tab.backStack.lastOrNull()
        if (prev != null) {
            _sftpTabs.update { list ->
                list.map { if (it.id == tabId) it.copy(backStack = it.backStack.dropLast(1)) else it }
            }
            navigateSftp(tabId, prev, recordBackStack = false)
        } else if (tab.currentPath != "/") {
            val parent = tab.currentPath.trimEnd('/').substringBeforeLast('/', "").ifEmpty { "/" }
            navigateSftp(tabId, parent, recordBackStack = false)
        }
    }

    fun sftpGoHome(tabId: String) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        navigateSftp(tabId, tab.homePath.ifBlank { "/" })
    }

    fun enableSftpSudo(tabId: String, password: String) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        if (password.isEmpty()) return
        sftpSudoPasswords[tabId] = password
        _sftpTabs.update { list ->
            list.map {
                if (it.id == tabId) it.copy(sudoEnabled = true, needsSudoPassword = false) else it
            }
        }
        navigateSftp(tabId, tab.currentPath, recordBackStack = false)
    }

    fun disableSftpSudo(tabId: String) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        _sftpTabs.update { list ->
            list.map {
                if (it.id == tabId) it.copy(sudoEnabled = false, needsSudoPassword = false) else it
            }
        }
        navigateSftp(tabId, tab.currentPath, recordBackStack = false)
    }

    fun dismissSftpSudoPrompt(tabId: String) {
        _sftpTabs.update { list ->
            list.map { if (it.id == tabId) it.copy(needsSudoPassword = false) else it }
        }
    }

    fun requestSftpSudoPrompt(tabId: String) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val cached = sftpSudoPasswords[tabId]
        if (cached != null) {
            _sftpTabs.update { list ->
                list.map { if (it.id == tabId) it.copy(sudoEnabled = true, needsSudoPassword = false) else it }
            }
            navigateSftp(tabId, tab.currentPath, recordBackStack = false)
        } else {
            _sftpTabs.update { list ->
                list.map { if (it.id == tabId) it.copy(needsSudoPassword = true) else it }
            }
        }
    }

    private fun setSftpError(tabId: String, message: String) {
        _sftpTabs.update { list ->
            list.map {
                if (it.id == tabId) it.copy(isLoading = false, errorMessage = message) else it
            }
        }
    }

    fun toggleSftpHidden(tabId: String) {
        _sftpTabs.update { list ->
            list.map { if (it.id == tabId) it.copy(showHidden = !it.showHidden) else it }
        }
    }

    fun sftpMkdir(tabId: String, folderName: String) {
        val cleanName = folderName.trim()
        if (cleanName.isEmpty() || cleanName.contains('/')) {
            setSftpError(tabId, "Invalid folder name.")
            return
        }
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        val newPath = sftp.joinRemotePath(tab.currentPath, cleanName)
        scope.launch {
            val sudoPwd = if (tab.sudoEnabled) sftpSudoPasswords[tabId] else null
            runCatching {
                if (sudoPwd != null) {
                    sftp.runSudo("mkdir -p ${SftpArchiveHelper.shellSingleQuote(newPath)}", sudoPwd)
                } else {
                    sftp.mkdir(newPath)
                }
            }
                .onSuccess { navigateSftp(tabId, tab.currentPath, recordBackStack = false) }
                .onFailure { err ->
                    if (SftpArchiveHelper.isPermissionDeniedError(err) && tab.canUseSudo) {
                        requestSftpSudoPrompt(tabId)
                    } else {
                        setSftpError(tabId, "Create folder failed: ${err.message}")
                    }
                }
        }
    }

    fun sftpCreateFile(tabId: String, fileName: String) {
        val cleanName = fileName.trim()
        if (cleanName.isEmpty() || cleanName.contains('/') || cleanName == "." || cleanName == "..") {
            setSftpError(tabId, "Invalid file name.")
            return
        }
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        val newPath = sftp.joinRemotePath(tab.currentPath, cleanName)
        scope.launch {
            val sudoPwd = if (tab.sudoEnabled) sftpSudoPasswords[tabId] else null
            runCatching {
                if (sudoPwd != null) {
                    sftp.runSudo("touch ${SftpArchiveHelper.shellSingleQuote(newPath)}", sudoPwd)
                } else {
                    sftp.createEmptyFile(newPath)
                }
            }
                .onSuccess { navigateSftp(tabId, tab.currentPath, recordBackStack = false) }
                .onFailure { err ->
                    if (SftpArchiveHelper.isPermissionDeniedError(err) && tab.canUseSudo) {
                        requestSftpSudoPrompt(tabId)
                    } else {
                        setSftpError(tabId, "Create file failed: ${err.message}")
                    }
                }
        }
    }

    fun sftpRename(tabId: String, item: SftpFileItem, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty() || cleanName.contains('/')) {
            setSftpError(tabId, "Invalid file name.")
            return
        }
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        val parent = item.fullPath.substringBeforeLast('/', "")
        val newPath = if (parent.isEmpty()) "/$cleanName" else "$parent/$cleanName"
        scope.launch {
            val sudoPwd = if (tab.sudoEnabled) sftpSudoPasswords[tabId] else null
            runCatching {
                if (sudoPwd != null) {
                    sftp.runSudo(
                        "mv ${SftpArchiveHelper.shellSingleQuote(item.fullPath)} ${SftpArchiveHelper.shellSingleQuote(newPath)}",
                        sudoPwd
                    )
                } else {
                    sftp.rename(item.fullPath, newPath)
                }
            }
                .onSuccess { navigateSftp(tabId, tab.currentPath, recordBackStack = false) }
                .onFailure { err -> setSftpError(tabId, "Rename failed: ${err.message}") }
        }
    }

    fun sftpDuplicate(tabId: String, item: SftpFileItem) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        scope.launch {
            runCatching {
                val destPath = sftp.resolveUniquePath(tab.currentPath, item.name)
                val sudoPwd = if (tab.sudoEnabled) sftpSudoPasswords[tabId] else null
                if (sudoPwd != null) {
                    sftp.runSudo(
                        "cp -a ${SftpArchiveHelper.shellSingleQuote(item.fullPath)} ${SftpArchiveHelper.shellSingleQuote(destPath)}",
                        sudoPwd
                    )
                } else {
                    sftp.duplicateRemote(item.fullPath, destPath)
                }
            }
                .onSuccess { navigateSftp(tabId, tab.currentPath, recordBackStack = false) }
                .onFailure { err -> setSftpError(tabId, "Duplicate failed: ${err.message}") }
        }
    }

    suspend fun sftpDecompress(tabId: String, item: SftpFileItem): Result<String> = withContext(Dispatchers.IO) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId }
            ?: return@withContext Result.failure(IllegalStateException("SFTP session not found"))
        val sftp = sftpSessions[tabId]
            ?: return@withContext Result.failure(IllegalStateException("SFTP disconnected"))
        val cmd = SftpArchiveHelper.getDecompressCommand(item.fullPath)
            ?: return@withContext Result.failure(IllegalStateException("Unsupported archive format: ${item.name}"))
        runCatching {
            val sudoPwd = if (tab.sudoEnabled) sftpSudoPasswords[tabId] else null
            val out = if (sudoPwd != null) {
                sftp.runSudo(cmd, sudoPwd, timeoutMs = 300_000L)
            } else {
                val res = sftp.execShellCommand(cmd, timeoutMs = 300_000L)
                val combined = (res.stdout + "\n" + res.stderr).trim()
                if (res.exitCode != 0) {
                    error(combined.ifBlank { "Extract failed with exit code ${res.exitCode}" })
                }
                combined.ifBlank { "Extracted ${item.name} successfully." }
            }
            navigateSftp(tabId, tab.currentPath, recordBackStack = false)
            out
        }
    }

    fun sftpChmod(tabId: String, item: SftpFileItem, octalString: String, recursive: Boolean = false) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        val cleanOctal = octalString.trim()
        val mode = cleanOctal.toIntOrNull(8)
        if (mode == null || cleanOctal.length !in 3..4) {
            setSftpError(tabId, "Invalid octal permission mode.")
            return
        }
        scope.launch {
            val sudoPwd = if (tab.sudoEnabled) sftpSudoPasswords[tabId] else null
            runCatching {
                val flag = if (recursive && item.isDirectory) "-R " else ""
                if (sudoPwd != null) {
                    sftp.runSudo(
                        "chmod $flag$cleanOctal ${SftpArchiveHelper.shellSingleQuote(item.fullPath)}",
                        sudoPwd
                    )
                } else if (recursive && item.isDirectory) {
                    val res = sftp.execShellCommand("chmod -R $cleanOctal ${SftpArchiveHelper.shellSingleQuote(item.fullPath)}")
                    if (res.exitCode != 0) error(res.stderr.ifBlank { "chmod failed" })
                } else {
                    sftp.chmod(mode, item.fullPath)
                }
            }
                .onSuccess { navigateSftp(tabId, tab.currentPath, recordBackStack = false) }
                .onFailure { err -> setSftpError(tabId, "chmod failed: ${err.message}") }
        }
    }

    fun sftpDelete(tabId: String, item: SftpFileItem) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        scope.launch {
            val sudoPwd = if (tab.sudoEnabled) sftpSudoPasswords[tabId] else null
            runCatching {
                val isDir = item.isDirectory && !item.isSymlink
                if (sudoPwd != null) {
                    val flag = if (isDir) "-rf" else "-f"
                    sftp.runSudo("rm $flag ${SftpArchiveHelper.shellSingleQuote(item.fullPath)}", sudoPwd)
                } else {
                    sftp.delete(item.fullPath, isDir)
                }
            }
                .onSuccess { navigateSftp(tabId, tab.currentPath, recordBackStack = false) }
                .onFailure { err -> setSftpError(tabId, "Delete failed: ${err.message}") }
        }
    }

    fun sftpBatchDelete(tabId: String, items: List<SftpFileItem>) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        scope.launch {
            var firstError: String? = null
            val sudoPwd = if (tab.sudoEnabled) sftpSudoPasswords[tabId] else null
            items.forEach { item ->
                runCatching {
                    val isDir = item.isDirectory && !item.isSymlink
                    if (sudoPwd != null) {
                        val flag = if (isDir) "-rf" else "-f"
                        sftp.runSudo("rm $flag ${SftpArchiveHelper.shellSingleQuote(item.fullPath)}", sudoPwd)
                    } else {
                        sftp.delete(item.fullPath, isDir)
                    }
                }.onFailure { if (firstError == null) firstError = it.message }
            }
            navigateSftp(tabId, tab.currentPath, recordBackStack = false)
            firstError?.let { setSftpError(tabId, "Some items could not be deleted: $it") }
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
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId }
        val sudoPwd = if (tab?.sudoEnabled == true) sftpSudoPasswords[tabId] else null
        runCatching {
            if (sudoPwd != null) sftp.sudoReadTextFile(remotePath, sudoPwd)
            else sftp.readTextFile(remotePath)
        }
    }

    suspend fun sftpWriteText(tabId: String, remotePath: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        val sftp = sftpSessions[tabId] ?: return@withContext Result.failure(IllegalStateException("SFTP disconnected"))
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId }
        val sudoPwd = if (tab?.sudoEnabled == true) sftpSudoPasswords[tabId] else null
        runCatching {
            if (sudoPwd != null) sftp.sudoWriteTextFile(remotePath, content, sudoPwd)
            else sftp.writeTextFile(remotePath, content)
        }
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

    private fun recordProgressWithSpeed(transferId: String, done: Long, total: Long) {
        val now = System.currentTimeMillis()
        val prev = transferSpeedSamples[transferId]
        var computedSpeed: Long? = null
        if (prev == null) {
            transferSpeedSamples[transferId] = now to done
        } else {
            val elapsed = now - prev.first
            if (elapsed >= 350L) {
                val deltaBytes = (done - prev.second).coerceAtLeast(0L)
                computedSpeed = (deltaBytes * 1000L) / elapsed
                transferSpeedSamples[transferId] = now to done
            }
        }
        updateTransfer(transferId) {
            it.copy(
                stage = TransferStage.TRANSFERRING,
                bytesTransferred = done,
                totalBytes = total.coerceAtLeast(done),
                speedBytesPerSec = computedSpeed ?: it.speedBytesPerSec
            )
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
            remotePath = sftp.joinRemotePath(tab.currentPath, name),
            localUriString = uri.toString(),
            direction = TransferDirection.UPLOAD,
            stage = TransferStage.CONNECTING,
            bytesTransferred = 0L,
            totalBytes = size,
            state = TransferState.IN_PROGRESS,
            retryTabId = tabId,
            cancelFlag = cancelFlag
        )
        _transfers.update { listOf(item) + it }
        syncForegroundService()

        scope.launch {
            try {
                val targetDir = tab.currentPath
                val sudoPwd = if (tab.sudoEnabled) sftpSudoPasswords[tabId] else null
                if (sudoPwd != null && !sftp.checkWritable(targetDir)) {
                    val tmpName = "tx_${System.currentTimeMillis()}_$name"
                    val uploadedTmp = sftp.uploadFromUri(
                        contentResolver = appContext.contentResolver,
                        sourceUri = uri,
                        remoteDir = "/tmp",
                        overrideFileName = tmpName,
                        cancelled = cancelFlag
                    ) { done, total -> recordProgressWithSpeed(transferId, done, total) }
                    if (!cancelFlag.get()) {
                        val finalPath = sftp.joinRemotePath(targetDir, name)
                        sftp.runSudo(
                            "mv ${SftpArchiveHelper.shellSingleQuote(uploadedTmp)} ${SftpArchiveHelper.shellSingleQuote(finalPath)}",
                            sudoPwd
                        )
                    }
                } else {
                    sftp.uploadFromUri(
                        contentResolver = appContext.contentResolver,
                        sourceUri = uri,
                        remoteDir = targetDir,
                        overrideFileName = name,
                        cancelled = cancelFlag
                    ) { done, total -> recordProgressWithSpeed(transferId, done, total) }
                }
                val finalState = if (cancelFlag.get()) TransferState.CANCELLED else TransferState.COMPLETED
                val finalStage = if (cancelFlag.get()) TransferStage.CANCELLED else TransferStage.FINISHED
                updateTransfer(transferId) {
                    it.copy(
                        state = finalState,
                        stage = finalStage,
                        speedBytesPerSec = 0L,
                        finishedAtMs = System.currentTimeMillis()
                    )
                }
                navigateSftp(tabId, targetDir, recordBackStack = false)
            } catch (t: Throwable) {
                updateTransfer(transferId) {
                    if (cancelFlag.get()) {
                        it.copy(
                            state = TransferState.CANCELLED,
                            stage = TransferStage.CANCELLED,
                            speedBytesPerSec = 0L,
                            finishedAtMs = System.currentTimeMillis(),
                            errorMessage = null
                        )
                    } else {
                        it.copy(
                            state = TransferState.FAILED,
                            stage = TransferStage.ERROR,
                            speedBytesPerSec = 0L,
                            finishedAtMs = System.currentTimeMillis(),
                            errorMessage = SshConnectionEngine.formatConnectionError(t)
                        )
                    }
                }
            } finally {
                transferSpeedSamples.remove(transferId)
                syncForegroundService()
            }
        }
    }

    fun enqueueSftpUploadFromLocalFiles(
        tabId: String,
        localFiles: List<File>,
        onBatchComplete: (() -> Unit)? = null
    ) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        if (localFiles.isEmpty()) return

        val targetRemoteDir = tab.currentPath
        localFiles.forEachIndexed { idx, file ->
            val transferId = "tx_${UUID.randomUUID()}"
            val cancelFlag = AtomicBoolean(false)
            val totalHint = if (file.isDirectory) {
                file.walkTopDown().filter { it.isFile }.sumOf { it.length() }.coerceAtLeast(1L)
            } else {
                file.length().coerceAtLeast(1L)
            }
            val item = SftpTransferItem(
                id = transferId,
                hostLabel = tab.hostLabel,
                fileName = file.name,
                remotePath = sftp.joinRemotePath(targetRemoteDir, file.name),
                localFilePath = file.absolutePath,
                direction = TransferDirection.UPLOAD,
                stage = TransferStage.CONNECTING,
                bytesTransferred = 0L,
                totalBytes = totalHint,
                state = TransferState.IN_PROGRESS,
                isDirectory = file.isDirectory,
                retryTabId = tabId,
                cancelFlag = cancelFlag
            )
            _transfers.update { listOf(item) + it }
            syncForegroundService()

            scope.launch {
                try {
                    if (file.isDirectory) {
                        sftp.uploadDirectoryRecursive(
                            localDir = file,
                            remoteTargetDir = targetRemoteDir,
                            cancelled = cancelFlag
                        ) { done, total -> recordProgressWithSpeed(transferId, done, total) }
                    } else {
                        val sudoPwd = if (tab.sudoEnabled) sftpSudoPasswords[tabId] else null
                        if (sudoPwd != null && !sftp.checkWritable(targetRemoteDir)) {
                            val tmpName = "tx_${System.currentTimeMillis()}_${file.name}"
                            val uploadedTmp = sftp.uploadFromFile(
                                sourceFile = file,
                                remoteDir = "/tmp",
                                overrideFileName = tmpName,
                                cancelled = cancelFlag
                            ) { done, total -> recordProgressWithSpeed(transferId, done, total) }
                            if (!cancelFlag.get()) {
                                val finalPath = sftp.joinRemotePath(targetRemoteDir, file.name)
                                sftp.runSudo(
                                    "mv ${SftpArchiveHelper.shellSingleQuote(uploadedTmp)} ${SftpArchiveHelper.shellSingleQuote(finalPath)}",
                                    sudoPwd
                                )
                            }
                        } else {
                            sftp.uploadFromFile(
                                sourceFile = file,
                                remoteDir = targetRemoteDir,
                                cancelled = cancelFlag
                            ) { done, total -> recordProgressWithSpeed(transferId, done, total) }
                        }
                    }
                    val finalState = if (cancelFlag.get()) TransferState.CANCELLED else TransferState.COMPLETED
                    val finalStage = if (cancelFlag.get()) TransferStage.CANCELLED else TransferStage.FINISHED
                    updateTransfer(transferId) {
                        it.copy(
                            state = finalState,
                            stage = finalStage,
                            speedBytesPerSec = 0L,
                            finishedAtMs = System.currentTimeMillis()
                        )
                    }
                    navigateSftp(tabId, targetRemoteDir, recordBackStack = false)
                    if (idx == localFiles.lastIndex) onBatchComplete?.invoke()
                } catch (t: Throwable) {
                    updateTransfer(transferId) {
                        if (cancelFlag.get()) {
                            it.copy(
                                state = TransferState.CANCELLED,
                                stage = TransferStage.CANCELLED,
                                speedBytesPerSec = 0L,
                                finishedAtMs = System.currentTimeMillis(),
                                errorMessage = null
                            )
                        } else {
                            it.copy(
                                state = TransferState.FAILED,
                                stage = TransferStage.ERROR,
                                speedBytesPerSec = 0L,
                                finishedAtMs = System.currentTimeMillis(),
                                errorMessage = SshConnectionEngine.formatConnectionError(t)
                            )
                        }
                    }
                } finally {
                    transferSpeedSamples.remove(transferId)
                    syncForegroundService()
                }
            }
        }
    }

    fun enqueueSftpDownloadToLocalDir(
        tabId: String,
        remoteItems: List<SftpFileItem>,
        localTargetDir: File,
        onBatchComplete: (() -> Unit)? = null
    ) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        if (remoteItems.isEmpty()) return
        localTargetDir.mkdirs()

        remoteItems.forEachIndexed { idx, remoteItem ->
            val targetLocal = localWorkspace.resolveUniqueLocalFile(localTargetDir, remoteItem.name)
            val transferId = "tx_${UUID.randomUUID()}"
            val cancelFlag = AtomicBoolean(false)
            val item = SftpTransferItem(
                id = transferId,
                hostLabel = tab.hostLabel,
                fileName = remoteItem.name,
                remotePath = remoteItem.fullPath,
                localFilePath = targetLocal.absolutePath,
                direction = TransferDirection.DOWNLOAD,
                stage = TransferStage.CONNECTING,
                bytesTransferred = 0L,
                totalBytes = remoteItem.sizeBytes.coerceAtLeast(1L),
                state = TransferState.IN_PROGRESS,
                isDirectory = remoteItem.isDirectory,
                retryTabId = tabId,
                cancelFlag = cancelFlag
            )
            _transfers.update { listOf(item) + it }
            syncForegroundService()

            scope.launch {
                try {
                    if (remoteItem.isDirectory) {
                        sftp.downloadDirectoryRecursive(
                            remoteDir = remoteItem.fullPath,
                            targetLocalDir = targetLocal,
                            cancelled = cancelFlag
                        ) { done, total -> recordProgressWithSpeed(transferId, done, total) }
                    } else {
                        sftp.downloadToFile(
                            remotePath = remoteItem.fullPath,
                            targetFile = targetLocal,
                            totalBytesHint = remoteItem.sizeBytes,
                            cancelled = cancelFlag
                        ) { done, total -> recordProgressWithSpeed(transferId, done, total) }
                    }
                    val finalState = if (cancelFlag.get()) TransferState.CANCELLED else TransferState.COMPLETED
                    val finalStage = if (cancelFlag.get()) TransferStage.CANCELLED else TransferStage.FINISHED
                    updateTransfer(transferId) {
                        it.copy(
                            state = finalState,
                            stage = finalStage,
                            speedBytesPerSec = 0L,
                            finishedAtMs = System.currentTimeMillis()
                        )
                    }
                    _localRefreshTick.update { it + 1 }
                    if (idx == remoteItems.lastIndex) onBatchComplete?.invoke()
                } catch (t: Throwable) {
                    updateTransfer(transferId) {
                        if (cancelFlag.get()) {
                            it.copy(
                                state = TransferState.CANCELLED,
                                stage = TransferStage.CANCELLED,
                                speedBytesPerSec = 0L,
                                finishedAtMs = System.currentTimeMillis(),
                                errorMessage = null
                            )
                        } else {
                            it.copy(
                                state = TransferState.FAILED,
                                stage = TransferStage.ERROR,
                                speedBytesPerSec = 0L,
                                finishedAtMs = System.currentTimeMillis(),
                                errorMessage = SshConnectionEngine.formatConnectionError(t)
                            )
                        }
                    }
                } finally {
                    transferSpeedSamples.remove(transferId)
                    syncForegroundService()
                }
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
            localUriString = targetUri.toString(),
            direction = TransferDirection.DOWNLOAD,
            stage = TransferStage.CONNECTING,
            bytesTransferred = 0L,
            totalBytes = remoteItem.sizeBytes.coerceAtLeast(1L),
            state = TransferState.IN_PROGRESS,
            retryTabId = tabId,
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
                ) { done, total -> recordProgressWithSpeed(transferId, done, total) }
                val finalState = if (cancelFlag.get()) TransferState.CANCELLED else TransferState.COMPLETED
                val finalStage = if (cancelFlag.get()) TransferStage.CANCELLED else TransferStage.FINISHED
                updateTransfer(transferId) {
                    it.copy(
                        state = finalState,
                        stage = finalStage,
                        speedBytesPerSec = 0L,
                        finishedAtMs = System.currentTimeMillis()
                    )
                }
            } catch (t: Throwable) {
                updateTransfer(transferId) {
                    if (cancelFlag.get()) {
                        it.copy(
                            state = TransferState.CANCELLED,
                            stage = TransferStage.CANCELLED,
                            speedBytesPerSec = 0L,
                            finishedAtMs = System.currentTimeMillis(),
                            errorMessage = null
                        )
                    } else {
                        it.copy(
                            state = TransferState.FAILED,
                            stage = TransferStage.ERROR,
                            speedBytesPerSec = 0L,
                            finishedAtMs = System.currentTimeMillis(),
                            errorMessage = SshConnectionEngine.formatConnectionError(t)
                        )
                    }
                }
            } finally {
                transferSpeedSamples.remove(transferId)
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
            stage = TransferStage.CONNECTING,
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
                ) { done, total -> recordProgressWithSpeed(transferId, done, total) }
                val finalState = if (cancelFlag.get()) TransferState.CANCELLED else TransferState.COMPLETED
                val finalStage = if (cancelFlag.get()) TransferStage.CANCELLED else TransferStage.FINISHED
                updateTransfer(transferId) {
                    it.copy(
                        state = finalState,
                        stage = finalStage,
                        speedBytesPerSec = 0L,
                        finishedAtMs = System.currentTimeMillis()
                    )
                }
                navigateSftp(dstTabId, dstTab.currentPath, recordBackStack = false)
            } catch (t: Throwable) {
                updateTransfer(transferId) {
                    if (cancelFlag.get()) {
                        it.copy(
                            state = TransferState.CANCELLED,
                            stage = TransferStage.CANCELLED,
                            speedBytesPerSec = 0L,
                            finishedAtMs = System.currentTimeMillis(),
                            errorMessage = null
                        )
                    } else {
                        it.copy(
                            state = TransferState.FAILED,
                            stage = TransferStage.ERROR,
                            speedBytesPerSec = 0L,
                            finishedAtMs = System.currentTimeMillis(),
                            errorMessage = SshConnectionEngine.formatConnectionError(t)
                        )
                    }
                }
            } finally {
                transferSpeedSamples.remove(transferId)
                syncForegroundService()
            }
        }
    }

    fun retryTransfer(tx: SftpTransferItem) {
        val tabId = tx.retryTabId ?: _activeSftpTabId.value ?: return
        when (tx.direction) {
            TransferDirection.UPLOAD -> {
                val localPath = tx.localFilePath
                val uriStr = tx.localUriString
                if (localPath != null && File(localPath).exists()) {
                    removeTransfer(tx.id)
                    enqueueSftpUploadFromLocalFiles(tabId, listOf(File(localPath)))
                } else if (uriStr != null) {
                    removeTransfer(tx.id)
                    enqueueSftpUpload(tabId, android.net.Uri.parse(uriStr), tx.fileName)
                }
            }
            TransferDirection.DOWNLOAD -> {
                val localPath = tx.localFilePath
                val uriStr = tx.localUriString
                val syntheticItem = SftpFileItem(
                    name = tx.fileName,
                    fullPath = tx.remotePath,
                    isDirectory = tx.isDirectory,
                    isSymlink = false,
                    sizeBytes = tx.totalBytes,
                    modifiedEpochSec = 0L,
                    permissionsString = "----------",
                    octalPermissions = 0x1A4
                )
                if (localPath != null) {
                    val parent = File(localPath).parentFile ?: localWorkspace.defaultRootDir()
                    removeTransfer(tx.id)
                    enqueueSftpDownloadToLocalDir(tabId, listOf(syntheticItem), parent)
                } else if (uriStr != null) {
                    removeTransfer(tx.id)
                    enqueueSftpDownload(tabId, syntheticItem, android.net.Uri.parse(uriStr))
                }
            }
            TransferDirection.COPY -> Unit
        }
    }

    fun removeTransfer(transferId: String) {
        transferSpeedSamples.remove(transferId)
        _transfers.update { list -> list.filterNot { it.id == transferId } }
    }

    fun cancelTransfer(transferId: String) {
        _transfers.value.firstOrNull { it.id == transferId }?.cancelFlag?.set(true)
        updateTransfer(transferId) {
            it.copy(
                state = TransferState.CANCELLED,
                stage = TransferStage.CANCELLED,
                speedBytesPerSec = 0L,
                finishedAtMs = System.currentTimeMillis()
            )
        }
        transferSpeedSamples.remove(transferId)
        syncForegroundService()
    }

    fun clearCompletedTransfers() {
        _transfers.update { list -> list.filter { it.state == TransferState.IN_PROGRESS } }
    }

    fun closeSftpTab(tabId: String) {
        sftpConnectJobs.remove(tabId)?.cancel()
        sftpHosts.remove(tabId)
        sftpSudoPasswords.remove(tabId)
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

        // Prevent duplicate concurrent starts if user taps switch twice rapidly
        if (!startingTunnels.add(rule.id)) return

        scope.launch {
            var openedChain: List<com.jcraft.jsch.Session>? = null
            try {
                val host = repository.getHostById(rule.hostId)
                    ?: error("Parent SSH host not found")
                val resolved = repository.resolveHostConfig(host, defaultThemeId)
                val (chain, primary) = SshConnectionEngine.openSshSessionChain(
                    config = resolved,
                    repository = repository,
                    fallbackThemeId = defaultThemeId,
                    defaultCompression = defaultCompressionEnabled,
                    defaultKeepAliveIntervalSec = defaultKeepAliveIntervalSec,
                    defaultKeepAliveMaxCount = defaultKeepAliveMaxCount,
                    onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) },
                    onKeyboardInteractive = { prompt -> handleKeyboardInteractive(prompt) }
                )
                openedChain = chain
                val handle = TunnelEngine.startTunnel(
                    rule = rule,
                    sessionsChain = chain,
                    primarySession = primary,
                    onSessionDropped = {
                        val removed = tunnelHandles.remove(rule.id)
                        if (removed != null) {
                            _activeTunnels.update { it - rule.id }
                            syncForegroundService()
                        }
                    }
                )
                tunnelHandles[rule.id] = handle
                _activeTunnels.update { it + (rule.id to true) }
                syncForegroundService()
            } catch (t: Throwable) {
                // Clean up SSH session chain if bind/forwarding failed after SSH connect
                openedChain?.asReversed()?.forEach { runCatching { it.disconnect() } }
                withContext(Dispatchers.Main) {
                    onError(SshConnectionEngine.formatConnectionError(t))
                }
            } finally {
                startingTunnels.remove(rule.id)
            }
        }
    }

    fun disconnectAll() {
        networkReconnectJob?.cancel()
        val termIds = _terminalTabs.value.map { it.id }
        termIds.forEach { closeTerminalTab(it) }
        val sftpIds = _sftpTabs.value.map { it.id }
        sftpIds.forEach { closeSftpTab(it) }
        sftpSudoPasswords.clear()
        transferSpeedSamples.clear()
        val activeHandles = tunnelHandles.values.toList()
        tunnelHandles.clear()
        startingTunnels.clear()
        _activeTunnels.value = emptyMap()
        _transfers.value.forEach { it.cancelFlag.set(true) }
        _broadcastTabIds.value = emptySet()
        serverMonitor.releaseAll()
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
        serverMonitor.shutdown()
        disconnectAll()
        scope.cancel()
    }

    private fun updateTransfer(id: String, transform: (SftpTransferItem) -> SftpTransferItem) {
        _transfers.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun appendConnectionStep(tabId: String, step: String) {
        _terminalTabs.update { list ->
            list.map {
                if (it.id == tabId) it.copy(connectionSteps = (it.connectionSteps + step).takeLast(6))
                else it
            }
        }
    }

    private fun updateTabStatus(
        tabId: String,
        status: SessionStatus,
        error: String?,
        clearConnectionSteps: Boolean = false
    ) {
        _terminalTabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    it.copy(
                        status = status,
                        errorMessage = error,
                        connectionSteps = if (clearConnectionSteps) emptyList() else it.connectionSteps,
                        isFirstTimeConnection = if (status == SessionStatus.CONNECTED) false else it.isFirstTimeConnection
                    )
                } else it
            }
        }
        syncForegroundService()
    }
}
