package com.termiusx.ui.sftp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.terminal.TransferState
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.theme.TermiVaultThemeExtras
import kotlinx.coroutines.launch

@Composable
fun SftpScreen(
    viewModel: TermiVaultViewModel,
    onOpenTerminalWorkspace: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val extras = TermiVaultThemeExtras

    val tabs by viewModel.sessionManager.sftpTabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.sessionManager.activeSftpTabId.collectAsStateWithLifecycle()
    val transfers by viewModel.sessionManager.transfers.collectAsStateWithLifecycle()
    val localRefreshTick by viewModel.sessionManager.localRefreshTick.collectAsStateWithLifecycle()
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val sshHosts = remember(hosts) { hosts.filter { it.protocol == ConnectionProtocol.SSH.name } }
    val activeTab = remember(tabs, activeTabId) { tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull() }
    val localWorkspace = viewModel.sessionManager.localWorkspace

    var localDir by remember { mutableStateOf(localWorkspace.defaultRootDir()) }
    var localManualTick by remember { mutableIntStateOf(0) }

    var activeSide by remember { mutableStateOf(FilePaneSide.REMOTE) }
    var compactView by remember { mutableStateOf(CompactPaneView.SPLIT) }
    var activeLocalActions by remember { mutableStateOf<ActivePaneActions?>(null) }
    var activeRemoteActions by remember { mutableStateOf<ActivePaneActions?>(null) }

    var showHostPicker by remember { mutableStateOf(false) }
    var showTransfersSheet by remember { mutableStateOf(false) }
    var createChooserSide by remember { mutableStateOf<FilePaneSide?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Server Tabs + Transfers Mission Trigger
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { showHostPicker = true },
                modifier = Modifier.testTag("btn_new_sftp_tab")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "New SFTP connection",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab.id == activeTab?.id
                    Surface(
                        onClick = {
                            viewModel.sessionManager.selectSftpTab(tab.id)
                            activeSide = FilePaneSide.REMOTE
                        },
                        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = CircleShape,
                        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            tab.errorMessage != null -> MaterialTheme.colorScheme.error
                                            tab.isLoading -> extras.statusConnecting
                                            else -> extras.statusSftp
                                        }
                                    )
                            )
                            Text(
                                text = tab.hostLabel,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { viewModel.sessionManager.closeSftpTab(tab.id) }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close SFTP tab",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            val inFlightCount = transfers.count { it.state == TransferState.IN_PROGRESS }
            IconButton(
                onClick = { showTransfersSheet = true },
                modifier = Modifier.testTag("btn_sftp_transfers")
            ) {
                BadgedBox(
                    badge = {
                        if (inFlightCount > 0) {
                            Badge(
                                containerColor = extras.statusSftp,
                                contentColor = MaterialTheme.colorScheme.surface
                            ) {
                                Text("$inFlightCount", fontSize = 10.sp)
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.SwapVert,
                        contentDescription = "SFTP Transfers",
                        tint = if (transfers.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Responsive Dual-Pane Workspace + Shared Floating Bottom Toolbar
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isNarrow = maxWidth < 720.dp
            val useSplit = !isNarrow || compactView == CompactPaneView.SPLIT
            val compactPane = isNarrow && compactView == CompactPaneView.SPLIT

            Column(modifier = Modifier.fillMaxSize()) {
                if (isNarrow) {
                    // Compact Pane Switcher (Remote | Local | Split)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactPaneView.entries.forEach { mode ->
                            val selected = compactView == mode
                            Surface(
                                onClick = {
                                    compactView = mode
                                    when (mode) {
                                        CompactPaneView.LOCAL -> activeSide = FilePaneSide.LOCAL
                                        CompactPaneView.REMOTE -> activeSide = FilePaneSide.REMOTE
                                        CompactPaneView.SPLIT -> Unit
                                    }
                                },
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                shape = CircleShape,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = if (compactPane) 6.dp else 10.dp, vertical = 4.dp)
                ) {
                    if (useSplit) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(if (compactPane) 6.dp else 10.dp)
                        ) {
                            LocalFilePane(
                                workspace = localWorkspace,
                                currentDir = localDir,
                                onDirChange = { localDir = it },
                                refreshSignal = localRefreshTick + localManualTick,
                                foldersFirst = prefs.sftpShowFoldersFirst,
                                onToggleFoldersFirst = { viewModel.setSftpShowFoldersFirst(it) },
                                hasActiveRemoteTarget = activeTab != null && activeTab.errorMessage == null && !activeTab.isLoading,
                                onUploadFilesToRemote = { files ->
                                    activeTab?.let { tab ->
                                        viewModel.sessionManager.enqueueSftpUploadFromLocalFiles(tab.id, files)
                                        viewModel.postMessage("Queued ${files.size} item(s) to upload to ${tab.hostLabel}")
                                    }
                                },
                                onPostMessage = { viewModel.postMessage(it) },
                                isActive = activeSide == FilePaneSide.LOCAL,
                                onActivate = { activeSide = FilePaneSide.LOCAL },
                                compact = compactPane,
                                onBindActions = { activeLocalActions = it },
                                onRequestCreateSheet = { createChooserSide = FilePaneSide.LOCAL },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )

                            RemoteSftpPane(
                                viewModel = viewModel,
                                activeTab = activeTab,
                                allTabs = tabs,
                                sshHosts = sshHosts,
                                localTargetDir = localDir,
                                foldersFirst = prefs.sftpShowFoldersFirst,
                                onToggleFoldersFirst = { viewModel.setSftpShowFoldersFirst(it) },
                                isActive = activeSide == FilePaneSide.REMOTE,
                                onActivate = { activeSide = FilePaneSide.REMOTE },
                                compact = compactPane,
                                onOpenHostPicker = { showHostPicker = true },
                                onOpenTransfers = { showTransfersSheet = true },
                                onOpenTerminalWorkspace = onOpenTerminalWorkspace,
                                onBindActions = { activeRemoteActions = it },
                                onRequestCreateSheet = { createChooserSide = FilePaneSide.REMOTE },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    } else if (compactView == CompactPaneView.LOCAL) {
                        LocalFilePane(
                            workspace = localWorkspace,
                            currentDir = localDir,
                            onDirChange = { localDir = it },
                            refreshSignal = localRefreshTick + localManualTick,
                            foldersFirst = prefs.sftpShowFoldersFirst,
                            onToggleFoldersFirst = { viewModel.setSftpShowFoldersFirst(it) },
                            hasActiveRemoteTarget = activeTab != null && activeTab.errorMessage == null && !activeTab.isLoading,
                            onUploadFilesToRemote = { files ->
                                activeTab?.let { tab ->
                                    viewModel.sessionManager.enqueueSftpUploadFromLocalFiles(tab.id, files)
                                    viewModel.postMessage("Queued ${files.size} item(s) to upload to ${tab.hostLabel}")
                                }
                            },
                            onPostMessage = { viewModel.postMessage(it) },
                            isActive = true,
                            onActivate = { activeSide = FilePaneSide.LOCAL },
                            compact = false,
                            onBindActions = { activeLocalActions = it },
                            onRequestCreateSheet = { createChooserSide = FilePaneSide.LOCAL },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        RemoteSftpPane(
                            viewModel = viewModel,
                            activeTab = activeTab,
                            allTabs = tabs,
                            sshHosts = sshHosts,
                            localTargetDir = localDir,
                            foldersFirst = prefs.sftpShowFoldersFirst,
                            onToggleFoldersFirst = { viewModel.setSftpShowFoldersFirst(it) },
                            isActive = true,
                            onActivate = { activeSide = FilePaneSide.REMOTE },
                            compact = false,
                            onOpenHostPicker = { showHostPicker = true },
                            onOpenTransfers = { showTransfersSheet = true },
                            onOpenTerminalWorkspace = onOpenTerminalWorkspace,
                            onBindActions = { activeRemoteActions = it },
                            onRequestCreateSheet = { createChooserSide = FilePaneSide.REMOTE },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            val effectiveActions = when (activeSide) {
                FilePaneSide.LOCAL -> activeLocalActions
                FilePaneSide.REMOTE -> if (activeTab != null) activeRemoteActions else null
            }
            val canCrossPane = activeTab != null && activeTab.errorMessage == null && !activeTab.isLoading

            SharedSftpBottomToolbar(
                activeSide = activeSide,
                actions = effectiveActions,
                canTransferCrossPane = canCrossPane,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showHostPicker) {
        SftpHostPickerDialog(
            sshHosts = sshHosts,
            onSelectHost = {
                viewModel.openSftpForHost(it)
                activeSide = FilePaneSide.REMOTE
            },
            onDismiss = { showHostPicker = false }
        )
    }

    if (showTransfersSheet) {
        SftpTransfersSheet(
            transfers = transfers,
            onDismiss = { showTransfersSheet = false },
            onCancelTransfer = { viewModel.sessionManager.cancelTransfer(it) },
            onRetryTransfer = { viewModel.sessionManager.retryTransfer(it) },
            onClearCompleted = { viewModel.sessionManager.clearCompletedTransfers() },
            onOpenLocalFolder = { folder ->
                if (localWorkspace.isWithinAllowedRoots(folder) && folder.isDirectory) {
                    localDir = folder
                    activeSide = FilePaneSide.LOCAL
                    compactView = CompactPaneView.LOCAL
                }
            },
            onPostMessage = { viewModel.postMessage(it) }
        )
    }

    createChooserSide?.let { side ->
        val paneLabel = if (side == FilePaneSide.LOCAL) "Device" else (activeTab?.hostLabel ?: "Remote")
        SftpCreateChooserDialog(
            paneLabel = paneLabel,
            onCreateFolder = { folderName ->
                if (side == FilePaneSide.LOCAL) {
                    scope.launch {
                        runCatching { localWorkspace.createDirectory(localDir, folderName) }
                            .onSuccess { localManualTick++ }
                            .onFailure { viewModel.postMessage("Create folder failed: ${it.message}") }
                    }
                } else {
                    activeTab?.let { viewModel.sessionManager.sftpMkdir(it.id, folderName) }
                }
            },
            onCreateFile = { fileName ->
                if (side == FilePaneSide.LOCAL) {
                    scope.launch {
                        runCatching { localWorkspace.createEmptyFile(localDir, fileName) }
                            .onSuccess { localManualTick++ }
                            .onFailure { viewModel.postMessage("Create file failed: ${it.message}") }
                    }
                } else {
                    activeTab?.let { viewModel.sessionManager.sftpCreateFile(it.id, fileName) }
                }
            },
            onDismiss = { createChooserSide = null }
        )
    }
}
