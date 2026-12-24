package com.termiusx.terminal

import android.content.Context
import android.net.Uri
import com.jcraft.jsch.ChannelSftp
import com.termiusx.data.local.HostEntity
import com.termiusx.data.repository.VaultRepository
import com.termiusx.ssh.HostKeyVerificationPrompt
import com.termiusx.ssh.KeyboardInteractivePrompt
import com.termiusx.ssh.LocalWorkspaceManager
import com.termiusx.ssh.SftpArchiveHelper
import com.termiusx.ssh.SftpClientSession
import com.termiusx.ssh.SftpFileItem
import com.termiusx.ssh.SshConnectionEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

internal class SftpSessionDelegate(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val repository: VaultRepository,
    val localWorkspace: LocalWorkspaceManager,
    private val defaultThemeIdProvider: () -> String,
    private val compressionProvider: () -> Boolean,
    private val keepAliveIntervalProvider: () -> Int,
    private val keepAliveMaxCountProvider: () -> Int,
    private val onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
    private val onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>?,
    private val onStateChanged: () -> Unit
) {
    private val _sftpTabs = MutableStateFlow<List<SftpTabState>>(emptyList())
    val sftpTabs: StateFlow<List<SftpTabState>> = _sftpTabs.asStateFlow()

    private val _activeSftpTabId = MutableStateFlow<String?>(null)
    val activeSftpTabId: StateFlow<String?> = _activeSftpTabId.asStateFlow()

    private val _transfers = MutableStateFlow<List<SftpTransferItem>>(emptyList())
    val transfers: StateFlow<List<SftpTransferItem>> = _transfers.asStateFlow()

    private val _localRefreshTick = MutableStateFlow(0)
    val localRefreshTick: StateFlow<Int> = _localRefreshTick.asStateFlow()

    private val sftpSessions = ConcurrentHashMap<String, SftpClientSession>()
    private val sftpHosts = ConcurrentHashMap<String, HostEntity>()
    private val sftpSudoPasswords = ConcurrentHashMap<String, String>()
    private val sftpConnectJobs = ConcurrentHashMap<String, Job>()
    private val transferSpeedSamples = ConcurrentHashMap<String, Pair<Long, Long>>()

    fun activeTabCount(): Int = _sftpTabs.value.size

    fun activeTransferCount(): Int = _transfers.value.count { it.state == TransferState.IN_PROGRESS }

    fun selectSftpTab(tabId: String) {
        if (sftpSessions.containsKey(tabId) || _sftpTabs.value.any { it.id == tabId }) {
            _activeSftpTabId.value = tabId
        }
    }

    // --- SFTP Sessions & Transfers ---

    fun openSftpSession(
        host: HostEntity,
        defaultThemeId: String,
        initialPath: String? = null,
        pendingUploadUri: android.net.Uri? = null
    ): String {
        val existing = _sftpTabs.value.firstOrNull { it.hostId == host.id }
        if (existing != null && sftpSessions[existing.id]?.isConnected() == true) {
            _activeSftpTabId.value = existing.id
            if (!initialPath.isNullOrBlank()) {
                navigateSftp(existing.id, initialPath)
            }
            if (pendingUploadUri != null) {
                enqueueSftpUpload(existing.id, pendingUploadUri)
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
        onStateChanged()

        sftpConnectJobs.remove(tabId)?.cancel()
        sftpConnectJobs[tabId] = scope.launch {
            try {
                val resolved = repository.resolveHostConfig(host, defaultThemeId)
                val (chain, primary) = SshConnectionEngine.openSshSessionChain(
                    config = resolved,
                    repository = repository,
                    fallbackThemeId = defaultThemeId,
                    defaultCompression = compressionProvider(),
                    defaultKeepAliveIntervalSec = keepAliveIntervalProvider(),
                    defaultKeepAliveMaxCount = keepAliveMaxCountProvider(),
                    onVerifyHostKey = { prompt -> onVerifyHostKey(prompt) },
                    onKeyboardInteractive = { prompt -> onKeyboardInteractive(prompt) }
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
                if (pendingUploadUri != null) {
                    enqueueSftpUpload(tabId, pendingUploadUri)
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
        onStateChanged()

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
                onStateChanged()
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
            onStateChanged()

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
                    onStateChanged()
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
            onStateChanged()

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
                    onStateChanged()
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
        onStateChanged()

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
                onStateChanged()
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
        onStateChanged()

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
                onStateChanged()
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
        onStateChanged()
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
        onStateChanged()
    }

    fun drainAllSessions(): List<SftpClientSession> {
        val sftpIds = _sftpTabs.value.map { it.id }
        val sftpsToClose = sftpIds.mapNotNull { id ->
            sftpConnectJobs.remove(id)?.cancel()
            sftpSessions.remove(id)
        }
        sftpIds.forEach { sftpHosts.remove(it) }
        _sftpTabs.value = emptyList()
        _activeSftpTabId.value = null
        sftpSudoPasswords.clear()
        transferSpeedSamples.clear()
        _transfers.value.forEach { it.cancelFlag.set(true) }
        return sftpsToClose
    }

    private fun updateTransfer(id: String, transform: (SftpTransferItem) -> SftpTransferItem) {
        _transfers.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }
}
