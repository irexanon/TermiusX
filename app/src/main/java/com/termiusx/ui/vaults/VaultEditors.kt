package com.termiusx.ui.vaults

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.termiusx.ui.theme.TerminalThemes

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
    var keepAliveText by remember { mutableStateOf((initialHost?.keepAliveSeconds ?: 30).toString()) }
    var agentForwarding by remember { mutableStateOf(initialHost?.agentForwarding ?: false) }
    var tags by remember { mutableStateOf(initialHost?.tags ?: "") }
    var notes by remember { mutableStateOf(initialHost?.notes ?: "") }
    var osIcon by remember { mutableStateOf(initialHost?.osIcon ?: "linux") }

    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }
    val parsedPort = portText.toIntOrNull()
    val portInvalid = portText.isNotEmpty() && (parsedPort == null || parsedPort !in 1..65535)
    val parsedProxyPort = proxyPortText.toIntOrNull()
    val proxyPortInvalid = proxyType != ProxyType.NONE &&
        proxyPortText.isNotEmpty() &&
        (parsedProxyPort == null || parsedProxyPort !in 1..65535)
    val canSave = (protocol == ConnectionProtocol.LOCAL || address.isNotBlank()) &&
        !portInvalid && !proxyPortInvalid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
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
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("host_label_input")
            )

            // Server Badge Picker with guaranteed 48dp touch targets
            Text(
                "Server Badge",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HostIconStyle.entries.forEach { badge ->
                    val selected = osIcon == badge.id
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(badge.tint.copy(alpha = if (selected) 0.28f else 0.12f))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) badge.tint else MaterialTheme.colorScheme.outlineVariant,
                                shape = MaterialTheme.shapes.small
                            )
                            .clickable { osIcon = badge.id },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            badge.icon,
                            contentDescription = "${badge.label} badge${if (selected) ", selected" else ""}",
                            tint = badge.tint,
                            modifier = Modifier.size(20.dp)
                        )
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
                        label = { Text(p.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            if (protocol != ConnectionProtocol.LOCAL) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("IP or Hostname *") },
                        singleLine = true,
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
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1.1f).testTag("host_port_input")
                    )
                }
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

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; clearPassword = false },
                    label = {
                        Text(
                            if (initialHost?.encryptedPassword?.isNotEmpty() == true && !clearPassword)
                                "Password (saved — leave blank to keep)"
                            else "Password (optional)"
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
                    modifier = Modifier.fillMaxWidth().testTag("host_password_input")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                "Organization & Routing",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            NullableDropdownPicker(
                label = "Parent Group (inherits defaults)",
                selectedLabel = groups.firstOrNull { it.id == selectedGroupId }?.name ?: "No Group",
                items = groups.map { it.id to it.name },
                noneLabel = "No Group",
                onSelect = { selectedGroupId = it }
            )

            if (protocol == ConnectionProtocol.SSH || protocol == ConnectionProtocol.RESILIENT_SSH) {
                val jumpCandidates = hosts.filter { it.id != initialHost?.id && it.protocol != ConnectionProtocol.LOCAL.name }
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
                            label = { Text(pt.name) },
                            colors = FilterChipDefaults.filterChipColors(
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
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = proxyPortText,
                            onValueChange = { proxyPortText = it.filter(Char::isDigit).take(5) },
                            label = { Text("Port") },
                            isError = proxyPortInvalid,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = proxyUsername,
                            onValueChange = { proxyUsername = it },
                            label = { Text("Proxy User") },
                            singleLine = true,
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
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                "Automation & Terminal",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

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
                    "SSH Agent Forwarding",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(checked = agentForwarding, onCheckedChange = { agentForwarding = it })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = keepAliveText,
                    onValueChange = { keepAliveText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Keep-Alive (sec)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Tags (comma sep.)") },
                    singleLine = true,
                    modifier = Modifier.weight(1.5f)
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val entity = (initialHost ?: HostEntity(label = "", address = "")).copy(
                        label = label.trim().ifBlank { address.trim().ifBlank { "Local Shell" } },
                        address = if (protocol == ConnectionProtocol.LOCAL) "localhost" else address.trim(),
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
                        keepAliveSeconds = keepAliveText.toIntOrNull() ?: 30,
                        agentForwarding = agentForwarding,
                        tags = tags.trim(),
                        notes = notes.trim(),
                        osIcon = if (protocol == ConnectionProtocol.LOCAL) "local" else osIcon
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
                shape = MaterialTheme.shapes.medium,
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (initialGroup == null) "New Group" else "Edit Group",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (initialGroup != null && onDelete != null) {
                    IconButton(onClick = { onDelete(initialGroup); onDismiss() }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Delete group",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = defaultUsername,
                        onValueChange = { defaultUsername = it },
                        label = { Text("Default User") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f)
                    )
                    OutlinedTextField(
                        value = defaultPortText,
                        onValueChange = { defaultPortText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Port") },
                        isError = portInvalid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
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
                    modifier = Modifier.fillMaxWidth()
                )
                StringDropdownPicker(
                    label = "Default Terminal Theme",
                    selectedLabel = TerminalThemes.allThemes.firstOrNull { it.id == defaultThemeId }?.name ?: "Global Default",
                    items = listOf("" to "Global Default") + TerminalThemes.allThemes.map { it.id to it.name },
                    onSelect = { defaultThemeId = it }
                )
            }
        },
        confirmButton = {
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
                enabled = name.isNotBlank() && !portInvalid
            ) {
                Text("Save Group")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun QuickConnectDialog(
    keychain: List<KeychainEntity>,
    onDismiss: () -> Unit,
    onConnect: (target: String, protocol: ConnectionProtocol, password: String, keychainId: Long?, saveToVault: Boolean, label: String) -> Unit
) {
    var target by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf(ConnectionProtocol.SSH) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var keychainId by remember { mutableStateOf<Long?>(null) }
    var saveToVault by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                "Quick Connect",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("user@hostname:port") },
                    placeholder = { Text("ubuntu@192.168.1.50:22") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("quick_connect_target")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(ConnectionProtocol.SSH, ConnectionProtocol.RESILIENT_SSH, ConnectionProtocol.TELNET).forEach { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = { protocol = p },
                            label = { Text(if (p == ConnectionProtocol.RESILIENT_SSH) "Resilient" else p.label) },
                            colors = FilterChipDefaults.filterChipColors(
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
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { saveToVault = !saveToVault }
                        .padding(vertical = 2.dp)
                ) {
                    Checkbox(checked = saveToVault, onCheckedChange = { saveToVault = it })
                    Text(
                        "Save host to Hosts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (saveToVault) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Host Label (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConnect(target.trim(), protocol, password, keychainId, saveToVault, label.trim())
                    onDismiss()
                },
                enabled = target.isNotBlank(),
                modifier = Modifier.testTag("quick_connect_submit")
            ) {
                Text("Connect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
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
