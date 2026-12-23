package com.termiusx.ui.sftp

import android.content.Intent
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.termiusx.data.local.HostEntity
import com.termiusx.ssh.SftpArchiveHelper
import com.termiusx.ssh.SftpFileItem
import com.termiusx.terminal.SftpTransferItem
import com.termiusx.terminal.TransferDirection
import com.termiusx.terminal.TransferState
import com.termiusx.ui.components.ConfirmDestructiveDialog
import com.termiusx.ui.components.formatByteCount
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SftpTransfersSheet(
    transfers: List<SftpTransferItem>,
    onDismiss: () -> Unit,
    onCancelTransfer: (String) -> Unit,
    onRetryTransfer: (SftpTransferItem) -> Unit,
    onClearCompleted: () -> Unit,
    onOpenLocalFolder: (File) -> Unit,
    onPostMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val extras = TermiVaultThemeExtras
    var inspectErrorTx by remember { mutableStateOf<SftpTransferItem?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                    text = "Transfer Missions",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (transfers.any { it.state != TransferState.IN_PROGRESS }) {
                    TextButton(onClick = onClearCompleted) {
                        Text("Clear Done")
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
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.height(340.dp)
                ) {
                    items(transfers, key = { it.id }) { tx ->
                        val isFailed = tx.state == TransferState.FAILED
                        val isDone = tx.state == TransferState.COMPLETED
                        val isInProgress = tx.state == TransferState.IN_PROGRESS
                        val progress = (tx.bytesTransferred.toFloat() / tx.totalBytes.coerceAtLeast(1L)).coerceIn(0f, 1f)
                        val percentText = String.format(Locale.getDefault(), "%.1f%%", progress * 100f)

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
                                        tint = if (isFailed) MaterialTheme.colorScheme.error
                                        else if (isDone) extras.statusConnected
                                        else extras.statusSftp,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val bytesInfo = if (tx.totalBytes > 0L) {
                                            "${formatByteCount(tx.bytesTransferred)} / ${formatByteCount(tx.totalBytes)}"
                                        } else {
                                            formatByteCount(tx.bytesTransferred)
                                        }
                                        val detailText = when (tx.state) {
                                            TransferState.IN_PROGRESS -> buildString {
                                                append("${tx.hostLabel} • ${tx.stage.label} • $bytesInfo ($percentText)")
                                                if (tx.speedBytesPerSec > 0L) {
                                                    append(" • ${SftpArchiveHelper.formatSpeed(tx.speedBytesPerSec)}")
                                                }
                                            }
                                            TransferState.COMPLETED -> {
                                                val elapsed = (tx.finishedAtMs ?: System.currentTimeMillis()) - tx.startedAtMs
                                                "${tx.hostLabel} • ${SftpArchiveHelper.formatElapsedMs(elapsed)} • $bytesInfo"
                                            }
                                            TransferState.FAILED -> "${tx.hostLabel} • Failed • $bytesInfo"
                                            TransferState.CANCELLED -> "${tx.hostLabel} • Cancelled"
                                        }
                                        Text(
                                            text = detailText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (isInProgress) {
                                        IconButton(onClick = { onCancelTransfer(tx.id) }) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Cancel transfer",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    } else if (isFailed || tx.state == TransferState.CANCELLED) {
                                        if (isFailed && !tx.errorMessage.isNullOrBlank()) {
                                            IconButton(onClick = { inspectErrorTx = tx }) {
                                                Icon(
                                                    imageVector = Icons.Filled.ErrorOutline,
                                                    contentDescription = "Inspect error",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                        if (tx.direction != TransferDirection.COPY) {
                                            IconButton(onClick = { onRetryTransfer(tx) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Refresh,
                                                    contentDescription = "Retry transfer",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    } else if (isDone && tx.direction == TransferDirection.DOWNLOAD && tx.localFilePath != null) {
                                        val downloadedFile = File(tx.localFilePath)
                                        if (downloadedFile.exists()) {
                                            IconButton(onClick = {
                                                val targetDir = if (downloadedFile.isDirectory) downloadedFile else downloadedFile.parentFile
                                                if (targetDir != null) {
                                                    onOpenLocalFolder(targetDir)
                                                    onDismiss()
                                                }
                                            }) {
                                                Icon(
                                                    imageVector = Icons.Filled.FolderOpen,
                                                    contentDescription = "Open in Local pane",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (downloadedFile.isFile) {
                                                IconButton(onClick = {
                                                    runCatching {
                                                        val uri = FileProvider.getUriForFile(
                                                            context,
                                                            "${context.packageName}.fileprovider",
                                                            downloadedFile
                                                        )
                                                        val share = Intent(Intent.ACTION_SEND).apply {
                                                            type = "*/*"
                                                            putExtra(Intent.EXTRA_STREAM, uri)
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        context.startActivity(Intent.createChooser(share, "Share ${tx.fileName}"))
                                                    }.onFailure { onPostMessage("Share failed: ${it.message}") }
                                                }) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Share,
                                                        contentDescription = "Share downloaded file",
                                                        tint = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (!tx.errorMessage.isNullOrBlank()) {
                                    Text(
                                        text = tx.errorMessage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { if (isDone) 1f else progress },
                                    color = if (isFailed) MaterialTheme.colorScheme.error
                                    else if (isDone) extras.statusConnected
                                    else extras.statusSftp,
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

    inspectErrorTx?.let { errTx ->
        AlertDialog(
            onDismissRequest = { inspectErrorTx = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Transfer Error") },
            text = {
                Text(
                    text = "${errTx.fileName}\n\n${errTx.errorMessage ?: "Unknown transfer failure"}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMonoFamily
                )
            },
            confirmButton = {
                TextButton(onClick = { inspectErrorTx = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SftpChmodDialog(
    target: SftpFileItem,
    onApply: (octal: String, recursive: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var octal by remember(target.fullPath) {
        mutableStateOf((target.octalPermissions and 0xFFF).toString(8).padStart(4, '0').let {
            if (it.startsWith("0")) it.drop(1) else it
        })
    }
    var recursive by remember(target.fullPath) { mutableStateOf(false) }

    val fullPermInt = octal.padStart(4, '0').takeLast(4).toIntOrNull(8) ?: 0

    fun updateBit(bitMask: Int, enabled: Boolean) {
        val updated = if (enabled) (fullPermInt or bitMask) else (fullPermInt and bitMask.inv())
        val special = (updated shr 9) and 0x7
        val rwx = updated and 0x1FF
        octal = if (special > 0) {
            special.toString() + rwx.toString(8).padStart(3, '0')
        } else {
            rwx.toString(8).padStart(3, '0')
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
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
                                            checked = (fullPermInt and mask) != 0,
                                            onCheckedChange = { checked -> updateBit(mask, checked) }
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Special",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1.2f)
                            )
                            listOf(
                                "SUID" to (4 shl 9),
                                "SGID" to (2 shl 9),
                                "Sticky" to (1 shl 9)
                            ).forEach { (lbl, mask) ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(lbl, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp)
                                    Checkbox(
                                        checked = (fullPermInt and mask) != 0,
                                        onCheckedChange = { checked -> updateBit(mask, checked) }
                                    )
                                }
                            }
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("600", "644", "755", "777", "4755").forEach { preset ->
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
                    label = { Text("Octal Mode (e.g. 755 or 4755)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (target.isDirectory) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(checked = recursive, onCheckedChange = { recursive = it })
                        Text(
                            text = "Apply recursively to subfolders (-R)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(octal, recursive) },
                enabled = octal.length in 3..4
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SftpTextEditorDialog(
    title: String,
    subtitle: String,
    initialContent: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var content by remember(subtitle, initialContent) { mutableStateOf(initialContent) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val isDirty = content != initialContent

    Dialog(
        onDismissRequest = {
            if (isDirty) confirmDiscard = true else onDismiss()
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
                        if (isDirty) confirmDiscard = true else onDismiss()
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close file editor",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { onSave(content) },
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
            message = "Your edits to '$title' have not been saved.",
            confirmLabel = "Discard",
            onConfirm = onDismiss,
            onDismiss = { confirmDiscard = false }
        )
    }
}

@Composable
fun SftpCreateChooserDialog(
    paneLabel: String,
    onCreateFolder: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf<Int?>(null) } // 0 = folder, 1 = file
    var name by remember { mutableStateOf("") }
    val trimmed = name.trim()
    val invalid = trimmed.contains('/') || trimmed == "." || trimmed == ".."

    if (mode == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Create in $paneLabel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { mode = 0 },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Folder", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    Surface(
                        onClick = { mode = 1 },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("File", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        )
    } else {
        val isFolder = mode == 0
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(if (isFolder) "New Folder ($paneLabel)" else "New File ($paneLabel)") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isFolder) "Folder Name" else "File Name") },
                    isError = invalid,
                    supportingText = {
                        if (invalid) Text("Name cannot contain '/' or be '.' / '..'")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isFolder) onCreateFolder(trimmed) else onCreateFile(trimmed)
                        onDismiss()
                    },
                    enabled = trimmed.isNotEmpty() && !invalid
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun SftpDecompressConfirmDialog(
    fileName: String,
    command: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Extract Archive") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Run this extraction command on the remote host for '$fileName'?", style = MaterialTheme.typography.bodyMedium)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = command,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm()
                onDismiss()
            }) { Text("Extract") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SftpSudoPasswordDialog(
    hostLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pwd by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
        title = { Text("Sudo Authentication") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter sudo password for $hostLabel. Stored in session memory only until tab close.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("Sudo Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(pwd)
                    onDismiss()
                },
                enabled = pwd.isNotEmpty()
            ) { Text("Enable Sudo") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SftpPropertiesDialog(
    item: SftpFileItem,
    onDismiss: () -> Unit
) {
    val df = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("File Properties", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Name: ${item.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("Path: ${item.fullPath}", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall)
                Text(
                    "Type: ${when { item.isSymlink -> "Symlink"; item.isDirectory -> "Directory"; else -> "Regular File" }}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (!item.symlinkTarget.isNullOrBlank()) {
                    Text("Target: ${item.symlinkTarget}", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                Text("Size: ${formatByteCount(item.sizeBytes)} (${item.sizeBytes} bytes)", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Permissions: ${item.permissionsString} (${(item.octalPermissions and 0xFFF).toString(8).padStart(4, '0')})",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Owner UID / GID: ${item.uid} : ${item.gid}", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall)
                if (item.modifiedEpochSec > 0L) {
                    Text("Modified: ${df.format(Date(item.modifiedEpochSec * 1000L))}", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun SftpHostPickerDialog(
    sshHosts: List<HostEntity>,
    onSelectHost: (HostEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    AlertDialog(
        onDismissRequest = onDismiss,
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
                    modifier = Modifier.height(280.dp)
                ) {
                    items(sshHosts, key = { it.id }) { host ->
                        Card(
                            onClick = {
                                onSelectHost(host)
                                onDismiss()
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
                                        text = host.label.ifBlank { host.address },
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
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
