package com.termiusx.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.repository.VaultRepository
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.ExpressiveIconMedallion
import com.termiusx.ui.components.SectionHeading
import com.termiusx.ui.components.expressiveGroupShape
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PendingRestoreState(
    val uri: Uri,
    val inspection: VaultRepository.BackupFileInspection
)

@Composable
internal fun BackupRestoreSubScreen(
    viewModel: TermiVaultViewModel,
    onBack: () -> Unit
) {
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val keychain by viewModel.keychain.collectAsStateWithLifecycle()
    val snippets by viewModel.snippets.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var protectWithPassword by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<PendingRestoreState?>(null) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            val passToUse = if (protectWithPassword) backupPassword.trim() else null
            viewModel.exportVaultToUri(uri, passToUse)
            backupPassword = ""
            protectWithPassword = false
        }
    }

    val pickRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = viewModel.inspectBackupUri(uri)
                when (result) {
                    is VaultRepository.BackupFileInspection.Invalid -> {
                        viewModel.postMessage(result.reason)
                    }
                    else -> {
                        pendingRestore = PendingRestoreState(uri = uri, inspection = result)
                    }
                }
            }
        }
    }

    val sshConfigImportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importSshConfigFromUri(uri)
    }

    val sshConfigExportCreator = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) viewModel.exportSshConfigToUri(uri)
    }

    val canSaveBackup = !protectWithPassword || backupPassword.trim().length >= 6

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SettingsSubScreenTopBar(title = "Backup & Restore", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Spacer(Modifier.height(6.dp))

                // 1. Live summary card showing what's saved on this device
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ExpressiveIconMedallion(
                                icon = Icons.Filled.Shield,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                size = 44.dp,
                                iconSize = 22.dp,
                                shape = RoundedCornerShape(14.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Saved on this device",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "All your servers, keys, groups & snippets stay safe in one file.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackupCountChip(
                                count = hosts.size,
                                label = if (hosts.size == 1) "Server" else "Servers",
                                modifier = Modifier.weight(1f)
                            )
                            BackupCountChip(
                                count = keychain.size,
                                label = if (keychain.size == 1) "Key" else "Keys",
                                modifier = Modifier.weight(1f)
                            )
                            BackupCountChip(
                                count = snippets.size,
                                label = if (snippets.size == 1) "Snippet" else "Snippets",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // 2. Save Backup Card (1-tap simple OR optional password lock)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Save a Backup",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Save a copy to your phone or cloud drive so you never lose your servers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            onClick = { protectWithPassword = !protectWithPassword },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Protect with a password",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Optional — useful when saving to cloud storage",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = protectWithPassword,
                                    onCheckedChange = { protectWithPassword = it },
                                    colors = settingsSwitchColors()
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = protectWithPassword,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            val tooShort = backupPassword.isNotEmpty() && backupPassword.trim().length < 6
                            OutlinedTextField(
                                value = backupPassword,
                                onValueChange = { backupPassword = it },
                                label = { Text("Backup password") },
                                placeholder = { Text("At least 6 characters") },
                                isError = tooShort,
                                supportingText = {
                                    Text(
                                        if (tooShort) "Use at least 6 characters"
                                        else "Remember this password — you'll need it to restore"
                                    )
                                },
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_backup_password")
                            )
                        }

                        Button(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                saveBackupLauncher.launch("TermiusX_Backup_$stamp.tvault")
                            },
                            enabled = canSaveBackup,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("btn_export_vault")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Upload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (protectWithPassword) "Save Locked Backup" else "Save Backup File",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 3. Restore Backup Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Restore a Backup",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Pick a saved backup file. Existing servers won't be deleted — only missing items are added.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = { pickRestoreLauncher.launch(arrayOf("*/*")) },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("btn_import_vault")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Choose Backup File", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                // 4. Computer transfer (friendly wording instead of ~/.ssh/config jargon)
                SectionHeading("Transfer with a Computer", modifier = Modifier.padding(bottom = 8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    BackupActionRow(
                        index = 0,
                        count = 2,
                        icon = Icons.Filled.Computer,
                        iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        title = "Import from Computer",
                        subtitle = "Load saved servers from a PC or Mac SSH config file",
                        onClick = { sshConfigImportPicker.launch(arrayOf("*/*")) },
                        testTag = "btn_import_ssh_config"
                    )
                    BackupActionRow(
                        index = 1,
                        count = 2,
                        icon = Icons.Filled.Description,
                        iconBg = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        title = "Export for Computer",
                        subtitle = "Save your server list for PC or Mac SSH",
                        onClick = { sshConfigExportCreator.launch("ssh_config") },
                        testTag = "btn_export_ssh_config"
                    )
                }

                Spacer(Modifier.height(28.dp))
            }
        }
    }

    // Friendly Restore Dialog (auto-adapts to standard vs password-locked backups)
    pendingRestore?.let { pending ->
        when (val info = pending.inspection) {
            is VaultRepository.BackupFileInspection.PlainBackup -> {
                AlertDialog(
                    onDismissRequest = { pendingRestore = null },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(28.dp),
                    title = {
                        Text(
                            "Restore Backup?",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Ready to restore items from this backup. Nothing currently saved on your device will be deleted.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BackupCountChip(
                                    count = info.hostsCount,
                                    label = if (info.hostsCount == 1) "Server" else "Servers",
                                    modifier = Modifier.weight(1f)
                                )
                                BackupCountChip(
                                    count = info.keysCount,
                                    label = if (info.keysCount == 1) "Key" else "Keys",
                                    modifier = Modifier.weight(1f)
                                )
                                BackupCountChip(
                                    count = info.snippetsCount,
                                    label = if (info.snippetsCount == 1) "Snippet" else "Snippets",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.importVaultFromUri(pending.uri, passphrase = null)
                                pendingRestore = null
                            },
                            shape = CircleShape
                        ) {
                            Text("Restore Now")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingRestore = null }, shape = CircleShape) {
                            Text("Cancel")
                        }
                    }
                )
            }

            VaultRepository.BackupFileInspection.PasswordProtected -> {
                var unlockPassword by remember { mutableStateOf("") }
                var showUnlockPassword by remember { mutableStateOf(false) }

                AlertDialog(
                    onDismissRequest = { pendingRestore = null },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(28.dp),
                    title = {
                        Text(
                            "Unlock Backup",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "This backup is protected with a password. Enter it below to restore your servers and keys.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = unlockPassword,
                                onValueChange = { unlockPassword = it },
                                label = { Text("Password") },
                                visualTransformation = if (showUnlockPassword) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showUnlockPassword = !showUnlockPassword }) {
                                        Icon(
                                            imageVector = if (showUnlockPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showUnlockPassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.importVaultFromUri(pending.uri, passphrase = unlockPassword)
                                pendingRestore = null
                            },
                            enabled = unlockPassword.isNotBlank(),
                            shape = CircleShape
                        ) {
                            Text("Unlock & Restore")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingRestore = null }, shape = CircleShape) {
                            Text("Cancel")
                        }
                    }
                )
            }

            is VaultRepository.BackupFileInspection.Invalid -> {
                pendingRestore = null
            }
        }
    }
}

@Composable
private fun BackupCountChip(
    count: Int,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BackupActionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = expressiveGroupShape(index, count),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ExpressiveIconMedallion(
                icon = icon,
                containerColor = iconBg,
                contentColor = iconTint,
                size = 40.dp,
                iconSize = 20.dp,
                shape = CircleShape
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
