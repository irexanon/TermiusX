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
