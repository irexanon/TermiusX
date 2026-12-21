package com.termiusx.ui.vaults

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.local.KeychainEntity
import com.termiusx.data.local.ProxyType
import com.termiusx.data.local.SnippetEntity
import com.termiusx.ui.theme.HostIconStyle
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.TerminalThemes

private fun ProxyType.displayLabel(): String = when (this) {
    ProxyType.NONE -> "None"
    ProxyType.HTTP -> "HTTP"
    ProxyType.SOCKS5 -> "SOCKS5"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostEditorSheet(
    initialHost: HostEntity?,
    groups: List<HostGroupEntity>,
    hosts: List<HostEntity>,
    keychain: List<KeychainEntity>,
    snippets: List<SnippetEntity>,
    onDismiss: () -> Unit,
    onSave: (HostEntity, rawPassword: String?, rawProxyPassword: String?) -> Unit,
    onDelete: ((HostEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = TermiVaultThemeExtras

    var label by remember { mutableStateOf(initialHost?.label ?: "") }
    var address by remember { mutableStateOf(initialHost?.address ?: "") }
    var portText by remember { mutableStateOf(initialHost?.port?.toString() ?: "") }
    var protocol by remember {
        mutableStateOf(
            runCatching { ConnectionProtocol.valueOf(initialHost?.protocol ?: "SSH") }
                .getOrDefault(ConnectionProtocol.SSH)
        )
    }
    var username by remember { mutableStateOf(initialHost?.username ?: "") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var clearPassword by remember { mutableStateOf(false) }
    var selectedKeychainId by remember { mutableStateOf(initialHost?.keychainId) }
    var selectedGroupId by remember { mutableStateOf(initialHost?.groupId) }
    var selectedJumpHostId by remember { mutableStateOf(initialHost?.jumpHostId) }
    var proxyType by remember {
        mutableStateOf(
            runCatching { ProxyType.valueOf(initialHost?.proxyType ?: "NONE") }
                .getOrDefault(ProxyType.NONE)
        )
    }
    var proxyHost by remember { mutableStateOf(initialHost?.proxyHost ?: "") }
    var proxyPortText by remember { mutableStateOf((initialHost?.proxyPort ?: 1080).toString()) }
    var proxyUsername by remember { mutableStateOf(initialHost?.proxyUsername ?: "") }
    var proxyPassword by remember { mutableStateOf("") }
    var showProxyPassword by remember { mutableStateOf(false) }
    var envVars by remember { mutableStateOf(initialHost?.envVars ?: "") }
    var startupSnippetId by remember { mutableStateOf(initialHost?.startupSnippetId) }
    var themeId by remember { mutableStateOf(initialHost?.themeId ?: "") }
    var useCustomFontSize by remember { mutableStateOf(initialHost?.fontSizeSp != null) }
    var customFontSizeSp by remember { mutableStateOf(initialHost?.fontSizeSp ?: 13f) }
    var customColorHex by remember { mutableStateOf(initialHost?.customColorHex ?: "") }
    var keepAliveText by remember { mutableStateOf((initialHost?.keepAliveSeconds ?: 30).toString()) }
    var connectTimeoutText by remember { mutableStateOf((initialHost?.connectTimeoutSec ?: 15).toString()) }
    var agentForwarding by remember { mutableStateOf(initialHost?.agentForwarding ?: false) }
    var compressionEnabled by remember { mutableStateOf(initialHost?.compressionEnabled ?: false) }
    var legacyAlgorithms by remember { mutableStateOf(initialHost?.legacyAlgorithms ?: false) }
    var tags by remember { mutableStateOf(initialHost?.tags ?: "") }
    var notes by remember { mutableStateOf(initialHost?.notes ?: "") }
    var osIcon by remember { mutableStateOf(initialHost?.osIcon ?: "linux") }

    // Collapsible sections — expanded automatically when editing a host that uses those options
    val hasRoutingConfigured = initialHost != null && (
        initialHost.groupId != null ||
            initialHost.jumpHostId != null ||
            initialHost.proxyType != ProxyType.NONE.name
        )
    val hasAutomationConfigured = initialHost != null && (
        initialHost.startupSnippetId != null ||
            initialHost.envVars.isNotBlank() ||
            initialHost.themeId.isNotBlank() ||
            initialHost.agentForwarding ||
            initialHost.tags.isNotBlank() ||
            initialHost.notes.isNotBlank()
        )
    var routingExpanded by remember { mutableStateOf(hasRoutingConfigured) }
    var automationExpanded by remember { mutableStateOf(hasAutomationConfigured) }

    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }
    val parsedPort = portText.toIntOrNull()
    val portInvalid = portText.isNotEmpty() && (parsedPort == null || parsedPort !in 1..65535)
    val parsedProxyPort = proxyPortText.toIntOrNull()
    val proxyPortInvalid = proxyType != ProxyType.NONE &&
        proxyPortText.isNotEmpty() &&
        (parsedProxyPort == null || parsedProxyPort !in 1..65535)
    val canSave = address.isNotBlank() && !portInvalid && !proxyPortInvalid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialHost == null) "New Host" else "Edit Host",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row {
                    if (initialHost != null && onDelete != null) {
                        IconButton(onClick = { onDelete(initialHost); onDismiss() }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete host",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close editor",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Label (e.g. Production API)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("host_label_input")
            )

            // Server Badge Picker with clear labels & guaranteed 48dp touch height
            Text(
                "Server Badge",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HostIconStyle.entries.forEach { badge ->
                    val selected = osIcon == badge.id
                    val tint = badge.tintFor(extras.isDark)
                    Surface(
                        onClick = { osIcon = badge.id },
                        color = if (selected) badge.containerFor(extras.isDark) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        border = if (selected) BorderStroke(1.5.dp, tint) else null,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = badge.icon,
                                contentDescription = "${badge.label} badge${if (selected) ", selected" else ""}",
                                tint = tint,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = badge.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) tint else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Optional Custom Accent Color Swatches
            Text(
                "Accent Color",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val colorSwatches = listOf(
                "" to "Auto",
                "#00E5B8" to "Mint",
                "#3B82F6" to "Cobalt",
                "#8B5CF6" to "Violet",
                "#EC4899" to "Rose",
                "#F97316" to "Amber",
                "#22C55E" to "Emerald",
                "#EF4444" to "Crimson"
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                colorSwatches.forEach { (hex, name) ->
                    val selected = customColorHex.equals(hex, ignoreCase = true)
                    val swatchColor = if (hex.isEmpty()) MaterialTheme.colorScheme.surfaceContainerHighest
                    else Color(android.graphics.Color.parseColor(hex))
                    Surface(
                        onClick = { customColorHex = hex },
                        color = swatchColor,
                        shape = CircleShape,
                        border = if (selected) BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface) else null,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (hex.isEmpty()) {
                                Text("Auto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                            } else if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = "$name selected", tint = Color(0xFF0A0F14), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Protocol chips
            Text(
                "Protocol",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConnectionProtocol.entries.forEach { p ->
                    FilterChip(
                        selected = protocol == p,
                        onClick = { protocol = p },
                        shape = CircleShape,
                        border = null,
                        label = { Text(p.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("IP or Hostname *") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.weight(2.2f).testTag("host_address_input")
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                    label = {
                        val inheritedPort = selectedGroup?.defaultPort ?: protocol.defaultPort
                        Text("Port ($inheritedPort)")
                    },
                    isError = portInvalid,
                    supportingText = if (portInvalid) {
                        { Text("1–65535") }
                    } else null,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.weight(1.1f).testTag("host_port_input")
                )
            }

            if (protocol == ConnectionProtocol.SSH || protocol == ConnectionProtocol.RESILIENT_SSH) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = {
                        val hint = selectedGroup?.defaultUsername?.takeIf { it.isNotBlank() } ?: "root"
                        Text("Username (default: $hint)")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("host_username_input")
                )

                NullableDropdownPicker(
                    label = "SSH Key / Credential (Keychain)",
                    selectedLabel = keychain.firstOrNull { it.id == selectedKeychainId }?.let {
                        "${it.label} (${it.algorithm})"
                    } ?: selectedGroup?.defaultKeychainId?.let { gKid ->
                        keychain.firstOrNull { it.id == gKid }?.let { "Inherited: ${it.label}" }
                    } ?: "None (use password)",
                    items = keychain.map { it.id to "${it.label} (${it.algorithm})" },
                    noneLabel = "None / Inherit",
                    onSelect = { selectedKeychainId = it }
                )

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; clearPassword = false },
                        label = {
                            Text(
                                when {
                                    clearPassword -> "Password will be cleared"
                                    initialHost?.encryptedPassword?.isNotEmpty() == true -> "Password (saved — leave blank to keep)"
                                    else -> "Password (optional)"
                                }
                            )
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("host_password_input")
                    )
                    if (initialHost?.encryptedPassword?.isNotEmpty() == true && !clearPassword && password.isEmpty()) {
                        TextButton(
                            onClick = { clearPassword = true },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Clear saved password", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Collapsible: Organization & Routing
            CollapsibleFormSection(
                title = "Organization & Routing",
                summary = buildString {
                    val parts = mutableListOf<String>()
                    groups.firstOrNull { it.id == selectedGroupId }?.let { parts.add(it.name) }
                    hosts.firstOrNull { it.id == selectedJumpHostId }?.let { parts.add("Via ${it.label}") }
                    if (proxyType != ProxyType.NONE) parts.add("${proxyType.displayLabel()} proxy")
                    append(if (parts.isEmpty()) "Group, jump host & proxy" else parts.joinToString(" · "))
                },
                expanded = routingExpanded,
                onToggle = { routingExpanded = !routingExpanded }
            ) {
                NullableDropdownPicker(
                    label = "Parent Group (inherits defaults)",
                    selectedLabel = groups.firstOrNull { it.id == selectedGroupId }?.name ?: "No Group",
                    items = groups.map { it.id to it.name },
                    noneLabel = "No Group",
                    onSelect = { selectedGroupId = it }
                )

                if (protocol == ConnectionProtocol.SSH || protocol == ConnectionProtocol.RESILIENT_SSH) {
                    val jumpCandidates = hosts.filter { it.id != initialHost?.id }
                    NullableDropdownPicker(
                        label = "Host Chain / Jump Host (Bastion)",
                        selectedLabel = hosts.firstOrNull { it.id == selectedJumpHostId }?.label ?: "Direct Connection",
                        items = jumpCandidates.map { it.id to "${it.label} (${it.address})" },
                        noneLabel = "Direct Connection",
                        onSelect = { selectedJumpHostId = it }
                    )

                    Text(
                        "Proxy",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProxyType.entries.forEach { pt ->
                            FilterChip(
                                selected = proxyType == pt,
                                onClick = { proxyType = pt },
                                shape = CircleShape,
                                border = null,
                                label = { Text(pt.displayLabel()) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                    if (proxyType != ProxyType.NONE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = proxyHost,
                                onValueChange = { proxyHost = it },
                                label = { Text("Proxy Host") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(2f)
                            )
                            OutlinedTextField(
                                value = proxyPortText,
                                onValueChange = { proxyPortText = it.filter(Char::isDigit).take(5) },
                                label = { Text("Port") },
                                isError = proxyPortInvalid,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = proxyUsername,
                                onValueChange = { proxyUsername = it },
                                label = { Text("Proxy User") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = proxyPassword,
                                onValueChange = { proxyPassword = it },
                                label = { Text("Proxy Pass") },
                                visualTransformation = if (showProxyPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showProxyPassword = !showProxyPassword }) {
                                        Icon(
                                            imageVector = if (showProxyPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showProxyPassword) "Hide proxy password" else "Show proxy password"
                                        )
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Collapsible: Automation & Terminal
            CollapsibleFormSection(
                title = "Automation & Terminal",
                summary = buildString {
                    val parts = mutableListOf<String>()
                    snippets.firstOrNull { it.id == startupSnippetId }?.let { parts.add(it.title) }
                    if (themeId.isNotBlank()) TerminalThemes.allThemes.firstOrNull { it.id == themeId }?.let { parts.add(it.name) }
                    if (tags.isNotBlank()) parts.add("Tagged")
                    if (agentForwarding) parts.add("Agent fwd")
                    append(if (parts.isEmpty()) "Snippet, theme, env vars, tags & notes" else parts.joinToString(" · "))
                },
                expanded = automationExpanded,
                onToggle = { automationExpanded = !automationExpanded }
            ) {
                NullableDropdownPicker(
                    label = "Startup Snippet",
                    selectedLabel = snippets.firstOrNull { it.id == startupSnippetId }?.title ?: "None",
                    items = snippets.map { it.id to it.title },
                    noneLabel = "None",
                    onSelect = { startupSnippetId = it }
                )

                OutlinedTextField(
                    value = envVars,
                    onValueChange = { envVars = it },
                    label = { Text("Environment Variables (KEY=VALUE per line)") },
                    textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                StringDropdownPicker(
                    label = "Terminal Theme Override",
                    selectedLabel = TerminalThemes.allThemes.firstOrNull { it.id == themeId }?.name ?: "Use Global / Group Theme",
                    items = listOf("" to "Use Global / Group Theme") + TerminalThemes.allThemes.map { it.id to it.name },
                    onSelect = { themeId = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Per-Host Font Size",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(checked = useCustomFontSize, onCheckedChange = { useCustomFontSize = it })
                }
                AnimatedVisibility(visible = useCustomFontSize) {
                    Column {
                        Text(
                            "Terminal Font Size: ${customFontSizeSp.toInt()} sp",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Slider(
                            value = customFontSizeSp,
                            onValueChange = { customFontSizeSp = it },
                            valueRange = 8f..26f
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "SSH Agent Forwarding",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(checked = agentForwarding, onCheckedChange = { agentForwarding = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("SSH Compression (zlib)", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text("Helps on slow or high-latency links", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = compressionEnabled, onCheckedChange = { compressionEnabled = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Legacy Algorithms (ssh-rsa / SHA-1)", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text("Enable only for older routers or switches", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = legacyAlgorithms, onCheckedChange = { legacyAlgorithms = it })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = keepAliveText,
                        onValueChange = { keepAliveText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Keep-Alive (s)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = connectTimeoutText,
                        onValueChange = { connectTimeoutText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Timeout (s)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Tags (comma separated)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val entity = (initialHost ?: HostEntity(label = "", address = "")).copy(
                        label = label.trim().ifBlank { address.trim() },
                        address = address.trim(),
                        port = parsedPort,
                        protocol = protocol.name,
                        username = username.trim(),
                        keychainId = selectedKeychainId,
                        groupId = selectedGroupId,
                        jumpHostId = selectedJumpHostId,
                        proxyType = proxyType.name,
                        proxyHost = proxyHost.trim(),
                        proxyPort = parsedProxyPort ?: 1080,
                        proxyUsername = proxyUsername.trim(),
                        envVars = envVars.trim(),
                        startupSnippetId = startupSnippetId,
                        themeId = themeId,
                        fontSizeSp = if (useCustomFontSize) customFontSizeSp else null,
                        customColorHex = customColorHex,
                        keepAliveSeconds = keepAliveText.toIntOrNull() ?: 30,
                        connectTimeoutSec = (connectTimeoutText.toIntOrNull() ?: 15).coerceIn(5, 120),
                        agentForwarding = agentForwarding,
                        compressionEnabled = compressionEnabled,
                        legacyAlgorithms = legacyAlgorithms,
                        tags = tags.trim(),
                        notes = notes.trim(),
                        osIcon = osIcon
                    )
                    val passArg = when {
                        clearPassword -> ""
                        password.isNotEmpty() -> password
                        else -> null
                    }
                    val proxyPassArg = proxyPassword.takeIf { it.isNotEmpty() }
                    onSave(entity, passArg, proxyPassArg)
                    onDismiss()
                },
                enabled = canSave,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_host_button")
            ) {
                Text("Save Host", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun CollapsibleFormSection(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onToggle,
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupEditorDialog(
    initialGroup: HostGroupEntity?,
    keychain: List<KeychainEntity>,
    hosts: List<HostEntity>,
    snippets: List<SnippetEntity>,
    onDismiss: () -> Unit,
    onSave: (HostGroupEntity) -> Unit,
    onDelete: ((HostGroupEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initialGroup?.name ?: "") }
    var defaultUsername by remember { mutableStateOf(initialGroup?.defaultUsername ?: "") }
    var defaultPortText by remember { mutableStateOf(initialGroup?.defaultPort?.toString() ?: "") }
    var defaultKeychainId by remember { mutableStateOf(initialGroup?.defaultKeychainId) }
    var defaultJumpHostId by remember { mutableStateOf(initialGroup?.defaultJumpHostId) }
    var defaultSnippetId by remember { mutableStateOf(initialGroup?.defaultStartupSnippetId) }
    var defaultEnvVars by remember { mutableStateOf(initialGroup?.defaultEnvVars ?: "") }
    var defaultThemeId by remember { mutableStateOf(initialGroup?.defaultThemeId ?: "") }

    val parsedPort = defaultPortText.toIntOrNull()
    val portInvalid = defaultPortText.isNotEmpty() && (parsedPort == null || parsedPort !in 1..65535)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (initialGroup == null) "New Group" else "Edit Group",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row {
                    if (initialGroup != null && onDelete != null) {
                        IconButton(onClick = { onDelete(initialGroup); onDismiss() }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete group",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close group editor",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                "Hosts in this group inherit any fields left blank.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Group Name *") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = defaultUsername,
                    onValueChange = { defaultUsername = it },
                    label = { Text("Default User") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1.5f)
                )
                OutlinedTextField(
                    value = defaultPortText,
                    onValueChange = { defaultPortText = it.filter(Char::isDigit).take(5) },
                    label = { Text("Port") },
                    isError = portInvalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            NullableDropdownPicker(
                label = "Default Keychain Identity",
                selectedLabel = keychain.firstOrNull { it.id == defaultKeychainId }?.label ?: "None",
                items = keychain.map { it.id to it.label },
                noneLabel = "None",
                onSelect = { defaultKeychainId = it }
            )
            NullableDropdownPicker(
                label = "Default Jump Host",
                selectedLabel = hosts.firstOrNull { it.id == defaultJumpHostId }?.label ?: "Direct",
                items = hosts.map { it.id to it.label },
                noneLabel = "Direct",
                onSelect = { defaultJumpHostId = it }
            )
            NullableDropdownPicker(
                label = "Default Startup Snippet",
                selectedLabel = snippets.firstOrNull { it.id == defaultSnippetId }?.title ?: "None",
                items = snippets.map { it.id to it.title },
                noneLabel = "None",
                onSelect = { defaultSnippetId = it }
            )
            OutlinedTextField(
                value = defaultEnvVars,
                onValueChange = { defaultEnvVars = it },
                label = { Text("Inherited Env Vars (KEY=VAL)") },
                textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            StringDropdownPicker(
                label = "Default Terminal Theme",
                selectedLabel = TerminalThemes.allThemes.firstOrNull { it.id == defaultThemeId }?.name ?: "Global Default",
                items = listOf("" to "Global Default") + TerminalThemes.allThemes.map { it.id to it.name },
                onSelect = { defaultThemeId = it }
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onSave(
                        (initialGroup ?: HostGroupEntity(name = "")).copy(
                            name = name.trim(),
                            defaultUsername = defaultUsername.trim(),
                            defaultPort = parsedPort,
                            defaultKeychainId = defaultKeychainId,
                            defaultJumpHostId = defaultJumpHostId,
                            defaultStartupSnippetId = defaultSnippetId,
                            defaultEnvVars = defaultEnvVars.trim(),
                            defaultThemeId = defaultThemeId
                        )
                    )
                    onDismiss()
                },
                enabled = name.isNotBlank() && !portInvalid,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Save Group", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickConnectDialog(
    keychain: List<KeychainEntity>,
    initialTarget: String = "",
    onDismiss: () -> Unit,
    onConnect: (target: String, protocol: ConnectionProtocol, password: String, keychainId: Long?, saveToVault: Boolean, label: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var target by remember(initialTarget) { mutableStateOf(initialTarget) }
    var label by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf(ConnectionProtocol.SSH) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var keychainId by remember { mutableStateOf<Long?>(null) }
    var saveToVault by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Quick Connect",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close quick connect",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = target,
                onValueChange = { target = it },
                label = { Text("user@host:port or ssh user@host -p 2222") },
                placeholder = { Text("ubuntu@192.168.1.50:22") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("quick_connect_target")
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConnectionProtocol.entries.forEach { p ->
                    FilterChip(
                        selected = protocol == p,
                        onClick = { protocol = p },
                        shape = CircleShape,
                        border = null,
                        label = { Text(if (p == ConnectionProtocol.RESILIENT_SSH) "Resilient" else p.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
            if (protocol != ConnectionProtocol.TELNET) {
                NullableDropdownPicker(
                    label = "SSH Key (Optional)",
                    selectedLabel = keychain.firstOrNull { it.id == keychainId }?.label ?: "Password / None",
                    items = keychain.map { it.id to it.label },
                    noneLabel = "Password / None",
                    onSelect = { keychainId = it }
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password (optional)") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { saveToVault = !saveToVault }
                    .padding(vertical = 2.dp)
            ) {
                Checkbox(checked = saveToVault, onCheckedChange = { saveToVault = it })
                Text(
                    "Save to Vault",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            AnimatedVisibility(visible = saveToVault) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Host Label (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onConnect(target.trim(), protocol, password, keychainId, saveToVault, label.trim())
                    onDismiss()
                },
                enabled = target.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("quick_connect_submit")
            ) {
                Text("Connect", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NullableDropdownPicker(
    label: String,
    selectedLabel: String,
    items: List<Pair<Long, String>>,
    noneLabel: String,
    onSelect: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            shape = RoundedCornerShape(16.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            DropdownMenuItem(
                text = { Text(noneLabel, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                onClick = { onSelect(null); expanded = false }
            )
            items.forEach { (id, itemLabel) ->
                DropdownMenuItem(
                    text = { Text(itemLabel) },
                    onClick = { onSelect(id); expanded = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StringDropdownPicker(
    label: String,
    selectedLabel: String,
    items: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            shape = RoundedCornerShape(16.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            items.forEach { (id, itemLabel) ->
                DropdownMenuItem(
                    text = { Text(itemLabel) },
                    onClick = { onSelect(id); expanded = false }
                )
            }
        }
    }
}
