package com.termiusx.ui.sftp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
    onBack: (() -> Unit)? = null,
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

    val sshHosts = remember(hosts) {
        hosts.filter { it.protocol == ConnectionProtocol.SSH.name || it.protocol == ConnectionProtocol.RESILIENT_SSH.name }
    }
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
    var showLayoutMenu by remember { mutableStateOf(false) }
    var createChooserSide by remember { mutableStateOf<FilePaneSide?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // ServerBox-style Single Sleek Top Session Bar:
        // [Back] [+] | (×) Altare CZ / ● Connected | [Transfers] [Layout/Link]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("btn_sftp_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            IconButton(
                onClick = { showHostPicker = true },
                modifier = Modifier.testTag("btn_new_sftp_tab")
            ) {
                Icon(
                    imageVector = Icons.Filled.AddCircle,
                    contentDescription = "New SFTP connection",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            VerticalDivider(
                modifier = Modifier
                    .height(22.dp)
                    .padding(horizontal = 2.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tabs.isEmpty()) {
                    Text(
                        text = "Dual-Pane Files",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                } else {
                    tabs.forEach { tab ->
                        val selected = tab.id == activeTab?.id
                        val statusColor = when {
                            tab.errorMessage != null -> MaterialTheme.colorScheme.error
                            tab.isLoading -> extras.statusConnecting
                            else -> extras.statusConnected
                        }
                        val statusLabel = when {
                            tab.errorMessage != null -> "Error"
                            tab.isLoading -> "Connecting…"
                            else -> "Connected"
                        }

                        Surface(
                            onClick = {
                                viewModel.sessionManager.selectSftpTab(tab.id)
                                activeSide = FilePaneSide.REMOTE
                            },
                            color = if (selected) MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(14.dp),
                            border = if (selected) BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 2.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                // 48dp accessible touch target wrapping a clean circular × badge
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.sessionManager.closeSftpTab(tab.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Close ${tab.hostLabel}",
                                            tint = MaterialTheme.colorScheme.background,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = tab.hostLabel,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(statusColor)
                                        )
                                        Text(
                                            text = statusLabel,
                                            color = statusColor,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            VerticalDivider(
                modifier = Modifier
                    .height(22.dp)
                    .padding(horizontal = 2.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            val inFlightCount = transfers.count { it.state == TransferState.IN_PROGRESS }
            if (transfers.isNotEmpty() || inFlightCount > 0) {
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
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { showLayoutMenu = true },
                    modifier = Modifier.testTag("btn_sftp_layout_mode")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = "Pane view & transfers",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                DropdownMenu(
                    expanded = showLayoutMenu,
                    onDismissRequest = { showLayoutMenu = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    CompactPaneView.entries.forEach { mode ->
                        val isCurrent = compactView == mode
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = when (mode) {
                                        CompactPaneView.SPLIT -> "Split Dual-Pane"
                                        CompactPaneView.LOCAL -> "Device Only"
                                        CompactPaneView.REMOTE -> "Remote Only"
                                    },
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                compactView = mode
                                when (mode) {
                                    CompactPaneView.LOCAL -> activeSide = FilePaneSide.LOCAL
                                    CompactPaneView.REMOTE -> activeSide = FilePaneSide.REMOTE
                                    CompactPaneView.SPLIT -> Unit
                                }
                                showLayoutMenu = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Transfer Queue (${transfers.size})") },
                        leadingIcon = { Icon(Icons.Filled.SwapVert, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            showLayoutMenu = false
                            showTransfersSheet = true
                        }
                    )
                }
            }
        }

        // Edge-to-Edge Dual-Pane Workspace + Floating Bottom Action Pill Dock
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isNarrow = maxWidth < 720.dp
            val useSplit = !isNarrow || compactView == CompactPaneView.SPLIT
            val compactPane = isNarrow && compactView == CompactPaneView.SPLIT

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compactPane) 0.dp else 8.dp, vertical = 2.dp)
            ) {
                if (useSplit) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(if (compactPane) 0.dp else 8.dp)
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
