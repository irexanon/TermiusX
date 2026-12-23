package com.termiusx.ui.sftp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.ssh.LocalFileItem
import com.termiusx.ssh.SftpFileItem
import com.termiusx.ssh.SftpSortMode
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FilePaneSide { LOCAL, REMOTE }

enum class CompactPaneView(val label: String) {
    REMOTE("Remote"),
    LOCAL("Device"),
    SPLIT("Split")
}

interface ActivePaneActions {
    val selectedCount: Int
    val selectionMode: Boolean
    fun onGoHome()
    fun onNavigateUp()
    fun onToggleSelectionMode()
    fun onSelectAll()
    fun onClearSelection()
    fun onTransferSelected()
    fun onCreate()
    fun onDeleteSelected()
    fun onRefresh()
}

@Composable
fun rememberVisualFileIcon(
    name: String,
    isDirectory: Boolean,
    isSymlink: Boolean = false
): Pair<ImageVector, Color> {
    val extras = TermiVaultThemeExtras
    if (isDirectory) return Icons.Filled.Folder to extras.statusSftp
    if (isSymlink) return Icons.Filled.Link to MaterialTheme.colorScheme.tertiary
    val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
    return when (ext) {
        "yml", "yaml", "toml", "conf", "config", "ini", "env", "properties" ->
            Icons.Filled.AccountTree to MaterialTheme.colorScheme.tertiary
        "json", "json5", "jsonl" ->
            Icons.Filled.DataObject to MaterialTheme.colorScheme.tertiary
        "sh", "bash", "zsh", "fish", "ps1", "bat", "cmd" ->
            Icons.Filled.Terminal to MaterialTheme.colorScheme.secondary
        "xml", "xsl", "svg", "html", "htm", "css", "scss", "js", "jsx", "ts", "tsx",
        "kt", "kts", "java", "py", "go", "rs", "c", "cc", "cpp", "h", "hpp", "dart", "swift", "php", "rb" ->
            Icons.Filled.Code to MaterialTheme.colorScheme.primary
        "md", "markdown", "txt", "log", "rtf" ->
            Icons.Filled.Description to MaterialTheme.colorScheme.onSurfaceVariant
        "png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "heic", "avif" ->
            Icons.Filled.Image to MaterialTheme.colorScheme.primary
        "pdf" ->
            Icons.Filled.PictureAsPdf to MaterialTheme.colorScheme.error
        "zip", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "zst", "tzst", "7z", "rar", "lz4", "lzma", "rpm", "cpio" ->
            Icons.Filled.Archive to MaterialTheme.colorScheme.tertiary
        "csv", "tsv", "xls", "xlsx", "ods" ->
            Icons.Filled.TableChart to MaterialTheme.colorScheme.secondary
        "db", "sqlite", "sqlite3", "sql" ->
            Icons.Filled.Storage to MaterialTheme.colorScheme.secondary
        "mp3", "wav", "flac", "aac", "ogg", "m4a" ->
            Icons.Filled.AudioFile to MaterialTheme.colorScheme.primary
        "mp4", "mkv", "webm", "mov", "avi", "m4v" ->
            Icons.Filled.VideoFile to MaterialTheme.colorScheme.primary
        "apk", "aab", "deb", "msi", "exe", "ipa" ->
            Icons.Filled.Apps to MaterialTheme.colorScheme.tertiary
        else -> Icons.AutoMirrored.Filled.InsertDriveFile to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

fun formatShortTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "-"
    val df = SimpleDateFormat("yy-MM-dd HH:mm", Locale.getDefault())
    return df.format(Date(epochMs))
}

fun buildPosixBreadcrumbs(path: String): List<Pair<String, String>> {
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

fun sortRemoteFiles(
    files: List<SftpFileItem>,
    showHidden: Boolean,
    query: String,
    sortMode: SftpSortMode,
    ascending: Boolean,
    foldersFirst: Boolean
): List<SftpFileItem> {
    val filtered = files
        .asSequence()
        .filter { showHidden || !it.name.startsWith(".") }
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        .toList()

    val baseComparator = Comparator<SftpFileItem> { a, b ->
        if (foldersFirst && a.isDirectory != b.isDirectory) {
            return@Comparator if (a.isDirectory) -1 else 1
        }
        val raw = when (sortMode) {
            SftpSortMode.NAME -> a.name.lowercase(Locale.getDefault()).compareTo(b.name.lowercase(Locale.getDefault()))
            SftpSortMode.SIZE -> a.sizeBytes.compareTo(b.sizeBytes)
            SftpSortMode.MODIFIED -> a.modifiedEpochSec.compareTo(b.modifiedEpochSec)
        }
        if (ascending) raw else -raw
    }
    return filtered.sortedWith(baseComparator)
}

fun sortLocalFiles(
    files: List<LocalFileItem>,
    showHidden: Boolean,
    query: String,
    sortMode: SftpSortMode,
    ascending: Boolean,
    foldersFirst: Boolean
): List<LocalFileItem> {
    val filtered = files
        .asSequence()
        .filter { showHidden || !it.name.startsWith(".") }
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        .toList()

    val baseComparator = Comparator<LocalFileItem> { a, b ->
        if (foldersFirst && a.isDirectory != b.isDirectory) {
            return@Comparator if (a.isDirectory) -1 else 1
        }
        val raw = when (sortMode) {
            SftpSortMode.NAME -> a.name.lowercase(Locale.getDefault()).compareTo(b.name.lowercase(Locale.getDefault()))
            SftpSortMode.SIZE -> a.sizeBytes.compareTo(b.sizeBytes)
            SftpSortMode.MODIFIED -> a.modifiedEpochMs.compareTo(b.modifiedEpochMs)
        }
        if (ascending) raw else -raw
    }
    return filtered.sortedWith(baseComparator)
}

/**
 * Dual-mode path bar (breadcrumbs + tap-to-edit inline text bar + path history dropdown),
 * matching ServerBox's editable path bar ergonomics with Material 3 styling.
 */
@Composable
fun EditablePathBar(
    currentPath: String,
    breadcrumbs: List<Pair<String, String>>,
    pathHistory: List<String>,
    sudoActive: Boolean = false,
    onNavigateBack: () -> Unit,
    onNavigatePath: (String) -> Unit,
    compact: Boolean = false
) {
    var editing by remember(currentPath) { mutableStateOf(false) }
    var draftPath by remember(currentPath) { mutableStateOf(currentPath) }
    var historyMenuOpen by remember { mutableStateOf(false) }

    if (compact) {
        // ServerBox-style compact capsule path bar: [ 📁  /path/here  → ]
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(14.dp),
            border = if (sudoActive) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f))
            } else {
                BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .padding(start = 10.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = if (sudoActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(7.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = draftPath,
                            onValueChange = { draftPath = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    if (draftPath.isNotBlank()) onNavigatePath(draftPath.trim())
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                IconButton(
                    onClick = {
                        if (draftPath.isNotBlank()) onNavigatePath(draftPath.trim())
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Go to path",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
        return
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = if (sudoActive) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f))
        } else {
            BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp)
                )
            }

            if (editing) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = draftPath,
                            onValueChange = { draftPath = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = if (compact) 11.sp else 12.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    editing = false
                                    if (draftPath.isNotBlank()) onNavigatePath(draftPath.trim())
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                IconButton(onClick = {
                    editing = false
                    if (draftPath.isNotBlank()) onNavigatePath(draftPath.trim())
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Go to path",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = {
                    draftPath = currentPath
                    editing = false
                }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Cancel edit path",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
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
                                    if (isLast) {
                                        draftPath = currentPath
                                        editing = true
                                    } else {
                                        onNavigatePath(path)
                                    }
                                },
                                color = if (isLast) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shape = CircleShape,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = if (compact) 10.sp else 11.sp,
                                    fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isLast) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (!isLast) {
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
                if (sudoActive) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = "Sudo mode active",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .size(15.dp)
                    )
                }
                IconButton(onClick = {
                    draftPath = currentPath
                    editing = true
                }) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit path manually",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
                if (pathHistory.size > 1) {
                    Box {
                        IconButton(onClick = { historyMenuOpen = true }) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = "Visited paths history",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = historyMenuOpen,
                            onDismissRequest = { historyMenuOpen = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            pathHistory.forEach { histPath ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = histPath,
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    trailingIcon = if (histPath == currentPath) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                    onClick = {
                                        historyMenuOpen = false
                                        onNavigatePath(histPath)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared floating bottom pill toolbar (ported from ServerBox `_SharedFileToolbar`)
 * acting on whichever pane (`LOCAL` or `REMOTE`) is currently active.
 */
@Composable
fun SharedSftpBottomToolbar(
    activeSide: FilePaneSide,
    actions: ActivePaneActions?,
    canTransferCrossPane: Boolean,
    modifier: Modifier = Modifier
) {
    val bound = actions != null
    val selecting = actions?.selectionMode == true
    val selectedCount = actions?.selectedCount ?: 0
    val transferEnabled = bound && selectedCount > 0 && canTransferCrossPane

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            shape = CircleShape,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(
                    onClick = { if (selecting) actions?.onClearSelection() else actions?.onGoHome() },
                    enabled = bound
                ) {
                    Icon(
                        imageVector = if (selecting) Icons.Filled.Close else Icons.Filled.Home,
                        contentDescription = if (selecting) "Cancel selection" else "Go home",
                        tint = if (bound) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = { if (selecting) actions?.onSelectAll() else actions?.onToggleSelectionMode() },
                    enabled = bound
                ) {
                    BadgedBox(
                        badge = {
                            if (selectedCount > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ) {
                                    Text("$selectedCount", fontSize = 10.sp)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (selecting) Icons.Filled.SelectAll else Icons.Filled.Checklist,
                            contentDescription = if (selecting) "Select all" else "Select items",
                            tint = if (selecting) MaterialTheme.colorScheme.primary
                            else if (bound) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                // When items are selected: cross-pane Transfer (Upload → / Download ←).
                // Otherwise: quick Up / Parent directory navigation (matching ServerBox).
                IconButton(
                    onClick = {
                        if (selectedCount > 0) {
                            if (transferEnabled) actions?.onTransferSelected()
                        } else {
                            actions?.onNavigateUp()
                        }
                    },
                    enabled = if (selectedCount > 0) transferEnabled else bound
                ) {
                    val arrowIcon = if (selectedCount > 0) {
                        if (activeSide == FilePaneSide.LOCAL) Icons.AutoMirrored.Filled.ArrowForward
                        else Icons.AutoMirrored.Filled.ArrowBack
                    } else {
                        Icons.AutoMirrored.Filled.ArrowBack
                    }
                    val arrowDesc = when {
                        selectedCount > 0 && activeSide == FilePaneSide.LOCAL -> "Upload selected to remote"
                        selectedCount > 0 -> "Download selected to device"
                        else -> "Go to parent folder"
                    }
                    val arrowTint = when {
                        selectedCount > 0 && transferEnabled -> MaterialTheme.colorScheme.primary
                        selectedCount > 0 -> MaterialTheme.colorScheme.outline
                        bound -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.outline
                    }
                    Icon(
                        imageVector = arrowIcon,
                        contentDescription = arrowDesc,
                        tint = arrowTint,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = { actions?.onCreate() },
                    enabled = bound && !selecting
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "New file or folder",
                        tint = if (bound && !selecting) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = { actions?.onDeleteSelected() },
                    enabled = bound && selectedCount > 0
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete selected",
                        tint = if (bound && selectedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = { actions?.onRefresh() },
                    enabled = bound
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh pane",
                        tint = if (bound) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}
