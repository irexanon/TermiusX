package com.termiusx.ui.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pinch
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.BuildConfig
import com.termiusx.data.preferences.AppThemeMode
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.ConfirmDestructiveDialog
import com.termiusx.ui.components.ExpressiveIconMedallion
import com.termiusx.ui.components.SectionHeading
import com.termiusx.ui.components.TerminalThemePreviewCard
import com.termiusx.ui.components.expressiveCookieShape
import com.termiusx.ui.components.expressiveGroupShape
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TerminalThemes

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: TermiVaultViewModel,
    deviceSupportsBiometric: Boolean
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showAllThemesSheet by remember { mutableStateOf(false) }

    val exportCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        pendingExportUri = uri
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingImportUri = uri
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Spacer(Modifier.height(16.dp))

            // Clean minimal header
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(Modifier.height(16.dp))

            // 1. APP APPEARANCE (Segmented Android 16 Group)
            SectionHeading("Appearance", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = expressiveGroupShape(0, if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 2 else 1)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            ExpressiveIconMedallion(
                                icon = Icons.Filled.Palette,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = CircleShape
                            )
                            Column {
                                Text("Color Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Choose Dark, Light, or follow System", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                val icon = when (mode) {
                                    AppThemeMode.DARK -> Icons.Filled.DarkMode
                                    AppThemeMode.LIGHT -> Icons.Filled.LightMode
                                    AppThemeMode.SYSTEM -> Icons.Filled.SettingsBrightness
                                }
                                FilterChip(
                                    selected = prefs.appThemeMode == mode,
                                    onClick = { viewModel.setAppThemeMode(mode) },
                                    shape = CircleShape,
                                    border = null,
                                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(mode.label, fontWeight = FontWeight.SemiBold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("chip_theme_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsToggleSegment(
                        index = 1,
                        count = 2,
                        icon = Icons.Filled.ColorLens,
                        iconBg = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        title = "Material You Dynamic Color",
                        subtitle = "Match accent palette to your wallpaper",
                        checked = prefs.dynamicColorEnabled,
                        onCheckedChange = { viewModel.setDynamicColor(it) }
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // 2. TERMINAL APPEARANCE
            SectionHeading("Terminal", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = expressiveGroupShape(0, 3)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Color Scheme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${TerminalThemes.byId(prefs.defaultThemeId).name} • ${TerminalThemes.allThemes.size} themes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { showAllThemesSheet = true },
                                shape = CircleShape,
                                modifier = Modifier.testTag("btn_all_terminal_themes")
                            ) {
                                Text("Browse all (${TerminalThemes.allThemes.size})")
                            }
                        }
                        val quickThemes = remember {
                            listOf(
                                TerminalThemes.TermiusDark,
                                TerminalThemes.TermiusLight,
                                TerminalThemes.FlexokiDark,
                                TerminalThemes.KanagawaWave,
                                TerminalThemes.NightOwl,
                                TerminalThemes.RosePine,
                                TerminalThemes.TokyoNight,
                                TerminalThemes.CatppuccinMocha,
                                TerminalThemes.GruvboxDark,
                                TerminalThemes.AtomOneDark,
                                TerminalThemes.Dracula,
                                TerminalThemes.NordDark
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            quickThemes.forEach { scheme ->
                                val selected = TerminalThemes.byId(prefs.defaultThemeId).id == scheme.id
                                TerminalThemePreviewCard(
                                    scheme = scheme,
                                    selected = selected,
                                    onClick = { viewModel.setDefaultTheme(scheme.id) },
                                    modifier = Modifier.width(128.dp)
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = expressiveGroupShape(1, 3)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            ExpressiveIconMedallion(
                                icon = Icons.Filled.FormatSize,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                shape = CircleShape
                            )
                            Text(
                                text = "Font Size • ${prefs.terminalFontSizeSp.toInt()}sp",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = prefs.terminalFontSizeSp,
                            onValueChange = { viewModel.setFontSize(it) },
                            valueRange = 8f..24f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CursorStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = prefs.cursorStyle == style,
                                    onClick = { viewModel.setCursorStyle(style) },
                                    shape = CircleShape,
                                    border = null,
                                    label = { Text(style.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }

                SettingsToggleSegment(
                    index = 2,
                    count = 3,
                    icon = Icons.Filled.Visibility,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Cursor Blink",
                    subtitle = "Animate terminal cursor pulse",
                    checked = prefs.cursorBlink,
                    onCheckedChange = { viewModel.setCursorBlink(it) }
                )
            }

            Spacer(Modifier.height(22.dp))

            // 3. KEYBOARD & GESTURES
            SectionHeading("Keyboard & Gestures", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsToggleSegment(
                    index = 0, count = 6,
                    icon = Icons.Filled.Vibration,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Extra Keyboard Haptics",
                    subtitle = "Tactile feedback on Esc, Tab, Ctrl, arrows",
                    checked = prefs.hapticFeedback,
                    onCheckedChange = { viewModel.setHapticFeedback(it) }
                )
                SettingsToggleSegment(
                    index = 1, count = 6,
                    icon = Icons.Filled.TouchApp,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Double-Tap for Tab",
                    subtitle = "Autocomplete with a quick double-tap",
                    checked = prefs.doubleTapTabEnabled,
                    onCheckedChange = { viewModel.setDoubleTapTab(it) }
                )
                SettingsToggleSegment(
                    index = 2, count = 6,
                    icon = Icons.Filled.OpenWith,
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    title = "Long-Press Trackpad",
                    subtitle = "Hold & drag for 3-gear arrow cursor",
                    checked = prefs.gestureTrackpadEnabled,
                    onCheckedChange = { viewModel.setGestureTrackpad(it) }
                )
                SettingsToggleSegment(
                    index = 3, count = 6,
                    icon = Icons.Filled.Pinch,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Pinch-to-Zoom",
                    subtitle = "Scale terminal font with two fingers",
                    checked = prefs.pinchZoomEnabled,
                    onCheckedChange = { viewModel.setPinchZoom(it) }
                )
                SettingsToggleSegment(
                    index = 4, count = 6,
                    icon = Icons.Filled.NotificationsActive,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Audible Terminal Bell",
                    subtitle = "Play tone on BEL (\\a) control byte",
                    checked = prefs.audibleBell,
                    onCheckedChange = { viewModel.setAudibleBell(it) }
                )
                SettingsToggleSegment(
                    index = 5, count = 6,
                    icon = Icons.Filled.Description,
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    title = "Auto-Record Session Logs",
                    subtitle = "Save closed transcripts in Logs",
                    checked = prefs.autoRecordLogs,
                    onCheckedChange = { viewModel.setAutoRecordLogs(it) }
                )
            }

            Spacer(Modifier.height(22.dp))

            // 4. VAULT SECURITY
            SectionHeading("Security & Privacy", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val secCount = if (prefs.biometricLockEnabled) 3 else 2
                SettingsToggleSegment(
                    index = 0, count = secCount,
                    icon = Icons.Filled.Fingerprint,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Biometric & Device Lock",
                    subtitle = if (deviceSupportsBiometric) "Require fingerprint, face, or PIN" else "Device screen lock not enrolled",
                    checked = prefs.biometricLockEnabled,
                    onCheckedChange = { viewModel.setBiometricLock(it) }
                )
                if (prefs.biometricLockEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = expressiveGroupShape(1, secCount)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Auto-Lock Timeout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0 to "Immediate", 60 to "1 min", 300 to "5 min", -1 to "Launch only").forEach { (sec, lbl) ->
                                    FilterChip(
                                        selected = prefs.autoLockSeconds == sec,
                                        onClick = { viewModel.setAutoLockSeconds(sec) },
                                        shape = CircleShape,
                                        border = null,
                                        label = { Text(lbl) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = { viewModel.lockVaultNow() },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_lock_now")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Lock TermiusX Now")
                            }
                        }
                    }
                }
                SettingsToggleSegment(
                    index = if (prefs.biometricLockEnabled) 2 else 1,
                    count = secCount,
                    icon = Icons.Filled.ScreenshotMonitor,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Screen Capture Protection",
                    subtitle = "Block screenshots & Recents previews",
                    checked = prefs.screenPrivacyEnabled,
                    onCheckedChange = { viewModel.setScreenPrivacy(it) }
                )
            }

            Spacer(Modifier.height(22.dp))

            // 5. LOCAL ENCRYPTED BACKUP
            SectionHeading("Encrypted Backup", modifier = Modifier.padding(bottom = 8.dp))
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
                        text = "Export or restore all hosts, groups, SSH keys, snippets, and port forwards as a passphrase-encrypted .tvault file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { exportCreator.launch("termivault_backup.tvault") },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("btn_export_vault")
                        ) {
                            Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export")
                        }
                        FilledTonalButton(
                            onClick = { importPicker.launch(arrayOf("*/*")) },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("btn_import_vault")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Reset Preferences Pill Button
            FilledTonalButton(
                onClick = { showResetConfirm = true },
                shape = CircleShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("btn_reset_preferences")
            ) {
                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Reset App Preferences")
            }

            Spacer(Modifier.height(18.dp))

            // Brand Version Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ExpressiveIconMedallion(
                        icon = Icons.Filled.Security,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = expressiveCookieShape(8, 0.08f)
                    )
                    Column {
                        Text(
                            text = "TermiusX v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Offline SSH • SFTP • Terminal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Clearance for floating pill navigation dock
            Spacer(Modifier.height(116.dp))
        }
    }

    pendingExportUri?.let { uri ->
        PassphrasePromptDialog(
            title = "Encrypt Backup",
            description = "Enter a passphrase (at least 6 characters) to encrypt your exported .tvault file.",
            confirmLabel = "Export",
            onDismiss = { pendingExportUri = null },
            onConfirm = { pass ->
                viewModel.exportVaultToUri(uri, pass)
                pendingExportUri = null
            }
        )
    }

    pendingImportUri?.let { uri ->
        PassphrasePromptDialog(
            title = "Decrypt Backup",
            description = "Enter the passphrase used when creating this .tvault backup.",
            confirmLabel = "Import",
            onDismiss = { pendingImportUri = null },
            onConfirm = { pass ->
                viewModel.importVaultFromUri(uri, pass)
                pendingImportUri = null
            }
        )
    }

    if (showResetConfirm) {
        ConfirmDestructiveDialog(
            title = "Reset Preferences?",
            message = "This restores theme, terminal font size, cursor, gesture, and lock settings to defaults. Your saved hosts, keys, and snippets will NOT be deleted.",
            confirmLabel = "Reset",
            onConfirm = { viewModel.resetPreferences() },
            onDismiss = { showResetConfirm = false }
        )
    }

    if (showAllThemesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var themeSearch by remember { mutableStateOf("") }
        val filtered = remember(themeSearch) {
            if (themeSearch.isBlank()) TerminalThemes.allThemes
            else TerminalThemes.allThemes.filter { it.name.contains(themeSearch, ignoreCase = true) }
        }
        val currentId = TerminalThemes.byId(prefs.defaultThemeId).id

        ModalBottomSheet(
            onDismissRequest = { showAllThemesSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Terminal theme & font",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = { viewModel.setFontSize((prefs.terminalFontSizeSp - 1f).coerceAtLeast(8f)) }
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "Decrease font size")
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${prefs.terminalFontSizeSp.toInt()}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        FilledTonalIconButton(
                            onClick = { viewModel.setFontSize((prefs.terminalFontSizeSp + 1f).coerceAtMost(24f)) }
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Increase font size")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = themeSearch,
                    onValueChange = { themeSearch = it },
                    placeholder = { Text("Search ${TerminalThemes.allThemes.size} themes…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (themeSearch.isNotEmpty()) {
                            IconButton(onClick = { themeSearch = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear theme filter")
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(filtered, key = { it.id }) { scheme ->
                        TerminalThemePreviewCard(
                            scheme = scheme,
                            selected = scheme.id == currentId,
                            onClick = { viewModel.setDefaultTheme(scheme.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleSegment(
    index: Int,
    count: Int,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = expressiveGroupShape(index, count)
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
                shape = CircleShape
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun PassphrasePromptDialog(
    title: String,
    description: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup Passphrase") },
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (visible) "Hide passphrase" else "Show passphrase"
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
                onClick = { onConfirm(passphrase) },
                enabled = passphrase.length >= 6,
                shape = CircleShape
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, shape = CircleShape) { Text("Cancel") } }
    )
}
