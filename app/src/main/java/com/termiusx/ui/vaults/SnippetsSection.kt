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
fun SnippetsSection(
    snippets: List<SnippetEntity>,
    hosts: List<HostEntity>,
    activeTabs: List<TerminalTabState>,
    searchQuery: String,
    viewModel: TermiVaultViewModel,
    onNavigateToTerminal: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var editingSnippet by remember { mutableStateOf<SnippetEntity?>(null) }
    var showNewDialog by remember { mutableStateOf(false) }
    var broadcastSnippet by remember { mutableStateOf<SnippetEntity?>(null) }
    var multiHostSnippet by remember { mutableStateOf<SnippetEntity?>(null) }
    var pendingDeleteSnippet by remember { mutableStateOf<SnippetEntity?>(null) }
    val sshHosts = remember(hosts) { hosts.filter { it.protocol != ConnectionProtocol.TELNET.name && it.protocol != ConnectionProtocol.LOCAL.name } }

    val filtered = remember(snippets, searchQuery) {
        if (searchQuery.isBlank()) snippets
        else snippets.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.command.contains(searchQuery, ignoreCase = true) ||
                it.packageTag.contains(searchQuery, ignoreCase = true)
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
                "${snippets.size} saved snippet${if (snippets.size == 1) "" else "s"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { showNewDialog = true },
                shape = CircleShape,
                modifier = Modifier.testTag("btn_new_snippet")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Snippet", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (filtered.isEmpty()) {
            EmptyOrFilteredState(
                icon = if (searchQuery.isNotBlank()) Icons.Filled.SearchOff else Icons.Filled.Code,
                title = if (searchQuery.isNotBlank()) "No matching snippets" else "No Snippets Yet",
                subtitle = if (searchQuery.isNotBlank()) "Try a different keyword or clear the search filter."
                else "Save reusable shell commands or scripts with {{variables}} and run them across multiple servers in parallel.",
                actionLabel = if (searchQuery.isNotBlank()) "Clear Search" else "Create Snippet",
                onAction = {
                    if (searchQuery.isNotBlank()) viewModel.updateSearchQuery("")
                    else showNewDialog = true
                }
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { idx, snip ->
                    var menuOpen by remember(snip.id) { mutableStateOf(false) }
                    Surface(
                        onClick = { editingSnippet = snip },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = expressiveGroupShape(idx, filtered.size)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, end = 6.dp, bottom = 14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        snip.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        snip.packageTag,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (sshHosts.isNotEmpty()) {
                                        IconButton(onClick = {
                                            viewModel.sessionManager.clearMultiHostResults()
                                            multiHostSnippet = snip
                                        }) {
                                            Icon(
                                                Icons.Filled.RocketLaunch,
                                                contentDescription = "Run ${snip.title} across saved hosts",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                    if (activeTabs.isNotEmpty()) {
                                        IconButton(onClick = { broadcastSnippet = snip }) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Broadcast ${snip.title} to open sessions",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                    Box {
                                        IconButton(onClick = { menuOpen = true }) {
                                            Icon(
                                                Icons.Filled.MoreVert,
                                                contentDescription = "Actions for ${snip.title}",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuOpen,
                                            onDismissRequest = { menuOpen = false },
                                            shape = RoundedCornerShape(18.dp),
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ) {
                                            if (sshHosts.isNotEmpty()) {
                                                DropdownMenuItem(
                                                    text = { Text("Run on Multiple Hosts") },
                                                    leadingIcon = { Icon(Icons.Filled.RocketLaunch, contentDescription = null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        viewModel.sessionManager.clearMultiHostResults()
                                                        multiHostSnippet = snip
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Copy Command") },
                                                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                                onClick = {
                                                    menuOpen = false
                                                    clipboard.setText(AnnotatedString(snip.command))
                                                    viewModel.postMessage("Snippet command copied")
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Edit") },
                                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                                onClick = { menuOpen = false; editingSnippet = snip }
                                            )
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            DropdownMenuItem(
                                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                onClick = { menuOpen = false; pendingDeleteSnippet = snip }
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.padding(end = 8.dp)
                            ) {
                                Text(
                                    snip.command,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog || editingSnippet != null) {
        SnippetEditorDialog(
            initial = editingSnippet,
            onDismiss = { showNewDialog = false; editingSnippet = null },
            onSave = {
                viewModel.saveSnippet(it)
                showNewDialog = false
                editingSnippet = null
            }
        )
    }

    broadcastSnippet?.let { snip ->
        BroadcastSnippetDialog(
            snippet = snip,
            tabs = activeTabs,
            onDismiss = { broadcastSnippet = null },
            onExecute = { tabIds, resolvedCommand ->
                val payload = if (snip.runImmediately) "${resolvedCommand.trimEnd()}\r" else resolvedCommand
                viewModel.sessionManager.broadcastToTerminals(tabIds, payload)
                broadcastSnippet = null
                onNavigateToTerminal()
            }
        )
    }

    multiHostSnippet?.let { snip ->
        MultiHostSnippetRunnerDialog(
            snippet = snip,
            hosts = sshHosts,
            viewModel = viewModel,
            onDismiss = { multiHostSnippet = null }
        )
    }

    pendingDeleteSnippet?.let { snip ->
        ConfirmDestructiveDialog(
            title = "Delete Snippet?",
            message = "Delete '${snip.title}' permanently?",
            onConfirm = { viewModel.deleteSnippet(snip) },
            onDismiss = { pendingDeleteSnippet = null }
        )
    }
}

@Composable
private fun SnippetEditorDialog(
    initial: SnippetEntity?,
    onDismiss: () -> Unit,
    onSave: (SnippetEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var packageTag by remember { mutableStateOf(initial?.packageTag ?: "General") }
    var command by remember { mutableStateOf(initial?.command ?: "") }
    var runImmediately by remember { mutableStateOf(initial?.runImmediately ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                if (initial == null) "New Snippet" else "Edit Snippet",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = packageTag,
                    onValueChange = { packageTag = it },
                    label = { Text("Package / Tag") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    label = { Text("Command / Script *") },
                    supportingText = { Text("Tip: use {{variable}} placeholders to prompt before running.") },
                    textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { runImmediately = !runImmediately }
                ) {
                    Checkbox(checked = runImmediately, onCheckedChange = { runImmediately = it })
                    Text("Send Enter immediately on tap", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: SnippetEntity(title = "", command = "")).copy(
                            title = title.trim(),
                            packageTag = packageTag.trim().ifBlank { "General" },
                            command = command,
                            runImmediately = runImmediately
                        )
                    )
                },
                enabled = title.isNotBlank() && command.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun BroadcastSnippetDialog(
    snippet: SnippetEntity,
    tabs: List<TerminalTabState>,
    onDismiss: () -> Unit,
    onExecute: (List<String>, String) -> Unit
) {
    var selectedIds by remember(tabs) { mutableStateOf(tabs.map { it.id }.toSet()) }
    val variables = remember(snippet.command) { SshConfigParser.extractSnippetVariables(snippet.command) }
    val varValues = remember(snippet.id) { mutableStateMapOf<String, String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Run / Broadcast Snippet", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (variables.isNotEmpty()) {
                    Text(
                        "Variables",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    variables.forEach { name ->
                        OutlinedTextField(
                            value = varValues[name] ?: "",
                            onValueChange = { varValues[name] = it },
                            label = { Text(name) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Text(
                    "Select target active sessions for '${snippet.title}':",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                tabs.forEach { tab ->
                    val checked = tab.id in selectedIds
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                selectedIds = if (checked) selectedIds - tab.id else selectedIds + tab.id
                            }
                            .padding(vertical = 2.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedIds = if (isChecked) selectedIds + tab.id else selectedIds - tab.id
                            }
                        )
                        Column {
                            Text(tab.title, style = MaterialTheme.typography.titleMedium)
                            Text(tab.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolved = SshConfigParser.interpolateSnippetVariables(snippet.command, varValues)
                    onExecute(selectedIds.toList(), resolved)
                },
                enabled = selectedIds.isNotEmpty()
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Run (${selectedIds.size})")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MultiHostSnippetRunnerDialog(
    snippet: SnippetEntity,
    hosts: List<HostEntity>,
    viewModel: TermiVaultViewModel,
    onDismiss: () -> Unit
) {
    val results by viewModel.sessionManager.multiHostResults.collectAsStateWithLifecycle()
    val isRunning by viewModel.sessionManager.isRunningMultiHost.collectAsStateWithLifecycle()
    val extras = TermiVaultThemeExtras
    var selectedHostIds by remember(hosts) { mutableStateOf(hosts.map { it.id }.toSet()) }
    val variables = remember(snippet.command) { SshConfigParser.extractSnippetVariables(snippet.command) }
    val varValues = remember(snippet.id) { mutableStateMapOf<String, String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Run '${snippet.title}' on Hosts",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (variables.isNotEmpty()) {
                    Text("Fill Variables", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    variables.forEach { name ->
                        OutlinedTextField(
                            value = varValues[name] ?: "",
                            onValueChange = { varValues[name] = it },
                            label = { Text(name) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (results.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Select SSH Hosts (${selectedHostIds.size}/${hosts.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = {
                            selectedHostIds = if (selectedHostIds.size == hosts.size) emptySet()
                            else hosts.map { it.id }.toSet()
                        }) {
                            Text(if (selectedHostIds.size == hosts.size) "Clear" else "Select All")
                        }
                    }
                    hosts.forEach { host ->
                        val checked = host.id in selectedHostIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedHostIds = if (checked) selectedHostIds - host.id else selectedHostIds + host.id
                                }
                                .padding(vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedHostIds = if (isChecked) selectedHostIds + host.id else selectedHostIds - host.id
                                }
                            )
                            Column {
                                Text(host.label.ifBlank { host.address }, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${host.username.ifBlank { "root" }}@${host.address}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        "Execution Results",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    results.forEach { res ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        res.hostLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    when (res.status) {
                                        MultiHostExecStatus.RUNNING -> CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        MultiHostExecStatus.SUCCESS -> StatusPillBadge(
                                            label = "EXIT ${res.exitCode ?: 0}",
                                            containerColor = extras.statusConnected.copy(alpha = 0.2f),
                                            contentColor = extras.statusConnected
                                        )
                                        MultiHostExecStatus.FAILED -> StatusPillBadge(
                                            label = res.exitCode?.let { "EXIT $it" } ?: "ERROR",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                                if (res.stdout.isNotBlank()) {
                                    Text(
                                        res.stdout.trim(),
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 8,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val errOut = res.errorMessage ?: res.stderr.takeIf { it.isNotBlank() }
                                if (!errOut.isNullOrBlank()) {
                                    Text(
                                        errOut.trim(),
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 6,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (results.isEmpty()) {
                Button(
                    onClick = {
                        val targets = hosts.filter { it.id in selectedHostIds }
                        val resolved = SshConfigParser.interpolateSnippetVariables(snippet.command, varValues)
                        viewModel.runSnippetOnHosts(targets, resolved)
                    },
                    enabled = selectedHostIds.isNotEmpty() && !isRunning,
                    shape = CircleShape
                ) {
                    Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Execute (${selectedHostIds.size})")
                }
            } else {
                Button(
                    onClick = { viewModel.sessionManager.clearMultiHostResults() },
                    enabled = !isRunning,
                    shape = CircleShape
                ) { Text("Run Again") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
