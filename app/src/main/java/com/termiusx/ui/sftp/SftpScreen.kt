package com.termiusx.ui.sftp

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VideoFile
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.ssh.SftpFileItem
import com.termiusx.terminal.TransferDirection
import com.termiusx.terminal.TransferState
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.ConfirmDestructiveDialog
import com.termiusx.ui.components.EmptyOrFilteredState
import com.termiusx.ui.components.expressiveGroupShape
import com.termiusx.ui.components.formatByteCount
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SftpSortMode(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    MODIFIED("Modified")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SftpScreen(
    viewModel: TermiVaultViewModel,
    onOpenTerminalWorkspace: () -> Unit
) {
    val sftpTabs by viewModel.sessionManager.sftpTabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.sessionManager.activeSftpTabId.collectAsStateWithLifecycle()
    val transfers by viewModel.sessionManager.transfers.collectAsStateWithLifecycle()
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val sshHosts = remember(hosts) {
        hosts.filter { it.protocol == ConnectionProtocol.SSH.name || it.protocol == ConnectionProtocol.RESILIENT_SSH.name }
    }

    val extras = TermiVaultThemeExtras
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val activeTab = sftpTabs.firstOrNull { it.id == activeTabId } ?: sftpTabs.lastOrNull()
    val activeTransferCount = transfers.count { it.state == TransferState.IN_PROGRESS }
    val scope = rememberCoroutineScope()

    var showHostPicker by remember { mutableStateOf(false) }
    var showTransfersSheet by remember { mutableStateOf(false) }
    var showMkdirDialog by remember { mutableStateOf(false) }
    var showSearchField by remember { mutableStateOf(false) }
    var searchFilter by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(SftpSortMode.NAME) }
    var sortAscending by remember { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var chmodTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var propertiesTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var copyToTabTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var pendingUploadConflict by remember { mutableStateOf<Pair<android.net.Uri, String>?>(null) }
    var editFileTarget by remember { mutableStateOf<Pair<SftpFileItem, String>?>(null) }
    var pendingDownloadItem by remember { mutableStateOf<SftpFileItem?>(null) }

    val uploadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && activeTab != null) {
            scope.launch {
                val fileName = com.termiusx.ssh.SftpClientSession.resolveDisplayName(context.contentResolver, uri) ?: "upload"
                val exists = viewModel.sessionManager.sftpCheckConflict(activeTab.id, fileName)
                if (exists) {
                    pendingUploadConflict = uri to fileName
                } else {
                    viewModel.sessionManager.enqueueSftpUpload(activeTab.id, uri, fileName)
                    showTransfersSheet = true
                }
            }
        }
    }

    val downloadCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val item = pendingDownloadItem
        pendingDownloadItem = null
        if (uri != null && item != null && activeTab != null) {
            viewModel.sessionManager.enqueueSftpDownload(activeTab.id, item, uri)
            showTransfersSheet = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // SFTP Expressive Header / Tab Strip + Transfers Button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (sftpTabs.isEmpty()) {
                        Text(
                            text = "SFTP",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    } else {
                        sftpTabs.forEach { tab ->
                            val selected = tab.id == activeTab?.id
                            Surface(
                                onClick = { viewModel.sessionManager.selectSftpTab(tab.id) },
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .padding(start = 12.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FolderOpen,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else extras.statusSftp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = tab.hostLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(onClick = { viewModel.sessionManager.closeSftpTab(tab.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Close ${tab.hostLabel}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { showHostPicker = true },
                    modifier = Modifier.testTag("btn_new_sftp_tab")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Open SFTP host",
                        tint = extras.statusSftp
                    )
                }

                IconButton(
                    onClick = { showTransfersSheet = true },
                    modifier = Modifier.testTag("btn_sftp_transfers")
                ) {
                    BadgedBox(
                        badge = {
                            if (activeTransferCount > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ) {
                                    Text("$activeTransferCount", fontSize = 10.sp)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapVert,
                            contentDescription = "File transfers",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (activeTab == null) {
            EmptyOrFilteredState(
                icon = Icons.Filled.FolderOpen,
                title = "Built-in SFTP Browser",
                subtitle = "Browse remote directories, upload or download files, edit configs, and manage chmod permissions.",
                actionLabel = "Select SSH Host",
                onAction = { showHostPicker = true },
                modifier = Modifier.padding(bottom = 24.dp)
            )
        } else {
            // Tappable Breadcrumb Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    val parent = activeTab.currentPath.trimEnd('/').substringBeforeLast('/', "").ifEmpty { "/" }
                    viewModel.sessionManager.navigateSftp(activeTab.id, parent)
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Parent folder",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Interactive path segments (always LTR for POSIX paths)
                val breadcrumbs = remember(activeTab.currentPath) {
                    buildPathBreadcrumbs(activeTab.currentPath)
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        breadcrumbs.forEachIndexed { index, (label, path) ->
                            val isLast = index == breadcrumbs.lastIndex
                            Surface(
                                onClick = {
                                    if (!isLast) {
                                        viewModel.sessionManager.navigateSftp(activeTab.id, path)
                                    }
                                },
                                color = if (isLast) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = CircleShape,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isLast) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            if (!isLast) {
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Compact Action Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.sessionManager.toggleSftpHidden(activeTab.id) }) {
                        Icon(
                            imageVector = if (activeTab.showHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = if (activeTab.showHidden) "Hide dotfiles" else "Show dotfiles",
                            tint = if (activeTab.showHidden) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = { showMkdirDialog = true }) {
                        Icon(
                            imageVector = Icons.Filled.CreateNewFolder,
                            contentDescription = "New folder",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = { uploadPicker.launch(arrayOf("*/*")) }) {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = "Upload file",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = {
                        selectionMode = !selectionMode
                        if (!selectionMode) selectedPaths = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Filled.SelectAll,
                            contentDescription = if (selectionMode) "Exit selection" else "Multi-select files",
                            tint = if (selectionMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        showSearchField = !showSearchField
                        if (!showSearchField) searchFilter = ""
                    }) {
                        Icon(
                            imageVector = if (showSearchField) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = if (showSearchField) "Close file filter" else "Filter files",
                            tint = if (showSearchField) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "Sort files",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            SftpSortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text("Sort by ${mode.label}") },
                                    trailingIcon = if (sortMode == mode) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                    onClick = {
                                        sortMode = mode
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
                        }
                    }
                    IconButton(onClick = {
                        val host = hosts.firstOrNull { it.id == activeTab.hostId }
                        if (host != null) {
                            viewModel.connectHost(host)
                            onOpenTerminalWorkspace()
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = "Open Terminal",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = { viewModel.sessionManager.navigateSftp(activeTab.id, activeTab.currentPath) }) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh directory",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
            if (showSearchField) {
                OutlinedTextField(
                    value = searchFilter,
                    onValueChange = { searchFilter = it },
                    placeholder = { Text("Filter files in ${activeTab.currentPath}…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = if (searchFilter.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchFilter = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear filter", modifier = Modifier.size(18.dp))
                            }
                        }
                    } else null,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            if (selectionMode) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "${selectedPaths.size} selected",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { confirmBatchDelete = true },
                            enabled = selectedPaths.isNotEmpty()
                        ) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = {
                            selectionMode = false
                            selectedPaths = emptySet()
                        }) { Text("Done") }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when {
                activeTab.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        onAction = { viewModel.sessionManager.navigateSftp(activeTab.id, activeTab.currentPath) },
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                }
                else -> {
                    val visibleFiles = remember(activeTab.files, activeTab.showHidden, searchFilter, sortMode, sortAscending) {
                        val hiddenFiltered = if (activeTab.showHidden) activeTab.files
                        else activeTab.files.filterNot { it.name.startsWith(".") }
                        val queryFiltered = if (searchFilter.isBlank()) hiddenFiltered
                        else hiddenFiltered.filter { it.name.contains(searchFilter, ignoreCase = true) }
                        val cmp = when (sortMode) {
                            SftpSortMode.NAME -> if (sortAscending) {
                                compareByDescending<SftpFileItem> { it.isDirectory }.thenBy { it.name.lowercase() }
                            } else {
                                compareByDescending<SftpFileItem> { it.isDirectory }.thenByDescending { it.name.lowercase() }
                            }
                            SftpSortMode.SIZE -> if (sortAscending) {
                                compareByDescending<SftpFileItem> { it.isDirectory }.thenBy { it.sizeBytes }
                            } else {
                                compareByDescending<SftpFileItem> { it.isDirectory }.thenByDescending { it.sizeBytes }
                            }
                            SftpSortMode.MODIFIED -> if (sortAscending) {
                                compareByDescending<SftpFileItem> { it.isDirectory }.thenBy { it.modifiedEpochSec }
                            } else {
                                compareByDescending<SftpFileItem> { it.isDirectory }.thenByDescending { it.modifiedEpochSec }
                            }
                        }
                        queryFiltered.sortedWith(cmp)
                    }
                    if (visibleFiles.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            EmptyOrFilteredState(
                                icon = if (searchFilter.isNotBlank()) Icons.Filled.SearchOff else Icons.Filled.FolderOpen,
                                title = if (searchFilter.isNotBlank()) "No Matching Files" else "Empty Folder",
                                subtitle = when {
                                    searchFilter.isNotBlank() -> "No files match '$searchFilter'."
                                    !activeTab.showHidden && activeTab.files.isNotEmpty() ->
                                        "Hidden dotfiles exist here. Tap the eye icon to reveal them."
                                    else -> "No files in ${activeTab.currentPath}."
                                },
                                actionLabel = if (searchFilter.isNotBlank()) "Clear Filter" else "Upload File",
                                onAction = {
                                    if (searchFilter.isNotBlank()) searchFilter = ""
                                    else uploadPicker.launch(arrayOf("*/*"))
                                },
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (searchFilter.isBlank()) {
                                OutlinedButton(
                                    onClick = { showMkdirDialog = true },
                                    modifier = Modifier.padding(bottom = 24.dp)
                                ) {
                                    Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("New Folder")
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            itemsIndexed(visibleFiles, key = { _, it -> it.fullPath }) { idx, item ->
                                val isChecked = item.fullPath in selectedPaths
                                SftpFileRow(
                                    item = item,
                                    index = idx,
                                    count = visibleFiles.size,
                                    selectionMode = selectionMode,
                                    isSelected = isChecked,
                                    canCopyToOtherTab = !item.isDirectory && sftpTabs.size > 1,
                                    onOpen = {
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
                                    onDownload = {
                                        pendingDownloadItem = item
                                        downloadCreator.launch(item.name)
                                    },
                                    onEditText = {
                                        scope.launch {
                                            viewModel.sessionManager.sftpReadText(activeTab.id, item.fullPath)
                                                .onSuccess { text -> editFileTarget = item to text }
                                                .onFailure { err -> viewModel.postMessage(err.message ?: "Open failed") }
                                        }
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

    if (showHostPicker) {
        AlertDialog(
            onDismissRequest = { showHostPicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Open SFTP Connection", style = MaterialTheme.typography.headlineSmall) },
            text = {
                if (sshHosts.isEmpty()) {
                    Text(
                        text = "No SSH hosts found. Add an SSH host first to browse files over SFTP.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(260.dp)
                    ) {
                        items(sshHosts, key = { it.id }) { host ->
                            Card(
                                onClick = {
                                    viewModel.openSftpForHost(host)
                                    showHostPicker = false
                                },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = extras.statusSftp)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = host.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${host.username.ifBlank { "root" }}@${host.address}",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHostPicker = false }) { Text("Close") }
            }
        )
    }

    if (showTransfersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTransfersSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Transfers",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (transfers.any { it.state != TransferState.IN_PROGRESS }) {
                        TextButton(onClick = { viewModel.sessionManager.clearCompletedTransfers() }) {
                            Text("Clear Completed")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (transfers.isEmpty()) {
                    Text(
                        text = "No active or recent file transfers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.height(300.dp)
                    ) {
                        items(transfers, key = { it.id }) { tx ->
                            val isFailed = tx.state == TransferState.FAILED
                            val isDone = tx.state == TransferState.COMPLETED
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = when (tx.direction) {
                                                TransferDirection.UPLOAD -> Icons.Filled.CloudUpload
                                                TransferDirection.DOWNLOAD -> Icons.Filled.Download
                                                TransferDirection.COPY -> Icons.Filled.DriveFileMove
                                            },
                                            contentDescription = null,
                                            tint = if (isFailed) MaterialTheme.colorScheme.error else if (isDone) extras.statusConnected else extras.statusSftp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tx.fileName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val bytesInfo = if (tx.totalBytes > 0L) {
                                                "${formatByteCount(tx.bytesTransferred)} / ${formatByteCount(tx.totalBytes)}"
                                            } else {
                                                formatByteCount(tx.bytesTransferred)
                                            }
                                            val stateLabel = when (tx.state) {
                                                TransferState.IN_PROGRESS -> "Transferring"
                                                TransferState.COMPLETED -> "Completed"
                                                TransferState.FAILED -> "Failed"
                                                TransferState.CANCELLED -> "Cancelled"
                                            }
                                            Text(
                                                text = "${tx.hostLabel} • $stateLabel • $bytesInfo",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (tx.state == TransferState.IN_PROGRESS) {
                                            IconButton(onClick = { viewModel.sessionManager.cancelTransfer(tx.id) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Cancel transfer",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                    if (!tx.errorMessage.isNullOrBlank()) {
                                        Text(
                                            text = tx.errorMessage,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    val progress = (tx.bytesTransferred.toFloat() / tx.totalBytes.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = if (isFailed) MaterialTheme.colorScheme.error else if (isDone) extras.statusConnected else extras.statusSftp,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMkdirDialog && activeTab != null) {
        var name by remember { mutableStateOf("") }
        val trimmed = name.trim()
        val invalidName = trimmed.contains("/") || trimmed == "." || trimmed == ".."
        AlertDialog(
            onDismissRequest = { showMkdirDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Create Remote Folder", style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder Name") },
                    isError = invalidName,
                    supportingText = {
                        if (invalidName) Text("Folder name cannot contain '/' or be '.' / '..'")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.sessionManager.sftpMkdir(activeTab.id, trimmed)
                        showMkdirDialog = false
                    },
                    enabled = trimmed.isNotEmpty() && !invalidName
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showMkdirDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        var newName by remember(target.fullPath) { mutableStateOf(target.name) }
        val trimmed = newName.trim()
        val invalidName = trimmed.contains("/") || trimmed == "." || trimmed == ".."
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Rename", style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New Name") },
                    isError = invalidName,
                    supportingText = {
                        if (invalidName) Text("Name cannot contain '/' or be '.' / '..'")
                    },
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
                    enabled = trimmed.isNotEmpty() && !invalidName && trimmed != target.name
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    chmodTarget?.let { target ->
        var octal by remember(target.fullPath) {
            mutableStateOf((target.octalPermissions and 0x1FF).toString(8).padStart(3, '0'))
        }
        val permInt = octal.takeLast(3).toIntOrNull(8) ?: 0
        fun updateBit(bitMask: Int, enabled: Boolean) {
            val updated = if (enabled) (permInt or bitMask) else (permInt and bitMask.inv())
            val prefix = if (octal.length == 4) octal.first().toString() else ""
            octal = prefix + (updated and 0x1FF).toString(8).padStart(3, '0')
        }
        AlertDialog(
            onDismissRequest = { chmodTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Permissions (chmod)", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${target.name} (${target.permissionsString})",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall
                    )
                    // 3x3 Interactive Unix Permission Matrix
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Spacer(Modifier.weight(1.2f))
                                listOf("Read", "Write", "Exec").forEach { col ->
                                    Text(
                                        col,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            val scopes = listOf(
                                Triple("Owner", 6, listOf(0b100, 0b010, 0b001)),
                                Triple("Group", 3, listOf(0b100, 0b010, 0b001)),
                                Triple("Other", 0, listOf(0b100, 0b010, 0b001))
                            )
                            scopes.forEach { (scopeLabel, shift, bits) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        scopeLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1.2f)
                                    )
                                    bits.forEach { bit ->
                                        val mask = bit shl shift
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Checkbox(
                                                checked = (permInt and mask) != 0,
                                                onCheckedChange = { checked -> updateBit(mask, checked) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("600", "644", "755", "777").forEach { preset ->
                            FilterChip(
                                selected = octal == preset,
                                onClick = { octal = preset },
                                label = { Text(preset, fontFamily = JetBrainsMonoFamily) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = octal,
                        onValueChange = { if (it.length <= 4 && it.all { c -> c in '0'..'7' }) octal = it },
                        label = { Text("Octal Mode (e.g. 755 or 644)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        activeTab?.let { viewModel.sessionManager.sftpChmod(it.id, target, octal) }
                        chmodTarget = null
                    },
                    enabled = octal.length in 3..4
                ) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { chmodTarget = null }) { Text("Cancel") } }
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

    pendingUploadConflict?.let { (uri, fileName) ->
        AlertDialog(
            onDismissRequest = { pendingUploadConflict = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("File Already Exists") },
            text = { Text("\"$fileName\" already exists in ${activeTab?.currentPath ?: "/"}. Replace it or upload with a new name?") },
            confirmButton = {
                Button(onClick = {
                    activeTab?.let {
                        viewModel.sessionManager.enqueueSftpUpload(it.id, uri, fileName)
                        showTransfersSheet = true
                    }
                    pendingUploadConflict = null
                }) { Text("Replace") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        val tab = activeTab
                        pendingUploadConflict = null
                        if (tab != null) {
                            scope.launch {
                                val unique = viewModel.sessionManager.sftpResolveUniqueName(tab.id, fileName)
                                viewModel.sessionManager.enqueueSftpUpload(tab.id, uri, unique)
                                showTransfersSheet = true
                            }
                        }
                    }) { Text("Keep Both") }
                    TextButton(onClick = { pendingUploadConflict = null }) { Text("Cancel") }
                }
            }
        )
    }

    propertiesTarget?.let { item ->
        val df = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { propertiesTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("File Properties", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name: ${item.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Path: ${item.fullPath}", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall)
                    Text("Type: ${when { item.isSymlink -> "Symlink"; item.isDirectory -> "Directory"; else -> "Regular File" }}", style = MaterialTheme.typography.bodySmall)
                    if (!item.symlinkTarget.isNullOrBlank()) {
                        Text("Target: ${item.symlinkTarget}", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text("Size: ${formatByteCount(item.sizeBytes)} (${item.sizeBytes} bytes)", style = MaterialTheme.typography.bodySmall)
                    Text("Permissions: ${item.permissionsString} (${(item.octalPermissions and 0x1FF).toString(8).padStart(3, '0')})", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall)
                    Text("Owner UID / GID: ${item.uid} : ${item.gid}", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall)
                    if (item.modifiedEpochSec > 0L) {
                        Text("Modified: ${df.format(Date(item.modifiedEpochSec * 1000L))}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { propertiesTarget = null }) { Text("Close") } }
        )
    }

    copyToTabTarget?.let { item ->
        val otherTabs = sftpTabs.filter { it.id != activeTab?.id }
        AlertDialog(
            onDismissRequest = { copyToTabTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Copy to Another Host") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Stream \"${item.name}\" directly to an open SFTP tab:", style = MaterialTheme.typography.bodySmall)
                    otherTabs.forEach { dst ->
                        Card(
                            onClick = {
                                activeTab?.let { src ->
                                    viewModel.sessionManager.copySftpFileBetweenTabs(src.id, item, dst.id)
                                    showTransfersSheet = true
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
        var content by remember(item.fullPath) { mutableStateOf(initialContent) }
        var confirmDiscard by remember(item.fullPath) { mutableStateOf(false) }
        val isDirty = content != initialContent

        Dialog(
            onDismissRequest = {
                if (isDirty) confirmDiscard = true else editFileTarget = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = {
                            if (isDirty) confirmDiscard = true else editFileTarget = null
                        }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close file editor",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.fullPath,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = {
                                val tabId = activeTab?.id ?: return@Button
                                scope.launch {
                                    viewModel.sessionManager.sftpWriteText(tabId, item.fullPath, content)
                                        .onSuccess {
                                            viewModel.postMessage("Saved ${item.name}")
                                            viewModel.sessionManager.navigateSftp(tabId, activeTab.currentPath)
                                        }
                                        .onFailure { viewModel.postMessage("Save failed: ${it.message}") }
                                    editFileTarget = null
                                }
                            },
                            shape = CircleShape
                        ) {
                            Text("Save")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 13.sp, lineHeight = 19.sp),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(14.dp)
                    )
                }
            }
        }

        if (confirmDiscard) {
            ConfirmDestructiveDialog(
                title = "Discard unsaved changes?",
                message = "Your edits to '${item.name}' have not been saved to the remote server.",
                confirmLabel = "Discard",
                onConfirm = { editFileTarget = null },
                onDismiss = { confirmDiscard = false }
            )
        }
    }
}

@Composable
private fun SftpFileRow(
    item: SftpFileItem,
    index: Int,
    count: Int,
    selectionMode: Boolean,
    isSelected: Boolean,
    canCopyToOtherTab: Boolean,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onEditText: () -> Unit,
    onShare: () -> Unit,
    onCopyToOtherTab: () -> Unit,
    onProperties: () -> Unit,
    onCopyPath: () -> Unit,
    onChmod: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    val (fileIcon, fileTint) = rememberFileIconSpec(item)

    Surface(
        onClick = onOpen,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainer,
        shape = expressiveGroupShape(index, count)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Checkbox(checked = isSelected, onCheckedChange = { onOpen() })
                Spacer(Modifier.width(4.dp))
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(fileTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = fileIcon,
                    contentDescription = null,
                    tint = fileTint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.isSymlink && !item.symlinkTarget.isNullOrBlank()) "${item.name} -> ${item.symlinkTarget}" else item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val timePart = if (item.modifiedEpochSec > 0L) " • ${dateFormat.format(Date(item.modifiedEpochSec * 1000L))}" else ""
                Text(
                    text = "${item.permissionsString} • ${if (item.isDirectory) "Folder" else formatByteCount(item.sizeBytes)}$timePart",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) {
                if (!item.isDirectory) {
                    IconButton(onClick = onDownload) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Download ${item.name}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More actions for ${item.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                            DropdownMenuItem(
                                text = { Text("Share File") },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = { menuExpanded = false; onShare() }
                            )
                        }
                        if (canCopyToOtherTab) {
                            DropdownMenuItem(
                                text = { Text("Copy to Another SFTP Tab") },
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
            }
        }
    }
}

private fun buildPathBreadcrumbs(path: String): List<Pair<String, String>> {
    val clean = path.trim().ifEmpty { "/" }
    if (clean == "/") return listOf("/" to "/")
    val segments = clean.split('/').filter { it.isNotEmpty() }
    val result = mutableListOf("/" to "/")
    var acc = ""
    segments.forEach { seg ->
        acc = "$acc/$seg"
        result.add(seg to acc)
    }
    return result
}

@Composable
private fun rememberFileIconSpec(item: SftpFileItem): Pair<ImageVector, Color> {
    val extras = TermiVaultThemeExtras
    if (item.isDirectory) return Icons.Filled.Folder to extras.statusSftp
    if (item.isSymlink) return Icons.Filled.Link to MaterialTheme.colorScheme.tertiary
    val ext = item.name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "yml", "yaml", "toml" -> Icons.Filled.AccountTree to MaterialTheme.colorScheme.tertiary
        "json" -> Icons.Filled.DataObject to MaterialTheme.colorScheme.tertiary
        "sh", "bash", "zsh", "fish", "ps1", "bat" -> Icons.Filled.Terminal to MaterialTheme.colorScheme.secondary
        "xml", "html", "css", "js", "ts", "kt", "kts", "java", "py", "go", "rs", "c", "cpp", "h", "dart", "swift", "php", "rb", "ini", "conf", "env", "properties" ->
            Icons.Filled.Code to MaterialTheme.colorScheme.primary
        "md", "txt", "log", "rtf" -> Icons.Filled.Description to MaterialTheme.colorScheme.onSurfaceVariant
        "png", "jpg", "jpeg", "gif", "webp", "svg", "bmp", "ico", "heic" ->
            Icons.Filled.Image to MaterialTheme.colorScheme.primary
        "pdf" -> Icons.Filled.PictureAsPdf to MaterialTheme.colorScheme.error
        "zip", "tar", "gz", "tgz", "bz2", "xz", "7z", "rar" ->
            Icons.Filled.Archive to MaterialTheme.colorScheme.tertiary
        "csv", "tsv", "xls", "xlsx" -> Icons.Filled.TableChart to MaterialTheme.colorScheme.secondary
        "db", "sqlite", "sqlite3", "sql" -> Icons.Filled.Storage to MaterialTheme.colorScheme.secondary
        "mp3", "wav", "flac", "aac", "ogg", "m4a" -> Icons.Filled.AudioFile to MaterialTheme.colorScheme.primary
        "mp4", "mkv", "webm", "mov", "avi" -> Icons.Filled.VideoFile to MaterialTheme.colorScheme.primary
        "apk", "aab", "deb", "rpm" -> Icons.Filled.Apps to MaterialTheme.colorScheme.tertiary
        else -> Icons.AutoMirrored.Filled.InsertDriveFile to MaterialTheme.colorScheme.onSurfaceVariant
    }
}
