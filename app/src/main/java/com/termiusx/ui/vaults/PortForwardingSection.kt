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
fun PortForwardingSection(
    rules: List<PortForwardEntity>,
    hosts: List<HostEntity>,
    activeTunnels: Map<Long, Boolean>,
    searchQuery: String,
    viewModel: TermiVaultViewModel
) {
    val extras = TermiVaultThemeExtras
    var showWizard by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<PortForwardEntity?>(null) }
    var pendingDeleteRule by remember { mutableStateOf<PortForwardEntity?>(null) }
    val sshHosts = remember(hosts) {
        hosts.filter { it.protocol != ConnectionProtocol.TELNET.name }
    }
    val filteredRules = remember(rules, hosts, searchQuery) {
        if (searchQuery.isBlank()) rules
        else rules.filter { rule ->
            val hostLabel = hosts.firstOrNull { it.id == rule.hostId }?.label.orEmpty()
            rule.label.contains(searchQuery, ignoreCase = true) ||
                rule.bindHost.contains(searchQuery, ignoreCase = true) ||
                rule.targetHost.contains(searchQuery, ignoreCase = true) ||
                hostLabel.contains(searchQuery, ignoreCase = true)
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
            val activeCount = activeTunnels.count { it.value }
            Text(
                "$activeCount active tunnel${if (activeCount == 1) "" else "s"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { showWizard = true },
                shape = CircleShape,
                modifier = Modifier.testTag("btn_new_port_forward")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Tunnel", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (filteredRules.isEmpty()) {
            EmptyOrFilteredState(
                icon = if (searchQuery.isNotBlank()) Icons.Filled.SearchOff else Icons.Filled.Router,
                title = if (searchQuery.isNotBlank()) "No Matching Tunnels" else "No Port Forwarding Rules",
                subtitle = if (searchQuery.isNotBlank()) "Try a different keyword or clear the search filter."
                else "Create Local (-L), Remote (-R), or Dynamic SOCKS5 (-D) tunnels over your SSH hosts.",
                actionLabel = if (searchQuery.isNotBlank()) "Clear Search" else "Launch Tunnel Wizard",
                onAction = {
                    if (searchQuery.isNotBlank()) viewModel.updateSearchQuery("")
                    else showWizard = true
                }
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                itemsIndexed(filteredRules, key = { _, it -> it.id }) { idx, rule ->
                    val isActive = activeTunnels[rule.id] == true
                    val parentHost = hosts.firstOrNull { it.id == rule.hostId }
                    val type = runCatching { PortForwardType.valueOf(rule.type) }.getOrDefault(PortForwardType.LOCAL)
                    Surface(
                        onClick = { editingRule = rule },
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = expressiveGroupShape(idx, filteredRules.size)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) extras.statusConnected else MaterialTheme.colorScheme.outline)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        rule.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    StatusPillBadge(
                                        label = type.flag,
                                        containerColor = extras.statusTunnel.copy(alpha = 0.18f),
                                        contentColor = extras.statusTunnel
                                    )
                                    if (rule.autoStart) {
                                        StatusPillBadge(
                                            label = "AUTO",
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    if (type == PortForwardType.DYNAMIC && !TunnelEngine.isLoopbackBindHost(rule.bindHost)) {
                                        StatusPillBadge(
                                            label = stringResource(R.string.tunnel_socks5_lan_badge),
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                                val mappingText = if (type == PortForwardType.DYNAMIC) {
                                    "SOCKS5 ${rule.bindHost}:${rule.bindPort} via ${parentHost?.label ?: "Host"}"
                                } else {
                                    "${rule.bindHost}:${rule.bindPort} → ${rule.targetHost}:${rule.targetPort} via ${parentHost?.label ?: "Host"}"
                                }
                                Text(
                                    mappingText,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Switch(
                                checked = isActive,
                                onCheckedChange = { viewModel.toggleTunnel(rule) }
                            )
                            IconButton(onClick = { pendingDeleteRule = rule }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete ${rule.label}",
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

    if (showWizard || editingRule != null) {
        PortForwardWizardDialog(
            initial = editingRule,
            hosts = sshHosts,
            onDismiss = { showWizard = false; editingRule = null },
            onSave = { rule ->
                viewModel.savePortForward(rule)
                showWizard = false
                editingRule = null
            }
        )
    }

    pendingDeleteRule?.let { rule ->
        ConfirmDestructiveDialog(
            title = "Delete Tunnel?",
            message = "Stop and delete '${rule.label}'?",
            confirmLabel = "Delete Tunnel",
            onConfirm = { viewModel.deletePortForward(rule) },
            onDismiss = { pendingDeleteRule = null }
        )
    }
}

@Composable
private fun PortForwardWizardDialog(
    initial: PortForwardEntity?,
    hosts: List<HostEntity>,
    onDismiss: () -> Unit,
    onSave: (PortForwardEntity) -> Unit
) {
    var step by remember { mutableIntStateOf(if (initial == null) 1 else 3) }
    var type by remember {
        mutableStateOf(
            runCatching { PortForwardType.valueOf(initial?.type ?: "LOCAL") }
                .getOrDefault(PortForwardType.LOCAL)
        )
    }
    var selectedHostId by remember { mutableStateOf(initial?.hostId ?: hosts.firstOrNull()?.id) }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var bindHost by remember { mutableStateOf(initial?.bindHost ?: "127.0.0.1") }
    var bindPort by remember { mutableStateOf((initial?.bindPort ?: 8080).toString()) }
    var targetHost by remember { mutableStateOf(initial?.targetHost ?: "127.0.0.1") }
    var targetPort by remember { mutableStateOf((initial?.targetPort ?: 80).toString()) }
    var autoStart by remember { mutableStateOf(initial?.autoStart ?: false) }

    val parsedBindPort = bindPort.toIntOrNull()
    val bindPortValid = parsedBindPort != null && parsedBindPort in 1..65535
    val parsedTargetPort = targetPort.toIntOrNull()
    val targetPortValid = type == PortForwardType.DYNAMIC || (parsedTargetPort != null && parsedTargetPort in 1..65535)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (initial == null) "Port Forwarding Wizard ($step/3)" else "Edit Tunnel Rule",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (initial == null) {
                    LinearProgressIndicator(
                        progress = { step / 3f },
                        modifier = Modifier.fillMaxWidth().clip(CircleShape)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (step) {
                    1 -> {
                        Text(
                            "Step 1: Choose Tunnel Direction",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        PortForwardType.entries.forEach { pt ->
                            Card(
                                onClick = { type = pt },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (type == pt) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainer
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (type == pt) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(
                                        "${pt.label} (${pt.flag})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (type == pt) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    val desc = when (pt) {
                                        PortForwardType.LOCAL -> "Forward a local Android port to a service behind the SSH server."
                                        PortForwardType.REMOTE -> "Expose a local port on the remote SSH server."
                                        PortForwardType.DYNAMIC -> "Start a local SOCKS5 proxy routed through the SSH server."
                                    }
                                    Text(
                                        desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (type == pt) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    2 -> {
                        Text(
                            "Step 2: Select Parent SSH Host",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (hosts.isEmpty()) {
                            Text(
                                "Create an SSH host in Hosts first.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            NullableDropdownPicker(
                                label = "SSH Host",
                                selectedLabel = hosts.firstOrNull { it.id == selectedHostId }?.label ?: "Select host",
                                items = hosts.map { it.id to "${it.label} (${it.address})" },
                                noneLabel = "None",
                                onSelect = { selectedHostId = it }
                            )
                        }
                    }
                    else -> {
                        if (initial != null) {
                            Text(
                                "Direction & Host",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PortForwardType.entries.forEach { pt ->
                                    FilterChip(
                                        selected = type == pt,
                                        onClick = { type = pt },
                                        shape = CircleShape,
                                        border = null,
                                        label = { Text(pt.flag) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    )
                                }
                            }
                            if (hosts.isNotEmpty()) {
                                NullableDropdownPicker(
                                    label = "SSH Host",
                                    selectedLabel = hosts.firstOrNull { it.id == selectedHostId }?.label ?: "Select host",
                                    items = hosts.map { it.id to "${it.label} (${it.address})" },
                                    noneLabel = "None",
                                    onSelect = { selectedHostId = it }
                                )
                            }
                        }
                        Text(
                            "Port Mapping",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text("Tunnel Label (e.g. Postgres Prod)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = bindHost,
                                onValueChange = { bindHost = it },
                                label = { Text("Bind Address") },
                                singleLine = true,
                                modifier = Modifier.weight(1.5f)
                            )
                            OutlinedTextField(
                                value = bindPort,
                                onValueChange = { bindPort = it.filter(Char::isDigit).take(5) },
                                label = { Text("Port") },
                                isError = bindPort.isNotEmpty() && !bindPortValid,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (type == PortForwardType.DYNAMIC && !TunnelEngine.isLoopbackBindHost(bindHost)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("socks5_lan_warning_banner")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Warning,
                                            contentDescription = stringResource(R.string.tunnel_socks5_lan_warning_title),
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.tunnel_socks5_lan_warning_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Text(
                                        text = stringResource(
                                            R.string.tunnel_socks5_lan_warning_body,
                                            bindHost.trim()
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    TextButton(
                                        onClick = { bindHost = "127.0.0.1" },
                                        modifier = Modifier
                                            .align(Alignment.End)
                                            .testTag("socks5_use_loopback_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.tunnel_socks5_use_loopback),
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                        if (type != PortForwardType.DYNAMIC) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = targetHost,
                                    onValueChange = { targetHost = it },
                                    label = { Text("Target Host") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.5f)
                                )
                                OutlinedTextField(
                                    value = targetPort,
                                    onValueChange = { targetPort = it.filter(Char::isDigit).take(5) },
                                    label = { Text("Port") },
                                    isError = targetPort.isNotEmpty() && !targetPortValid,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { autoStart = !autoStart }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Start on Connect", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Automatically start this tunnel when its parent host connects",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = autoStart, onCheckedChange = { autoStart = it })
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step < 3) {
                Button(
                    onClick = { step++ },
                    enabled = step != 2 || selectedHostId != null
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = {
                        val hId = selectedHostId ?: return@Button
                        val bPort = parsedBindPort ?: 8080
                        val tPort = parsedTargetPort ?: 80
                        onSave(
                            (initial ?: PortForwardEntity(
                                label = "",
                                type = type.name,
                                bindHost = "127.0.0.1",
                                bindPort = bPort,
                                targetHost = "127.0.0.1",
                                targetPort = tPort,
                                hostId = hId
                            )).copy(
                                label = label.trim().ifBlank { "${type.label} :$bPort" },
                                type = type.name,
                                bindHost = bindHost.trim().ifBlank { "127.0.0.1" },
                                bindPort = bPort,
                                targetHost = targetHost.trim().ifBlank { "127.0.0.1" },
                                targetPort = tPort,
                                hostId = hId,
                                autoStart = autoStart
                            )
                        )
                    },
                    enabled = selectedHostId != null && bindPortValid && targetPortValid
                ) {
                    Text(if (initial == null) "Create Tunnel" else "Save Changes")
                }
            }
        },
        dismissButton = {
            if (step > 1 && initial == null) {
                TextButton(onClick = { step-- }) { Text("Back") }
            } else {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
