package com.termiusx.ui.sftp

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.termiusx.data.local.HostEntity
import com.termiusx.ssh.SftpArchiveHelper
import com.termiusx.ssh.SftpFileItem
import com.termiusx.ssh.SftpSortMode
import com.termiusx.terminal.SftpTabState
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.ConfirmDestructiveDialog
import com.termiusx.ui.components.EmptyOrFilteredState
import com.termiusx.ui.components.expressiveGroupShape
import com.termiusx.ui.components.formatByteCount
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RemoteSftpPane(
    viewModel: TermiVaultViewModel,
    activeTab: SftpTabState?,
    allTabs: List<SftpTabState>,
    sshHosts: List<HostEntity>,
    localTargetDir: File,
    foldersFirst: Boolean,
    onToggleFoldersFirst: (Boolean) -> Unit,
    isActive: Boolean,
    onActivate: () -> Unit,
    compact: Boolean,
    onOpenHostPicker: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenTerminalWorkspace: () -> Unit,
    onBindActions: (ActivePaneActions) -> Unit,
    onRequestCreateSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val extras = TermiVaultThemeExtras

    var showSearch by remember(activeTab?.id) { mutableStateOf(false) }
    var searchQuery by remember(activeTab?.id) { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(SftpSortMode.NAME) }
    var sortAscending by remember { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }

    var selectionMode by remember(activeTab?.id) { mutableStateOf(false) }
    var selectedPaths by remember(activeTab?.id) { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var chmodTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var propertiesTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var copyToTabTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var decompressTarget by remember { mutableStateOf<Pair<SftpFileItem, String>?>(null) }
    var decompressOutputDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showManualSudoDialog by remember { mutableStateOf(false) }
    var editFileTarget by remember { mutableStateOf<Pair<SftpFileItem, String>?>(null) }

    val visibleFiles = remember(activeTab?.files, activeTab?.showHidden, searchQuery, sortMode, sortAscending, foldersFirst) {
        if (activeTab == null) emptyList()
        else sortRemoteFiles(activeTab.files, activeTab.showHidden, searchQuery, sortMode, sortAscending, foldersFirst)
    }

    val actions = remember(activeTab, selectedPaths, selectionMode, visibleFiles, localTargetDir) {
        if (activeTab == null) null
        else object : ActivePaneActions {
            override val selectedCount: Int get() = selectedPaths.size
            override val selectionMode: Boolean get() = selectionMode
            override fun onGoHome() = viewModel.sessionManager.sftpGoHome(activeTab.id)
            override fun onNavigateUp() {
                if (activeTab.currentPath != "/") {
                    val parent = activeTab.currentPath.trimEnd('/').substringBeforeLast('/', "").ifEmpty { "/" }
                    viewModel.sessionManager.navigateSftp(activeTab.id, parent)
                }
            }
            override fun onToggleSelectionMode() {
                selectionMode = !selectionMode
                if (!selectionMode) selectedPaths = emptySet()
            }
            override fun onSelectAll() {
                selectionMode = true
                selectedPaths = visibleFiles.map { it.fullPath }.toSet()
            }
            override fun onClearSelection() {
                selectionMode = false
                selectedPaths = emptySet()
            }
            override fun onTransferSelected() {
                val items = activeTab.files.filter { it.fullPath in selectedPaths }
                if (items.isNotEmpty()) {
                    viewModel.sessionManager.enqueueSftpDownloadToLocalDir(activeTab.id, items, localTargetDir)
                    viewModel.postMessage("Queued ${items.size} item(s) for download to Local pane")
                    selectionMode = false
                    selectedPaths = emptySet()
                }
            }
            override fun onCreate() = onRequestCreateSheet()
            override fun onDeleteSelected() {
                if (selectedPaths.isNotEmpty()) confirmBatchDelete = true
            }
            override fun onRefresh() = viewModel.sessionManager.navigateSftp(activeTab.id, activeTab.currentPath, recordBackStack = false)
        }
    }

    LaunchedEffect(actions, isActive) {
        if (isActive && actions != null) onBindActions(actions)
    }

    val borderColor = if (isActive) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        shape = if (compact) RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp) else RoundedCornerShape(22.dp),
        border = BorderStroke(if (isActive) 1.3.dp else 0.6.dp, borderColor),
        modifier = modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val ev = awaitPointerEvent()
                    if (ev.changes.any { it.pressed }) onActivate()
                }
            }
        }
    ) {
        if (activeTab == null) {
            RemoteHostSelectorGrid(
                sshHosts = sshHosts,
                onSelectHost = { viewModel.openSftpForHost(it) },
                onAddHostHint = onOpenHostPicker
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Pane Header (ServerBox minimal header in split mode: Cloud + Host Label + Overflow)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (compact) 10.dp else 12.dp, end = if (compact) 2.dp else 8.dp, top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Cloud,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(if (compact) 19.dp else 20.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = activeTab.hostLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (!compact) {
                        if (activeTab.canUseSudo) {
                            IconButton(onClick = {
                                if (activeTab.sudoEnabled) viewModel.sessionManager.disableSftpSudo(activeTab.id)
                                else viewModel.sessionManager.requestSftpSudoPrompt(activeTab.id)
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = if (activeTab.sudoEnabled) "Disable sudo mode" else "Enable sudo mode",
                                    tint = if (activeTab.sudoEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        IconButton(onClick = { viewModel.sessionManager.toggleSftpHidden(activeTab.id) }) {
                            Icon(
                                imageVector = if (activeTab.showHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (activeTab.showHidden) "Hide dotfiles" else "Show dotfiles",
                                tint = if (activeTab.showHidden) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        }) {
                            Icon(
                                imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = "Filter remote files",
                                tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = if (compact) Icons.Filled.MoreVert else Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "Remote options & sort",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(if (compact) 20.dp else 18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            if (compact) {
                                if (activeTab.canUseSudo) {
                                    DropdownMenuItem(
                                        text = { Text(if (activeTab.sudoEnabled) "Disable Sudo Mode" else "Enable Sudo Mode") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.Security,
                                                contentDescription = null,
                                                tint = if (activeTab.sudoEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            if (activeTab.sudoEnabled) viewModel.sessionManager.disableSftpSudo(activeTab.id)
                                            else viewModel.sessionManager.requestSftpSudoPrompt(activeTab.id)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (activeTab.showHidden) "Hide dotfiles" else "Show dotfiles") },
                                    leadingIcon = {
                                        Icon(
                                            if (activeTab.showHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        viewModel.sessionManager.toggleSftpHidden(activeTab.id)
                                        showSortMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (showSearch) "Hide filter bar" else "Search / Filter") },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    onClick = {
                                        showSearch = !showSearch
                                        if (!showSearch) searchQuery = ""
                                        showSortMenu = false
                                    }
                                )
                                HorizontalDivider()
                            }
                            SftpSortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text("Sort by ${mode.label}") },
                                    trailingIcon = if (sortMode == mode) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                    onClick = {
                                        if (sortMode == mode) sortAscending = !sortAscending
                                        else sortMode = mode
                                        showSortMenu = false
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(if (sortAscending) "Order: Ascending" else "Order: Descending") },
                                leadingIcon = {
                                    Icon(
                                        if (sortAscending) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    sortAscending = !sortAscending
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Show folders first") },
                                trailingIcon = { Checkbox(checked = foldersFirst, onCheckedChange = null) },
                                onClick = {
                                    onToggleFoldersFirst(!foldersFirst)
                                    showSortMenu = false
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Open SSH Terminal") },
                                leadingIcon = { Icon(Icons.Filled.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = {
                                    showSortMenu = false
                                    val host = sshHosts.firstOrNull { it.id == activeTab.hostId }
                                    if (host != null) {
                                        viewModel.connectHost(host)
                                        onOpenTerminalWorkspace()
                                    }
                                }
                            )
                        }
                    }
                }

                // Editable Path Bar with Back Stack + History
                val breadcrumbs = remember(activeTab.currentPath) { buildPosixBreadcrumbs(activeTab.currentPath) }
                EditablePathBar(
                    currentPath = activeTab.currentPath,
                    breadcrumbs = breadcrumbs,
                    pathHistory = activeTab.pathHistory,
                    sudoActive = activeTab.sudoEnabled,
                    onNavigateBack = { viewModel.sessionManager.sftpGoBack(activeTab.id) },
                    onNavigatePath = { viewModel.sessionManager.navigateSftp(activeTab.id, it) },
                    compact = compact
                )

                if (showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filter ${activeTab.currentPath}…") },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                when {
                    activeTab.isLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = extras.statusSftp)
                                Text(
                                    text = "Loading ${activeTab.currentPath}…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    activeTab.errorMessage != null -> {
                        EmptyOrFilteredState(
                            icon = Icons.Filled.Warning,
                            title = "SFTP Error",
                            subtitle = activeTab.errorMessage,
                            actionLabel = "Retry",
                            onAction = { viewModel.sessionManager.reconnectSftpTab(activeTab.id, viewModel.preferences.value.defaultThemeId) },
                            modifier = Modifier.padding(bottom = 72.dp)
                        )
                    }
                    visibleFiles.isEmpty() && activeTab.currentPath == "/" -> {
                        EmptyOrFilteredState(
                            icon = if (searchQuery.isNotBlank()) Icons.Filled.SearchOff else Icons.Filled.FolderOpen,
                            title = if (searchQuery.isNotBlank()) "No Matching Files" else "Empty Folder",
                            subtitle = when {
                                searchQuery.isNotBlank() -> "No files match '$searchQuery'."
                                !activeTab.showHidden && activeTab.files.isNotEmpty() -> "Hidden dotfiles exist here. Tap the eye icon to show them."
                                else -> "No files in ${activeTab.currentPath}."
                            },
                            actionLabel = if (searchQuery.isNotBlank()) "Clear Filter" else "Create",
                            onAction = {
                                if (searchQuery.isNotBlank()) searchQuery = ""
                                else onRequestCreateSheet()
                            },
                            modifier = Modifier.padding(bottom = 72.dp)
                        )
                    }
                    else -> {
                        val canGoParent = activeTab.currentPath != "/"
                        LazyColumn(
                            contentPadding = if (compact) {
                                PaddingValues(top = 2.dp, bottom = 92.dp)
                            } else {
                                PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 92.dp)
                            },
                            verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 3.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (canGoParent) {
                                item(key = "__remote_parent_up__") {
                                    if (compact) {
                                        Column {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .combinedClickable(
                                                        onClick = {
                                                            onActivate()
                                                            val parent = activeTab.currentPath.trimEnd('/').substringBeforeLast('/', "").ifEmpty { "/" }
                                                            viewModel.sessionManager.navigateSftp(activeTab.id, parent)
                                                        }
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                    contentDescription = "Parent remote folder",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "..",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f))
                                        }
                                    } else {
                                        Surface(
                                            onClick = {
                                                onActivate()
                                                val parent = activeTab.currentPath.trimEnd('/').substringBeforeLast('/', "").ifEmpty { "/" }
                                                viewModel.sessionManager.navigateSftp(activeTab.id, parent)
                                            },
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                    contentDescription = "Parent remote folder",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "..",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            itemsIndexed(visibleFiles, key = { _, it -> it.fullPath }) { idx, item ->
                                val isChecked = item.fullPath in selectedPaths
                                RemoteFileRow(
                                    item = item,
                                    index = idx,
                                    count = visibleFiles.size,
                                    compact = compact,
                                    selectionMode = selectionMode,
                                    isSelected = isChecked,
                                    canCopyToOtherTab = !item.isDirectory && allTabs.size > 1,
                                    onTap = {
                                        onActivate()
                                        if (selectionMode) {
                                            selectedPaths = if (isChecked) selectedPaths - item.fullPath else selectedPaths + item.fullPath
                                        } else if (item.isDirectory) {
                                            viewModel.sessionManager.navigateSftp(activeTab.id, item.fullPath)
                                        } else {
                                            scope.launch {
                                                viewModel.sessionManager.sftpReadText(activeTab.id, item.fullPath)
                                                    .onSuccess { text -> editFileTarget = item to text }
                                                    .onFailure { err -> viewModel.postMessage(err.message ?: "Preview failed") }
                                            }
                                        }
                                    },
                                    onDownloadToLocal = {
                                        viewModel.sessionManager.enqueueSftpDownloadToLocalDir(activeTab.id, listOf(item), localTargetDir)
                                        viewModel.postMessage("Downloading ${item.name} to Device pane…")
                                    },
                                    onEditText = {
                                        scope.launch {
                                            viewModel.sessionManager.sftpReadText(activeTab.id, item.fullPath)
                                                .onSuccess { text -> editFileTarget = item to text }
                                                .onFailure { err -> viewModel.postMessage(err.message ?: "Open failed") }
                                        }
                                    },
                                    onDecompress = {
                                        val cmd = SftpArchiveHelper.getDecompressCommand(item.fullPath)
                                        if (cmd != null) decompressTarget = item to cmd
                                    },
                                    onDuplicate = {
                                        viewModel.sessionManager.sftpDuplicate(activeTab.id, item)
                                    },
                                    onShare = {
                                        scope.launch {
                                            viewModel.postMessage("Preparing ${item.name} to share…")
                                            viewModel.sessionManager.downloadRemoteFileToShareCache(activeTab.id, item)
                                                .onSuccess { file ->
                                                    val uri = FileProvider.getUriForFile(
                                                        context,
                                                        "${context.packageName}.fileprovider",
                                                        file
                                                    )
                                                    val share = Intent(Intent.ACTION_SEND).apply {
                                                        type = "*/*"
                                                        putExtra(Intent.EXTRA_STREAM, uri)
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(Intent.createChooser(share, "Share ${item.name}"))
                                                }
                                                .onFailure { err -> viewModel.postMessage("Share failed: ${err.message}") }
                                        }
                                    },
                                    onCopyToOtherTab = { copyToTabTarget = item },
                                    onProperties = { propertiesTarget = item },
                                    onCopyPath = {
                                        clipboard.setText(AnnotatedString(item.fullPath))
                                        viewModel.postMessage("Path copied: ${item.fullPath}")
                                    },
                                    onChmod = { chmodTarget = item },
                                    onRename = { renameTarget = item },
                                    onDelete = { deleteTarget = item }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (activeTab?.needsSudoPassword == true || showManualSudoDialog) {
        if (activeTab != null) {
            SftpSudoPasswordDialog(
                hostLabel = activeTab.hostLabel,
                onConfirm = { pwd -> viewModel.sessionManager.enableSftpSudo(activeTab.id, pwd) },
                onDismiss = {
                    showManualSudoDialog = false
                    viewModel.sessionManager.dismissSftpSudoPrompt(activeTab.id)
                }
            )
        }
    }

    renameTarget?.let { target ->
        var newName by remember(target.fullPath) { mutableStateOf(target.name) }
        val trimmed = newName.trim()
        val invalid = trimmed.contains('/') || trimmed == "." || trimmed == ".."
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Rename Remote Item") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New Name") },
                    isError = invalid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        activeTab?.let { viewModel.sessionManager.sftpRename(it.id, target, trimmed) }
                        renameTarget = null
                    },
                    enabled = trimmed.isNotEmpty() && !invalid && trimmed != target.name
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    chmodTarget?.let { target ->
        SftpChmodDialog(
            target = target,
            onApply = { octal, recursive ->
                activeTab?.let { viewModel.sessionManager.sftpChmod(it.id, target, octal, recursive) }
                chmodTarget = null
            },
            onDismiss = { chmodTarget = null }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDestructiveDialog(
            title = if (target.isDirectory) "Delete Remote Folder?" else "Delete Remote File?",
            message = "Permanently remove \"${target.name}\" from ${activeTab?.hostLabel ?: "remote host"}?",
            confirmLabel = "Delete",
            onConfirm = {
                activeTab?.let { viewModel.sessionManager.sftpDelete(it.id, target) }
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (confirmBatchDelete && activeTab != null) {
        val toDelete = activeTab.files.filter { it.fullPath in selectedPaths }
        ConfirmDestructiveDialog(
            title = "Delete ${toDelete.size} Items?",
            message = "Permanently remove ${toDelete.size} selected items from ${activeTab.hostLabel}?",
            confirmLabel = "Delete All",
            onConfirm = {
                viewModel.sessionManager.sftpBatchDelete(activeTab.id, toDelete)
                selectionMode = false
                selectedPaths = emptySet()
            },
            onDismiss = { confirmBatchDelete = false }
        )
    }

    decompressTarget?.let { (item, cmd) ->
        SftpDecompressConfirmDialog(
            fileName = item.name,
            command = cmd,
            onConfirm = {
                val tabId = activeTab?.id ?: return@SftpDecompressConfirmDialog
                scope.launch {
                    viewModel.postMessage("Extracting ${item.name}…")
                    viewModel.sessionManager.sftpDecompress(tabId, item)
                        .onSuccess { out ->
                            viewModel.postMessage("Extracted ${item.name}")
                            decompressOutputDialog = item.name to out
                        }
                        .onFailure { err ->
                            decompressOutputDialog = "${item.name} (Failed)" to (err.message ?: "Extraction error")
                        }
                }
            },
            onDismiss = { decompressTarget = null }
        )
    }

    decompressOutputDialog?.let { (title, output) ->
        AlertDialog(
            onDismissRequest = { decompressOutputDialog = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Extract Result: $title") },
            text = {
                Text(
                    text = output.take(4000),
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall
                )
            },
            confirmButton = {
                TextButton(onClick = { decompressOutputDialog = null }) { Text("Close") }
            }
        )
    }

    propertiesTarget?.let { item ->
        SftpPropertiesDialog(item = item, onDismiss = { propertiesTarget = null })
    }

    copyToTabTarget?.let { item ->
        val otherTabs = allTabs.filter { it.id != activeTab?.id }
        AlertDialog(
            onDismissRequest = { copyToTabTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Copy to Another Host") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Stream \"${item.name}\" directly to another open host:", style = MaterialTheme.typography.bodySmall)
                    otherTabs.forEach { dst ->
                        Card(
                            onClick = {
                                activeTab?.let { src ->
                                    viewModel.sessionManager.copySftpFileBetweenTabs(src.id, item, dst.id)
                                    onOpenTransfers()
                                }
                                copyToTabTarget = null
                            },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(dst.hostLabel, style = MaterialTheme.typography.titleSmall)
                                Text(dst.currentPath, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { copyToTabTarget = null }) { Text("Cancel") } }
        )
    }

    editFileTarget?.let { (item, initialContent) ->
        SftpTextEditorDialog(
            title = item.name,
            subtitle = item.fullPath,
            initialContent = initialContent,
            onSave = { updated ->
                val tabId = activeTab?.id ?: return@SftpTextEditorDialog
                scope.launch {
                    viewModel.sessionManager.sftpWriteText(tabId, item.fullPath, updated)
                        .onSuccess {
                            viewModel.postMessage("Saved ${item.name}")
                            viewModel.sessionManager.navigateSftp(tabId, activeTab.currentPath, recordBackStack = false)
                        }
                        .onFailure { viewModel.postMessage("Save failed: ${it.message}") }
                    editFileTarget = null
                }
            },
            onDismiss = { editFileTarget = null }
        )
    }
}

@Composable
private fun RemoteHostSelectorGrid(
    sshHosts: List<HostEntity>,
    onSelectHost: (HostEntity) -> Unit,
    onAddHostHint: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    if (sshHosts.isEmpty()) {
        EmptyOrFilteredState(
            icon = Icons.Filled.FolderOpen,
            title = "No SSH Hosts Yet",
            subtitle = "Save an SSH host in the Hosts tab first to browse remote files and transfer between Local & Remote panes.",
            actionLabel = "Open Host Picker",
            onAction = onAddHostHint,
            modifier = Modifier.padding(bottom = 72.dp)
        )
        return
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Dns, contentDescription = null, tint = extras.statusSftp)
            Text(
                text = "Select Remote Server",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(sshHosts, key = { it.id }) { host ->
                Card(
                    onClick = { onSelectHost(host) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Dns,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = host.label.ifBlank { host.address },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${host.username.ifBlank { "root" }}@${host.address}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RemoteFileRow(
    item: SftpFileItem,
    index: Int,
    count: Int,
    compact: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    canCopyToOtherTab: Boolean,
    onTap: () -> Unit,
    onDownloadToLocal: () -> Unit,
    onEditText: () -> Unit,
    onDecompress: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onCopyToOtherTab: () -> Unit,
    onProperties: () -> Unit,
    onCopyPath: () -> Unit,
    onChmod: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val (fileIcon, fileTint) = rememberVisualFileIcon(item.name, item.isDirectory, item.isSymlink)
    val canExtract = !item.isDirectory && SftpArchiveHelper.canDecompress(item.name)

    val displayName = if (item.isSymlink && !item.symlinkTarget.isNullOrBlank()) {
        "${item.name} -> ${item.symlinkTarget}"
    } else {
        item.name
    }

    val compactMeta = buildString {
        if (item.modifiedEpochSec > 0L) {
            append(formatShortTimestamp(item.modifiedEpochSec * 1000L))
        }
        if (!item.isDirectory) {
            if (isNotEmpty()) append("  ")
            append(formatByteCount(item.sizeBytes))
        } else if (isEmpty()) {
            append("Folder")
        }
    }

    val fullMeta = buildString {
        append(item.permissionsString)
        append(" • ")
        append(if (item.isDirectory) "Folder" else formatByteCount(item.sizeBytes))
        if (item.modifiedEpochSec > 0L) {
            append(" • ")
            append(formatShortTimestamp(item.modifiedEpochSec * 1000L))
        }
    }

    val contextMenu: @Composable () -> Unit = {
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            if (!item.isDirectory) {
                DropdownMenuItem(
                    text = { Text("Preview / Edit Text") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { menuExpanded = false; onEditText() }
                )
            }
            DropdownMenuItem(
                text = { Text("Download to Device") },
                leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                onClick = { menuExpanded = false; onDownloadToLocal() }
            )
            if (canExtract) {
                DropdownMenuItem(
                    text = { Text("Extract Archive") },
                    leadingIcon = { Icon(Icons.Filled.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                    onClick = { menuExpanded = false; onDecompress() }
                )
            }
            if (!item.isDirectory) {
                DropdownMenuItem(
                    text = { Text("Share File") },
                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                    onClick = { menuExpanded = false; onShare() }
                )
            }
            DropdownMenuItem(
                text = { Text("Duplicate") },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                onClick = { menuExpanded = false; onDuplicate() }
            )
            if (canCopyToOtherTab) {
                DropdownMenuItem(
                    text = { Text("Copy to Another Host") },
                    leadingIcon = { Icon(Icons.Filled.DriveFileMove, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { menuExpanded = false; onCopyToOtherTab() }
                )
            }
            DropdownMenuItem(
                text = { Text("Properties") },
                leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                onClick = { menuExpanded = false; onProperties() }
            )
            DropdownMenuItem(
                text = { Text("Copy Full Path") },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                onClick = { menuExpanded = false; onCopyPath() }
            )
            DropdownMenuItem(
                text = { Text("Permissions (chmod)") },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                onClick = { menuExpanded = false; onChmod() }
            )
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null) },
                onClick = { menuExpanded = false; onRename() }
            )
            DropdownMenuItem(
                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { menuExpanded = false; onDelete() }
            )
        }
    }

    if (compact) {
        // ServerBox-style flat hairline-divided row with 2-line wrapping title & long-press menu
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                            else MaterialTheme.colorScheme.background
                        )
                        .combinedClickable(
                            onClick = onTap,
                            onLongClick = { menuExpanded = true }
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectionMode) {
                        Checkbox(checked = isSelected, onCheckedChange = { onTap() })
                    } else {
                        Icon(
                            imageVector = fileIcon,
                            contentDescription = null,
                            tint = if (item.isDirectory) MaterialTheme.colorScheme.primary else fileTint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = compactMeta,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f))
            }
            contextMenu()
        }
        return
    }

    Surface(
        onClick = onTap,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainer,
        shape = expressiveGroupShape(index, count)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Checkbox(checked = isSelected, onCheckedChange = { onTap() })
                Spacer(Modifier.width(2.dp))
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(fileTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = fileIcon,
                    contentDescription = null,
                    tint = fileTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = fullMeta,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) {
                if (!item.isDirectory) {
                    IconButton(onClick = onDownloadToLocal) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Download ${item.name} to Local",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More actions for ${item.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    contextMenu()
                }
            }
        }
    }
}
