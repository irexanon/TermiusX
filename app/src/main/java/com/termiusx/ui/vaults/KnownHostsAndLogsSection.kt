package com.termiusx.ui.vaults

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.termiusx.R
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.KeychainEntity
import com.termiusx.data.local.KeychainEntryType
import com.termiusx.data.local.KnownHostEntity
import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.local.PortForwardType
import com.termiusx.data.local.SessionLogEntity
import com.termiusx.data.local.SnippetEntity
import com.termiusx.ssh.SshConfigParser
import com.termiusx.ssh.SshKeyAlgorithm
import com.termiusx.ssh.TunnelEngine
import com.termiusx.terminal.MultiHostExecStatus
import com.termiusx.terminal.TerminalTabState
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.ConfirmDestructiveDialog
import com.termiusx.ui.components.EmptyOrFilteredState
import com.termiusx.ui.components.StatusPillBadge
import com.termiusx.ui.components.expressiveGroupShape
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@Composable
fun KnownHostsSection(
    knownHosts: List<KnownHostEntity>,
    searchQuery: String,
    viewModel: TermiVaultViewModel
) {
    val df = remember { SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()) }
    val clipboard = LocalClipboardManager.current
    var confirmClearAll by remember { mutableStateOf(false) }
    var pendingRevoke by remember { mutableStateOf<KnownHostEntity?>(null) }

    val filtered = remember(knownHosts, searchQuery) {
        if (searchQuery.isBlank()) knownHosts
        else knownHosts.filter {
            it.hostAddress.contains(searchQuery, ignoreCase = true) ||
                it.keyType.contains(searchQuery, ignoreCase = true) ||
                it.fingerprintSha256.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (searchQuery.isBlank()) {
                    "${knownHosts.size} trusted server key${if (knownHosts.size == 1) "" else "s"}"
                } else {
                    "${filtered.size} of ${knownHosts.size} server key${if (knownHosts.size == 1) "" else "s"}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (knownHosts.isNotEmpty()) {
                TextButton(onClick = { confirmClearAll = true }) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (filtered.isEmpty()) {
            EmptyOrFilteredState(
                icon = if (searchQuery.isNotBlank()) Icons.Filled.SearchOff else Icons.Filled.Fingerprint,
                title = if (searchQuery.isNotBlank()) "No Matching Trusted Hosts" else "No Trusted Hosts",
                subtitle = if (searchQuery.isNotBlank()) "Try a different host address, key type, or clear your search."
                else "Server fingerprints you trust when connecting are listed here.",
                actionLabel = if (searchQuery.isNotBlank()) "Clear Search" else null,
                onAction = if (searchQuery.isNotBlank()) ({ viewModel.updateSearchQuery("") }) else null
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { idx, kh ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = expressiveGroupShape(idx, filtered.size)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${kh.hostAddress}:${kh.port}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "${kh.keyType} • Trusted ${df.format(Date(kh.trustedAt))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    kh.fingerprintSha256,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(kh.fingerprintSha256))
                                viewModel.postMessage("Fingerprint copied")
                            }) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = "Copy fingerprint for ${kh.hostAddress}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(onClick = { pendingRevoke = kh }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Revoke ${kh.hostAddress}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        ConfirmDestructiveDialog(
            title = "Clear All Trusted Hosts?",
            message = "You will be prompted to verify server fingerprints again on your next SSH connection.",
            confirmLabel = "Clear All",
            onConfirm = { viewModel.clearKnownHosts() },
            onDismiss = { confirmClearAll = false }
        )
    }

    pendingRevoke?.let { kh ->
        ConfirmDestructiveDialog(
            title = "Revoke Host Key?",
            message = "Remove the trusted fingerprint for ${kh.hostAddress}:${kh.port}?",
            confirmLabel = "Revoke",
            onConfirm = { viewModel.deleteKnownHost(kh) },
            onDismiss = { pendingRevoke = null }
        )
    }
}

@Composable
fun SessionLogsSection(
    logs: List<SessionLogEntity>,
    searchQuery: String,
    viewModel: TermiVaultViewModel
) {
    val df = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val extras = TermiVaultThemeExtras
    var viewedLog by remember { mutableStateOf<SessionLogEntity?>(null) }
    var confirmClearLogs by remember { mutableStateOf(false) }
    var pendingDeleteLog by remember { mutableStateOf<SessionLogEntity?>(null) }

    val filtered = remember(logs, searchQuery) {
        if (searchQuery.isBlank()) logs
        else logs.filter {
            it.hostLabel.contains(searchQuery, ignoreCase = true) ||
                it.transcript.contains(searchQuery, ignoreCase = true) ||
                it.note.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (searchQuery.isBlank()) {
                    "${logs.size} recorded log${if (logs.size == 1) "" else "s"}"
                } else {
                    "${filtered.size} of ${logs.size} log${if (logs.size == 1) "" else "s"}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (logs.isNotEmpty()) {
                TextButton(onClick = { confirmClearLogs = true }) {
                    Text("Clear Logs", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (filtered.isEmpty()) {
            EmptyOrFilteredState(
                icon = if (searchQuery.isNotBlank()) Icons.Filled.SearchOff else Icons.Filled.Description,
                title = if (searchQuery.isNotBlank()) "No matching logs" else "No Session Logs",
                subtitle = if (searchQuery.isNotBlank()) "Try a different keyword or clear your search filter."
                else "Terminal sessions with log recording enabled save transcripts here when closed.",
                actionLabel = if (searchQuery.isNotBlank()) "Clear Search" else null,
                onAction = if (searchQuery.isNotBlank()) ({ viewModel.updateSearchQuery("") }) else null
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { idx, log ->
                    Surface(
                        onClick = { viewedLog = log },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = expressiveGroupShape(idx, filtered.size)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    log.hostLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "${log.protocol} • ${df.format(Date(log.startedAt))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (log.note.isNotBlank()) {
                                    Text(
                                        log.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = {
                                viewModel.updateSessionLog(log.copy(isBookmarked = !log.isBookmarked))
                            }) {
                                Icon(
                                    imageVector = if (log.isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = if (log.isBookmarked) "Remove bookmark" else "Bookmark log",
                                    tint = if (log.isBookmarked) extras.statusLocal else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { pendingDeleteLog = log }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete log for ${log.hostLabel}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    viewedLog?.let { log ->
        var note by remember(log.id) { mutableStateOf(log.note) }
        AlertDialog(
            onDismissRequest = { viewedLog = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${log.hostLabel} Log",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        runCatching {
                            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                            val file = File(dir, "session_log_${log.id}.txt")
                            file.writeText(log.transcript.ifBlank { "(Empty transcript)" })
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "${log.hostLabel} Session Log")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Session Log"))
                        }.onFailure { err ->
                            viewModel.postMessage("Share failed: ${err.message}")
                        }
                    }) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = "Share transcript as text file",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(log.transcript))
                        viewModel.postMessage("Log copied to clipboard")
                    }) {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = "Copy transcript",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Session Note") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(240.dp)
                    ) {
                        Text(
                            text = log.transcript.ifBlank { "(Empty transcript)" },
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.verticalScroll(rememberScrollState()).padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateSessionLog(log.copy(note = note))
                        viewedLog = null
                    },
                    shape = CircleShape
                ) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewedLog = null }) { Text("Close") }
            }
        )
    }

    if (confirmClearLogs) {
        ConfirmDestructiveDialog(
            title = "Clear All Logs?",
            message = "Delete all recorded session transcripts permanently?",
            confirmLabel = "Clear All",
            onConfirm = { viewModel.clearSessionLogs() },
            onDismiss = { confirmClearLogs = false }
        )
    }

    pendingDeleteLog?.let { log ->
        ConfirmDestructiveDialog(
            title = "Delete Session Log?",
            message = "Delete the recorded transcript for '${log.hostLabel}'?",
            onConfirm = { viewModel.deleteSessionLog(log) },
            onDismiss = { pendingDeleteLog = null }
        )
    }
}
