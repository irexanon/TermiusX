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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeychainSection(
    entries: List<KeychainEntity>,
    hosts: List<HostEntity>,
    searchQuery: String,
    viewModel: TermiVaultViewModel
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var showGenerateDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var inspectedKey by remember { mutableStateOf<KeychainEntity?>(null) }
    var editingKeyMeta by remember { mutableStateOf<KeychainEntity?>(null) }
    var pushToHostKey by remember { mutableStateOf<KeychainEntity?>(null) }
    var pendingExportPubKey by remember { mutableStateOf<KeychainEntity?>(null) }
    var pendingDeleteKey by remember { mutableStateOf<KeychainEntity?>(null) }

    val pubKeyExportCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val target = pendingExportPubKey
        pendingExportPubKey = null
        if (uri != null && target != null) {
            viewModel.exportPublicKeyToUri(uri, target.publicKey)
        }
    }

    val filtered = remember(entries, searchQuery) {
        if (searchQuery.isBlank()) entries
        else entries.filter {
            it.label.contains(searchQuery, ignoreCase = true) ||
                it.username.contains(searchQuery, ignoreCase = true) ||
                it.algorithm.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { showGenerateDialog = true },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_generate_key")
            ) {
                Icon(Icons.Filled.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Generate",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = { showImportDialog = true },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_import_key")
            ) {
                Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Import",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalIconButton(
                onClick = { showPasswordDialog = true },
                modifier = Modifier.testTag("btn_add_password")
            ) {
                Icon(Icons.Filled.Password, contentDescription = "Add password identity", modifier = Modifier.size(20.dp))
            }
        }

        if (filtered.isEmpty()) {
            EmptyOrFilteredState(
                icon = if (searchQuery.isNotBlank()) Icons.Filled.SearchOff else Icons.Filled.Key,
                title = if (searchQuery.isNotBlank()) "No matching credentials" else "No Identities in Keychain",
                subtitle = if (searchQuery.isNotBlank()) "Clear your search filter to see saved identities."
                else "Generate an Ed25519, ECDSA, or RSA keypair locally or import your existing private key.",
                actionLabel = if (searchQuery.isNotBlank()) "Clear Search" else "Generate SSH Key",
                onAction = {
                    if (searchQuery.isNotBlank()) viewModel.updateSearchQuery("")
                    else showGenerateDialog = true
                }
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { idx, item ->
                    Surface(
                        onClick = { inspectedKey = item },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = expressiveGroupShape(idx, filtered.size)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (item.entryType) {
                                        KeychainEntryType.HARDWARE_KEY.name -> Icons.Filled.Fingerprint
                                        KeychainEntryType.SSH_KEY.name -> Icons.Filled.Key
                                        else -> Icons.Filled.Password
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val sub = buildString {
                                    append(item.algorithm)
                                    if (item.username.isNotBlank()) append(" • ${item.username}")
                                }
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (item.fingerprintSha256.isNotBlank()) {
                                    Text(
                                        item.fingerprintSha256,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (item.publicKey.isNotBlank()) {
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(item.publicKey))
                                    viewModel.postMessage("Public key copied to clipboard")
                                }) {
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = "Copy ${item.label} public key",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { pendingDeleteKey = item }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete ${item.label}",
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

    if (showGenerateDialog) {
        var label by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var algorithm by remember { mutableStateOf(SshKeyAlgorithm.ED25519) }
        var passphrase by remember { mutableStateOf("") }
        var showPass by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showGenerateDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Generate SSH Keypair", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Key Label (e.g. Work Ed25519)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Default Username (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Algorithm",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SshKeyAlgorithm.entries.forEach { alg ->
                            FilterChip(
                                selected = algorithm == alg,
                                onClick = { algorithm = alg },
                                label = { Text(alg.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                    if (algorithm == SshKeyAlgorithm.HARDWARE_ECDSA_256) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Private key is generated inside Android Keystore hardware and never leaves the device secure element.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            label = { Text("Passphrase (optional)") },
                            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPass = !showPass }) {
                                    Icon(
                                        imageVector = if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showPass) "Hide passphrase" else "Show passphrase"
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.generateAndSaveKey(label.trim(), username.trim(), algorithm, passphrase)
                        showGenerateDialog = false
                    }
                ) {
                    Text("Generate")
                }
            },
            dismissButton = { TextButton(onClick = { showGenerateDialog = false }) { Text("Cancel") } }
        )
    }

    if (showImportDialog) {
        var label by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var keyText by remember { mutableStateOf("") }
        var passphrase by remember { mutableStateOf("") }
        var showPass by remember { mutableStateOf(false) }
        val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    viewModel.readUriAsText(uri)
                        .onSuccess { content ->
                            keyText = content
                            if (label.isBlank()) label = "Imported Key"
                        }
                        .onFailure { err ->
                            viewModel.postMessage("Could not read key file: ${err.message ?: "Unknown error"}")
                        }
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Import SSH Private Key", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Key File (PEM / OpenSSH / PuTTY .ppk)")
                    }
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Key Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Default Username (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = keyText,
                        onValueChange = { keyText = it },
                        label = { Text("Paste Private Key PEM") },
                        textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 11.sp),
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Key Passphrase (if encrypted)") },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    imageVector = if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPass) "Hide passphrase" else "Show passphrase"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.importPrivateKey(label.trim(), username.trim(), keyText, passphrase)
                        showImportDialog = false
                    },
                    enabled = keyText.isNotBlank()
                ) {
                    Text("Import Key")
                }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPasswordDialog) {
        var label by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var showPass by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Save Password Identity", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Label *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password *") },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    imageVector = if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPass) "Hide password" else "Show password"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.savePasswordCredential(label.trim(), username.trim(), password)
                        showPasswordDialog = false
                    },
                    enabled = label.isNotBlank() && password.isNotBlank()
                ) {
                    Text("Save Identity")
                }
            },
            dismissButton = { TextButton(onClick = { showPasswordDialog = false }) { Text("Cancel") } }
        )
    }

    inspectedKey?.let { key ->
        AlertDialog(
            onDismissRequest = { inspectedKey = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        key.label,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        editingKeyMeta = key
                        inspectedKey = null
                    }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit key metadata")
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatusPillBadge(
                        label = key.algorithm,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (key.username.isNotBlank()) {
                        Text("Default user: ${key.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (key.fingerprintSha256.isNotBlank()) {
                        Text("SHA-256 Fingerprint", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(key.fingerprintSha256, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (key.publicKey.isNotBlank()) {
                        Text("OpenSSH Public Key", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                key.publicKey,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp),
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    pendingExportPubKey = key
                                    val cleanName = key.label.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "id_key" }
                                    pubKeyExportCreator.launch("$cleanName.pub")
                                    inspectedKey = null
                                },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(".pub File", style = MaterialTheme.typography.labelMedium)
                            }
                            if (hosts.any { it.protocol != ConnectionProtocol.TELNET.name }) {
                                FilledTonalButton(
                                    onClick = {
                                        pushToHostKey = key
                                        inspectedKey = null
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Push to Host", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (key.publicKey.isNotBlank()) {
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(key.publicKey))
                            viewModel.postMessage("Public key copied")
                            inspectedKey = null
                        },
                        shape = CircleShape
                    ) {
                        Text("Copy Public Key")
                    }
                } else {
                    TextButton(onClick = { inspectedKey = null }) { Text("Close") }
                }
            },
            dismissButton = if (key.publicKey.isNotBlank()) {
                { TextButton(onClick = { inspectedKey = null }) { Text("Close") } }
            } else null
        )
    }

    editingKeyMeta?.let { key ->
        var newLabel by remember(key.id) { mutableStateOf(key.label) }
        var newUser by remember(key.id) { mutableStateOf(key.username) }
        AlertDialog(
            onDismissRequest = { editingKeyMeta = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Edit Identity", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text("Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newUser,
                        onValueChange = { newUser = it },
                        label = { Text("Default Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateKeychainMeta(key, newLabel.trim(), newUser.trim())
                        editingKeyMeta = null
                    },
                    enabled = newLabel.isNotBlank(),
                    shape = CircleShape
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingKeyMeta = null }) { Text("Cancel") } }
        )
    }

    pushToHostKey?.let { key ->
        val sshHosts = remember(hosts) { hosts.filter { it.protocol != ConnectionProtocol.TELNET.name } }
        AlertDialog(
            onDismissRequest = { pushToHostKey = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Export Key to Host", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Appends '${key.label}' public key to ~/.ssh/authorized_keys on the selected server (ssh-copy-id).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    sshHosts.forEach { host ->
                        Surface(
                            onClick = {
                                viewModel.exportPublicKeyToHost(key, host)
                                pushToHostKey = null
                            },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(host.label.ifBlank { host.address }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${host.username.ifBlank { "root" }}@${host.address}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pushToHostKey = null }) { Text("Close") }
            }
        )
    }

    pendingDeleteKey?.let { key ->
        ConfirmDestructiveDialog(
            title = "Delete Identity?",
            message = "Remove '${key.label}' from your Keychain? Any host using it will need another credential.",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteKeychain(key) },
            onDismiss = { pendingDeleteKey = null }
        )
    }
}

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
