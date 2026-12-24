package com.termiusx.ui.sftp

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.termiusx.ssh.LocalFileItem
import com.termiusx.ssh.LocalWorkspaceManager
import com.termiusx.ssh.SftpSortMode
import com.termiusx.ui.components.ConfirmDestructiveDialog
import com.termiusx.ui.components.EmptyOrFilteredState
import com.termiusx.ui.components.expressiveGroupShape
import com.termiusx.ui.components.formatByteCount
import com.termiusx.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.launch
import java.io.File

private object StoragePromptGuard {
    var autoPromptedThisSession = false
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LocalFilePane(
    workspace: LocalWorkspaceManager,
    currentDir: File,
    onDirChange: (File) -> Unit,
    refreshSignal: Int,
    foldersFirst: Boolean,
    onToggleFoldersFirst: (Boolean) -> Unit,
    hasActiveRemoteTarget: Boolean,
    onUploadFilesToRemote: (List<File>) -> Unit,
    onPostMessage: (String) -> Unit,
    isActive: Boolean,
    onActivate: () -> Unit,
    compact: Boolean,
    onBindActions: (ActivePaneActions) -> Unit,
    onRequestCreateSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var hasFullAccess by remember { mutableStateOf(workspace.hasFullStorageAccess()) }
    val roots = remember(workspace, hasFullAccess) { workspace.availableRoots() }
    val defaultRoot = remember(workspace, hasFullAccess) { workspace.defaultRootDir() }

    var files by remember(currentDir) {
        val initialItems = if (currentDir.exists() && currentDir.isDirectory) {
            currentDir.listFiles()?.map { f ->
                LocalFileItem(
                    name = f.name,
                    fullPath = f.absolutePath,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) 0L else f.length(),
                    modifiedEpochMs = f.lastModified()
                )
            }.orEmpty()
        } else emptyList()
        mutableStateOf(initialItems)
    }
    var isLoading by remember(currentDir) { mutableStateOf(false) }
    var showHidden by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(SftpSortMode.NAME) }
    var sortAscending by remember { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var backStack by remember { mutableStateOf<List<File>>(emptyList()) }
    var pathHistory by remember { mutableStateOf<List<String>>(listOf(currentDir.absolutePath)) }

    var renameTarget by remember { mutableStateOf<LocalFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<LocalFileItem?>(null) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Pair<LocalFileItem, String>?>(null) }

    fun reload() {
        scope.launch {
            if (files.isEmpty()) isLoading = true
            val freshFiles = workspace.listDirectory(currentDir)
            files = freshFiles
            selectedPaths = selectedPaths.filter { path -> freshFiles.any { it.fullPath == path } }.toSet()
            isLoading = false
        }
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.all { it }
        hasFullAccess = workspace.hasFullStorageAccess() || granted
        if (hasFullAccess) {
            val storageRoot = workspace.androidStorageRootDir()
            if (storageRoot.exists()) {
                onDirChange(storageRoot)
            }
            reload()
        }
    }

    fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                context.startActivity(workspace.createManageAllFilesIntent())
            }.onFailure {
                runCatching {
                    context.startActivity(workspace.createManageAllFilesFallbackIntent())
                }.onFailure { err ->
                    onPostMessage("Could not open storage permission settings: ${err.message}")
                }
            }
        } else {
            legacyPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    // Automatically request All Files Access on first open (matching ServerBox _ensureAndroidStorageAccess)
    LaunchedEffect(Unit) {
        if (!hasFullAccess && !StoragePromptGuard.autoPromptedThisSession) {
            StoragePromptGuard.autoPromptedThisSession = true
            requestStorageAccess()
        }
    }

    // Auto-switch to /storage/emulated/0 and refresh when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = workspace.hasFullStorageAccess()
                if (nowGranted && !hasFullAccess) {
                    hasFullAccess = true
                    val storageRoot = workspace.androidStorageRootDir()
                    if (storageRoot.exists()) {
                        pathHistory = (listOf(storageRoot.absolutePath) + pathHistory).distinct().take(16)
                        onDirChange(storageRoot)
                    }
                } else {
                    hasFullAccess = nowGranted
                }
                reload()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun navigateTo(target: File, recordBack: Boolean = true) {
        if (!workspace.isWithinAllowedRoots(target)) {
            onPostMessage(
                if (hasFullAccess) "Restricted path: ${target.absolutePath}"
                else "Grant All Files Access to browse ${target.absolutePath}"
            )
            return
        }
        if (!target.exists() || !target.isDirectory) {
            onPostMessage("Folder does not exist: ${target.name}")
            return
        }
        if (recordBack && target.absolutePath != currentDir.absolutePath) {
            backStack = (backStack + currentDir).takeLast(24)
        }
        selectionMode = false
        selectedPaths = emptySet()
        pathHistory = (listOf(target.absolutePath) + pathHistory).distinct().take(16)
        onDirChange(target)
    }

    LaunchedEffect(currentDir, refreshSignal) {
        reload()
    }

    val visibleFiles = remember(files, showHidden, searchQuery, sortMode, sortAscending, foldersFirst) {
        sortLocalFiles(files, showHidden, searchQuery, sortMode, sortAscending, foldersFirst)
    }
    val canGoParent = remember(currentDir, hasFullAccess) { workspace.canNavigateUp(currentDir) }

    val actions = remember(
        currentDir,
        selectedPaths,
        selectionMode,
        visibleFiles,
        hasActiveRemoteTarget,
        defaultRoot
    ) {
        object : ActivePaneActions {
            override val selectedCount: Int get() = selectedPaths.size
            override val selectionMode: Boolean get() = selectionMode
            override fun onGoHome() = navigateTo(defaultRoot)
            override fun onNavigateUp() {
                val parent = currentDir.parentFile
                if (parent != null && workspace.isWithinAllowedRoots(parent)) {
                    navigateTo(parent)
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
                val chosen = files.filter { it.fullPath in selectedPaths }.map { File(it.fullPath) }
                if (chosen.isNotEmpty() && hasActiveRemoteTarget) {
                    onUploadFilesToRemote(chosen)
                    selectionMode = false
                    selectedPaths = emptySet()
                }
            }
            override fun onCreate() = onRequestCreateSheet()
            override fun onDeleteSelected() {
                if (selectedPaths.isNotEmpty()) confirmBatchDelete = true
            }
            override fun onRefresh() = reload()
        }
    }

    LaunchedEffect(actions, isActive) {
        if (isActive) onBindActions(actions)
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
                    if (ev.changes.any { it.pressed }) {
                        onActivate()
                    }
                }
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pane Header (ServerBox minimal header in split mode: Icon + "Device" + Refresh + Overflow)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (compact) 10.dp else 12.dp, end = if (compact) 2.dp else 8.dp, top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Devices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(if (compact) 19.dp else 20.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "Device",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (compact) {
                    IconButton(onClick = { reload() }) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh device files",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                } else {
                    IconButton(onClick = { showHidden = !showHidden }) {
                        Icon(
                            imageVector = if (showHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = if (showHidden) "Hide dotfiles" else "Show dotfiles",
                            tint = if (showHidden) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    }) {
                        Icon(
                            imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "Filter device files",
                            tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(
                            imageVector = if (compact) Icons.Filled.MoreVert else Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Device options & sort",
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
                            DropdownMenuItem(
                                text = { Text(if (showHidden) "Hide dotfiles" else "Show dotfiles") },
                                leadingIcon = {
                                    Icon(
                                        if (showHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showHidden = !showHidden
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
                            if (roots.size > 1) {
                                HorizontalDivider()
                                roots.forEach { (label, rootFile) ->
                                    DropdownMenuItem(
                                        text = { Text("Open $label") },
                                        leadingIcon = { Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                        trailingIcon = if (currentDir.absolutePath == rootFile.absolutePath) {
                                            { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                        } else null,
                                        onClick = {
                                            navigateTo(rootFile)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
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
                            trailingIcon = {
                                Checkbox(checked = foldersFirst, onCheckedChange = null)
                            },
                            onClick = {
                                onToggleFoldersFirst(!foldersFirst)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }

            if (!hasFullAccess) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 3.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (compact) "Allow /storage access" else "Allow All Files Access to browse /storage/emulated/0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        FilledTonalButton(
                            onClick = { requestStorageAccess() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text("Allow", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Quick Storage Roots Chips (shown in spacious single/tablet mode; in compact split mode tucked in ⋮ menu)
            if (roots.size > 1 && !compact) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    roots.forEach { (label, rootFile) ->
                        val activeRoot = currentDir.absolutePath == rootFile.absolutePath
                        Surface(
                            onClick = { navigateTo(rootFile) },
                            color = if (activeRoot) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            shape = CircleShape,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (activeRoot) FontWeight.Bold else FontWeight.Medium,
                                color = if (activeRoot) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Local Editable Path Bar
            val crumbs = remember(currentDir, hasFullAccess) {
                if (hasFullAccess) {
                    buildPosixBreadcrumbs(currentDir.absolutePath)
                } else {
                    val baseRoot = workspace.appWorkspaceDir()
                    val rel = currentDir.absolutePath.removePrefix(baseRoot.absolutePath)
                    val base = "Workspace" to baseRoot.absolutePath
                    if (rel.isEmpty() || rel == currentDir.absolutePath) {
                        listOf(base)
                    } else {
                        val segs = rel.trim('/').split('/').filter { it.isNotEmpty() }
                        val out = mutableListOf(base)
                        var accFile = baseRoot
                        segs.forEach { seg ->
                            accFile = File(accFile, seg)
                            out.add(seg to accFile.absolutePath)
                        }
                        out
                    }
                }
            }

            EditablePathBar(
                currentPath = currentDir.absolutePath,
                breadcrumbs = crumbs,
                pathHistory = pathHistory,
                onNavigateBack = {
                    val prev = backStack.lastOrNull()
                    if (prev != null) {
                        backStack = backStack.dropLast(1)
                        navigateTo(prev, recordBack = false)
                    } else {
                        val parent = currentDir.parentFile
                        if (parent != null && workspace.isWithinAllowedRoots(parent)) {
                            navigateTo(parent, recordBack = false)
                        }
                    }
                },
                onNavigatePath = { raw ->
                    val target = if (raw.startsWith("/")) {
                        File(raw)
                    } else {
                        File(currentDir, raw)
                    }
                    navigateTo(target)
                },
                compact = compact
            )

            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter local files…") },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            if (isLoading && files.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                }
            } else if (visibleFiles.isEmpty() && !canGoParent) {
                EmptyOrFilteredState(
                    icon = Icons.Filled.FolderOpen,
                    title = if (searchQuery.isNotBlank()) "No Matches" else "Empty Folder",
                    subtitle = if (searchQuery.isNotBlank()) "Nothing matches '$searchQuery'." else "Create a folder/file or download from a remote host.",
                    actionLabel = if (searchQuery.isNotBlank()) "Clear Filter" else "New Folder / File",
                    onAction = {
                        if (searchQuery.isNotBlank()) searchQuery = ""
                        else onRequestCreateSheet()
                    },
                    modifier = Modifier.padding(bottom = 72.dp)
                )
            } else {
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
                        item(key = "__parent_up__") {
                            if (compact) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    onActivate()
                                                    currentDir.parentFile?.let { navigateTo(it) }
                                                }
                                            )
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Parent folder",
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
                                        currentDir.parentFile?.let { navigateTo(it) }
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
                                            contentDescription = "Parent folder",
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
                        val isSelected = item.fullPath in selectedPaths
                        LocalFileRow(
                            item = item,
                            index = idx,
                            count = visibleFiles.size,
                            compact = compact,
                            selectionMode = selectionMode,
                            isSelected = isSelected,
                            canUpload = hasActiveRemoteTarget,
                            onTap = {
                                onActivate()
                                if (selectionMode) {
                                    selectedPaths = if (isSelected) selectedPaths - item.fullPath else selectedPaths + item.fullPath
                                } else if (item.isDirectory) {
                                    navigateTo(File(item.fullPath))
                                } else {
                                    scope.launch {
                                        runCatching { workspace.readTextFile(File(item.fullPath)) }
                                            .onSuccess { text -> editTarget = item to text }
                                            .onFailure { err -> onPostMessage(err.message ?: "Cannot preview file") }
                                    }
                                }
                            },
                            onUpload = { onUploadFilesToRemote(listOf(File(item.fullPath))) },
                            onEdit = {
                                scope.launch {
                                    runCatching { workspace.readTextFile(File(item.fullPath)) }
                                        .onSuccess { text -> editTarget = item to text }
                                        .onFailure { err -> onPostMessage(err.message ?: "Open failed") }
                                }
                            },
                            onOpenExternal = {
                                runCatching { workspace.openFileExternally(context, File(item.fullPath)) }
                                    .onFailure { onPostMessage("Open failed: ${it.message}") }
                            },
                            onDuplicate = {
                                scope.launch {
                                    runCatching { workspace.duplicate(File(item.fullPath)) }
                                        .onSuccess { reload() }
                                        .onFailure { onPostMessage("Duplicate failed: ${it.message}") }
                                }
                            },
                            onShare = {
                                runCatching {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        File(item.fullPath)
                                    )
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "*/*"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share ${item.name}"))
                                }.onFailure { onPostMessage("Share failed: ${it.message}") }
                            },
                            onCopyPath = {
                                clipboard.setText(AnnotatedString(item.fullPath))
                                onPostMessage("Copied ${item.fullPath}")
                            },
                            onRename = { renameTarget = item },
                            onDelete = { deleteTarget = item }
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        var newName by remember(target.fullPath) { mutableStateOf(target.name) }
        val trimmed = newName.trim()
        val invalid = trimmed.isEmpty() || trimmed.contains('/') || trimmed == "." || trimmed == ".."
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Rename Local Item") },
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
                        scope.launch {
                            runCatching { workspace.rename(File(target.fullPath), trimmed) }
                                .onSuccess { reload() }
                                .onFailure { onPostMessage("Rename failed: ${it.message}") }
                            renameTarget = null
                        }
                    },
                    enabled = !invalid && trimmed != target.name
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDestructiveDialog(
            title = if (target.isDirectory) "Delete Local Folder?" else "Delete Local File?",
            message = "Remove \"${target.name}\" from device storage?",
            confirmLabel = "Delete",
            onConfirm = {
                scope.launch {
                    runCatching { workspace.deleteAll(listOf(File(target.fullPath))) }
                        .onSuccess { reload() }
                        .onFailure { onPostMessage("Delete failed: ${it.message}") }
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (confirmBatchDelete) {
        val chosen = files.filter { it.fullPath in selectedPaths }
        ConfirmDestructiveDialog(
            title = "Delete ${chosen.size} Local Items?",
            message = "Remove ${chosen.size} selected items from device storage?",
            confirmLabel = "Delete All",
            onConfirm = {
                scope.launch {
                    runCatching { workspace.deleteAll(chosen.map { File(it.fullPath) }) }
                        .onSuccess {
                            selectionMode = false
                            selectedPaths = emptySet()
                            reload()
                        }
                        .onFailure { onPostMessage("Delete failed: ${it.message}") }
                }
            },
            onDismiss = { confirmBatchDelete = false }
        )
    }

    editTarget?.let { (item, content) ->
        SftpTextEditorDialog(
            title = item.name,
            subtitle = item.fullPath,
            initialContent = content,
            onSave = { updated ->
                scope.launch {
                    runCatching { workspace.writeTextFile(File(item.fullPath), updated) }
                        .onSuccess {
                            onPostMessage("Saved ${item.name}")
                            reload()
                        }
                        .onFailure { onPostMessage("Save failed: ${it.message}") }
                    editTarget = null
                }
            },
            onDismiss = { editTarget = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LocalFileRow(
    item: LocalFileItem,
    index: Int,
    count: Int,
    compact: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    canUpload: Boolean,
    onTap: () -> Unit,
    onUpload: () -> Unit,
    onEdit: () -> Unit,
    onOpenExternal: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onCopyPath: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val (icon, tint) = rememberVisualFileIcon(item.name, item.isDirectory)
    val rowMeta = buildString {
        append(formatShortTimestamp(item.modifiedEpochMs))
        if (!item.isDirectory) {
            append("  ")
            append(formatByteCount(item.sizeBytes))
        }
    }

    val contextMenu: @Composable () -> Unit = {
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            if (canUpload) {
                DropdownMenuItem(
                    text = { Text("Upload to Remote") },
                    leadingIcon = { Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { menuExpanded = false; onUpload() }
                )
            }
            if (!item.isDirectory) {
                DropdownMenuItem(
                    text = { Text("Edit Text") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = { menuExpanded = false; onEdit() }
                )
                DropdownMenuItem(
                    text = { Text("Open With…") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
                    onClick = { menuExpanded = false; onOpenExternal() }
                )
                DropdownMenuItem(
                    text = { Text("Share") },
                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                    onClick = { menuExpanded = false; onShare() }
                )
            }
            DropdownMenuItem(
                text = { Text("Duplicate") },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                onClick = { menuExpanded = false; onDuplicate() }
            )
            DropdownMenuItem(
                text = { Text("Copy Path") },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                onClick = { menuExpanded = false; onCopyPath() }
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
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (item.isDirectory) MaterialTheme.colorScheme.primary else tint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = rowMeta,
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
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rowMeta,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) {
                if (canUpload) {
                    IconButton(onClick = onUpload) {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = "Upload ${item.name}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Actions for ${item.name}",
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
