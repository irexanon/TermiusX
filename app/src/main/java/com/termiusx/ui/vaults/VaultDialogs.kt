package com.termiusx.ui.vaults

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.ArrowCircleUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.local.KeychainEntity
import com.termiusx.data.local.ProxyType
import com.termiusx.data.local.SnippetEntity
import com.termiusx.ssh.SshConfigParser
import com.termiusx.ui.theme.HostIconStyle
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.TerminalThemes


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
                    "Save host",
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
