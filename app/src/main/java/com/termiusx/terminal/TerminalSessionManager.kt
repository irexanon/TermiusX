package com.termiusx.terminal

import android.content.Context
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.local.SessionLogEntity
import com.termiusx.data.repository.ResolvedHostConfig
import com.termiusx.data.repository.VaultRepository
import com.termiusx.ssh.ActiveTunnelHandle
import com.termiusx.ssh.ConnectionTransport
import com.termiusx.ssh.HostKeyVerificationPrompt
import com.termiusx.ssh.SftpClientSession
import com.termiusx.ssh.SftpFileItem
import com.termiusx.ssh.SshConnectionEngine
import com.termiusx.ssh.TunnelEngine
import com.jcraft.jsch.ChannelSftp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

enum class TransferDirection { UPLOAD, DOWNLOAD }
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
    val emulator: TerminalEmulator,
    val transcriptBuffer: StringBuilder = StringBuilder(),
    var transport: ConnectionTransport? = null,
    var readerJob: Job? = null,
    var resolvedConfig: ResolvedHostConfig? = null,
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

    private val _commandHistory = MutableStateFlow<List<String>>(
        listOf(
            "ls -la",
            "htop",
            "docker ps",
            "systemctl status",
            "tail -f /var/log/syslog",
            "df -h",
            "uname -a"
        )
    )
    val commandHistory: StateFlow<List<String>> = _commandHistory.asStateFlow()

    private val runtimes = ConcurrentHashMap<String, LiveTerminalRuntime>()
    private val sftpSessions = ConcurrentHashMap<String, SftpClientSession>()
    private val tunnelHandles = ConcurrentHashMap<Long, ActiveTunnelHandle>()

    var onBellCallback: () -> Unit = {}

    fun getEmulator(tabId: String): TerminalEmulator? = runtimes[tabId]?.emulator

    fun clearCommandHistory() {
        _commandHistory.value = emptyList()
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

    fun resolveHostKeyPrompt(trusted: Boolean) {
        val current = _hostKeyPrompt.value ?: return
        current.decision.complete(trusted)
        _hostKeyPrompt.value = null
    }

    private suspend fun verifyHostKeyInteractive(prompt: HostKeyVerificationPrompt): Boolean {
        _hostKeyPrompt.value = prompt
        return prompt.decision.await()
    }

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
        val runtime = createRuntime(tabId, null, "Local Shell", "/system/bin/sh", ConnectionProtocol.LOCAL)
        runtimes[tabId] = runtime
        _terminalTabs.update { it + tab }
        _activeTerminalTabId.value = tabId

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
        val runtime = createRuntime(tabId, host.id.takeIf { it > 0 }, tab.title, host.address, protocol)
        runtimes[tabId] = runtime
        _terminalTabs.update { it + tab }
        _activeTerminalTabId.value = tabId

        scope.launch {
            connectHostIntoRuntime(tabId, runtime, host, defaultThemeId)
        }
        return tabId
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
                    SshConnectionEngine.openTelnet(host.address, resolved.effectivePort)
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
                        onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) }
                    )
                }
            }

            runtime.transport = transport
            updateTabStatus(tabId, SessionStatus.CONNECTED, null)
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

    private fun createRuntime(
        tabId: String,
        hostId: Long?,
        hostLabel: String,
        hostAddress: String,
        protocol: ConnectionProtocol
    ): LiveTerminalRuntime {
        var runtimeRef: LiveTerminalRuntime? = null
        val emulator = TerminalEmulator(
            onBell = { onBellCallback() },
            onTitleChange = { newTitle ->
                if (newTitle.isNotBlank()) {
                    _terminalTabs.update { list ->
                        list.map { if (it.id == tabId) it.copy(title = newTitle) else it }
                    }
                }
            },
            onTranscriptLine = { line ->
                val isRec = _terminalTabs.value.firstOrNull { it.id == tabId }?.isRecordingLog == true
                if (isRec) {
                    val buf = runtimeRef?.transcriptBuffer
                    if (buf != null && buf.length < 250_000) {
                        buf.appendLine(line)
                    }
                }
            },
            onDeviceResponse = { resp ->
                runtimeRef?.sendBytes(resp)
            }
        )
        runtimeRef = LiveTerminalRuntime(tabId = tabId, emulator = emulator)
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
        runtime.readerJob = scope.launch {
            val transport = runtime.transport ?: return@launch
            val inp = transport.inputStream
            val buf = ByteArray(8192)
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
            if (b == 255 && i + 2 < len) { // IAC
                val cmd = buf[i + 1].toInt() and 0xFF
                val opt = buf[i + 2].toInt() and 0xFF
                if (cmd == 253) { // DO -> WONT (except NAWS 31 -> WILL)
                    val replyCmd = if (opt == 31) 251 else 252
                    runCatching {
                        out.write(byteArrayOf(255.toByte(), replyCmd.toByte(), opt.toByte()))
                        out.flush()
                    }
                } else if (cmd == 251) { // WILL -> DONT (except ECHO 1 or SGA 3 -> DO)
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

    fun sendToTerminal(tabId: String, text: String, recordHistory: Boolean = false) {
        if (recordHistory) {
            val trimmed = text.trim()
            if (trimmed.isNotEmpty()) {
                _commandHistory.update { prev ->
                    (listOf(trimmed) + prev.filterNot { it == trimmed }).take(40)
                }
            }
        }
        scope.launch {
            runtimes[tabId]?.sendText(text)
        }
    }

    fun sendBytesToTerminal(tabId: String, bytes: ByteArray) {
        scope.launch {
            runtimes[tabId]?.sendBytes(bytes)
        }
    }

    fun broadcastToTerminals(tabIds: List<String>, text: String) {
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
            val host = runtime.resolvedConfig?.host ?: return
            updateTabStatus(tabId, SessionStatus.CONNECTING, null)
            scope.launch {
                connectHostIntoRuntime(tabId, runtime, host, fallbackThemeId)
            }
        }
    }

    fun closeTerminalTab(tabId: String) {
        val tab = _terminalTabs.value.firstOrNull { it.id == tabId }
        val runtime = runtimes.remove(tabId)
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
    }

    // --- SFTP Sessions & Transfers ---

    fun openSftpSession(host: HostEntity, defaultThemeId: String): String {
        val existing = _sftpTabs.value.firstOrNull { it.hostId == host.id }
        if (existing != null && sftpSessions[existing.id]?.isConnected() == true) {
            _activeSftpTabId.value = existing.id
            return existing.id
        }

        val tabId = "sftp_${UUID.randomUUID()}"
        val tab = SftpTabState(
            id = tabId,
            hostId = host.id,
            hostLabel = host.label.ifBlank { host.address },
            hostAddress = host.address,
            currentPath = "/",
            isLoading = true
        )
        _sftpTabs.update { it + tab }
        _activeSftpTabId.value = tabId

        scope.launch {
            try {
                val resolved = repository.resolveHostConfig(host, defaultThemeId)
                val (chain, primary) = SshConnectionEngine.openSshSessionChain(
                    config = resolved,
                    repository = repository,
                    fallbackThemeId = defaultThemeId,
                    onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) }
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
                val startDir = sftp.pwd()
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
        val newPath = if (tab.currentPath.endsWith("/")) {
            "${tab.currentPath}$folderName"
        } else {
            "${tab.currentPath}/$folderName"
        }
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
            runCatching { sftp.delete(item.fullPath, item.isDirectory) }
            navigateSftp(tabId, tab.currentPath)
        }
    }

    suspend fun sftpReadText(tabId: String, remotePath: String): Result<String> = withContext(Dispatchers.IO) {
        val sftp = sftpSessions[tabId] ?: return@withContext Result.failure(IllegalStateException("SFTP disconnected"))
        runCatching { sftp.readTextFile(remotePath) }
    }

    suspend fun sftpWriteText(tabId: String, remotePath: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        val sftp = sftpSessions[tabId] ?: return@withContext Result.failure(IllegalStateException("SFTP disconnected"))
        runCatching { sftp.writeTextFile(remotePath, content) }
    }

    fun enqueueSftpUpload(tabId: String, uri: android.net.Uri) {
        val tab = _sftpTabs.value.firstOrNull { it.id == tabId } ?: return
        val sftp = sftpSessions[tabId] ?: return
        val name = SftpClientSession.resolveDisplayName(appContext.contentResolver, uri) ?: "upload"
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

        scope.launch {
            try {
                sftp.uploadFromUri(
                    contentResolver = appContext.contentResolver,
                    sourceUri = uri,
                    remoteDir = tab.currentPath,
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
            }
        }
    }

    fun cancelTransfer(transferId: String) {
        _transfers.value.firstOrNull { it.id == transferId }?.cancelFlag?.set(true)
        updateTransfer(transferId) { it.copy(state = TransferState.CANCELLED) }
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
    }

    // --- Port Forwarding Tunnels ---

    fun toggleTunnel(rule: PortForwardEntity, defaultThemeId: String, onError: (String) -> Unit) {
        val existing = tunnelHandles[rule.id]
        if (existing != null) {
            tunnelHandles.remove(rule.id)
            _activeTunnels.update { it - rule.id }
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
                    onVerifyHostKey = { prompt -> verifyHostKeyInteractive(prompt) }
                )
                val handle = TunnelEngine.startTunnel(rule, chain, primary)
                tunnelHandles[rule.id] = handle
                _activeTunnels.update { it + (rule.id to true) }
            } catch (t: Throwable) {
                withContext(Dispatchers.Main) {
                    onError(SshConnectionEngine.formatConnectionError(t))
                }
            }
        }
    }

    private fun updateTransfer(id: String, transform: (SftpTransferItem) -> SftpTransferItem) {
        _transfers.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun updateTabStatus(tabId: String, status: SessionStatus, error: String?) {
        _terminalTabs.update { list ->
            list.map { if (it.id == tabId) it.copy(status = status, errorMessage = error) else it }
        }
    }
}
