package com.termiusx.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Pinch
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material.icons.filled.WifiProtectedSetup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.BuildConfig
import com.termiusx.R
import com.termiusx.data.preferences.AppThemeMode
import com.termiusx.data.preferences.HardwareKeyAction
import com.termiusx.data.preferences.ShakeAction
import com.termiusx.data.preferences.UserPreferences
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.ConfirmDestructiveDialog
import com.termiusx.ui.components.ExpressiveIconMedallion
import com.termiusx.ui.components.SectionHeading
import com.termiusx.ui.components.SegmentedPillBar
import com.termiusx.ui.components.TerminalAppearanceSheet
import com.termiusx.ui.components.expressiveGroupShape
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TerminalColorScheme
import com.termiusx.ui.theme.TerminalFontOption
import com.termiusx.ui.theme.TerminalThemes

private enum class SettingsPage {
    MAIN,
    KEYBOARD_GESTURES,
    CUSTOMIZE_KEYBOARD
}

private val autoLockOptions = listOf(
    0 to "Immediately",
    60 to "After 1 minute",
    300 to "After 5 minutes",
    -1 to "On app launch only"
)

private val scrollbackOptions = listOf(
    2000 to "2,000 lines (Compact)",
    4000 to "4,000 lines (Balanced)",
    10000 to "10,000 lines (Deep)",
    25000 to "25,000 lines (Maximum)"
)

@Composable
fun SettingsScreen(
    viewModel: TermiVaultViewModel,
    deviceSupportsBiometric: Boolean
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val terminalTabs by viewModel.sessionManager.terminalTabs.collectAsStateWithLifecycle()
    val sftpTabs by viewModel.sessionManager.sftpTabs.collectAsStateWithLifecycle()
    val activeTunnels by viewModel.sessionManager.activeTunnels.collectAsStateWithLifecycle()
    val activeSessionCount = terminalTabs.size + sftpTabs.size + activeTunnels.count { it.value }
    val appName = stringResource(R.string.app_name)
    val context = LocalContext.current

    var currentPage by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showAutoLockDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showTempScreenshotDialog by remember { mutableStateOf(false) }
    var appearanceSheetTab by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = currentPage != SettingsPage.MAIN) {
        currentPage = if (currentPage == SettingsPage.CUSTOMIZE_KEYBOARD) {
            SettingsPage.KEYBOARD_GESTURES
        } else {
            SettingsPage.MAIN
        }
    }

    val exportCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        pendingExportUri = uri
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingImportUri = uri
    }
    val sshConfigImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importSshConfigFromUri(uri)
    }
    val sshConfigExportCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.exportSshConfigToUri(uri)
    }

    AnimatedContent(
        targetState = currentPage,
        transitionSpec = {
            if (targetState.ordinal > initialState.ordinal) {
                (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut())
            }
        },
        label = "settings_page_transition",
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) { page ->
        when (page) {
            SettingsPage.MAIN -> MainSettingsDirectory(
                prefs = prefs,
                appName = appName,
                activeSessionCount = activeSessionCount,
                deviceSupportsBiometric = deviceSupportsBiometric,
                onThemeModeChange = { viewModel.setAppThemeMode(it) },
                onDynamicColorChange = { viewModel.setDynamicColor(it) },
                onOpenColorSchemes = { appearanceSheetTab = 0 },
                onOpenTypography = { appearanceSheetTab = 1 },
                onOpenKeyboardGestures = { currentPage = SettingsPage.KEYBOARD_GESTURES },
                onCompressionChange = { viewModel.setDefaultCompression(it) },
                onAutoReconnectChange = { viewModel.setAutoReconnectOnNetworkChange(it) },
                onOpenBatterySettings = {
                    runCatching {
                        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        context.startActivity(intent)
                    }.onFailure {
                        viewModel.postMessage("Open Android Settings → Battery to allow unrestricted background SSH")
                    }
                },
                onDisconnectAll = { viewModel.disconnectAllSessions() },
                onBiometricLockChange = { viewModel.setBiometricLock(it) },
                onOpenPinSetup = { showPinDialog = true },
                onOpenAutoLockPicker = { showAutoLockDialog = true },
                onLockNow = { viewModel.lockVaultNow() },
                onScreenPrivacyChange = { viewModel.setScreenPrivacy(it) },
                onOpenTempScreenshotAllow = { showTempScreenshotDialog = true },
                onExportBackup = { exportCreator.launch("vault_backup.tvault") },
                onImportBackup = { importPicker.launch(arrayOf("*/*")) },
                onImportSshConfig = { sshConfigImportPicker.launch(arrayOf("*/*")) },
                onExportSshConfig = { sshConfigExportCreator.launch("ssh_config") },
                onReplayWelcome = { viewModel.replayOnboarding() },
                onRequestReset = { showResetConfirm = true }
            )
            SettingsPage.KEYBOARD_GESTURES -> KeyboardGesturesSubScreen(
                prefs = prefs,
                viewModel = viewModel,
                onOpenCustomizeKeyboard = { currentPage = SettingsPage.CUSTOMIZE_KEYBOARD },
                onBack = { currentPage = SettingsPage.MAIN }
            )
            SettingsPage.CUSTOMIZE_KEYBOARD -> CustomizeKeyboardScreen(
                prefs = prefs,
                viewModel = viewModel,
                onBack = { currentPage = SettingsPage.KEYBOARD_GESTURES }
            )
        }
    }

    appearanceSheetTab?.let { initialTab ->
        TerminalAppearanceSheet(
            selectedThemeId = prefs.defaultThemeId,
            selectedFontId = prefs.terminalFontId,
            fontSizeSp = prefs.terminalFontSizeSp,
            cursorStyle = prefs.cursorStyle,
            cursorBlink = prefs.cursorBlink,
            initialTab = initialTab,
            onSelectTheme = { viewModel.setDefaultTheme(it) },
            onSelectFont = { viewModel.setTerminalFont(it) },
            onFontSizeChange = { viewModel.setFontSize(it) },
            onCursorStyleChange = { viewModel.setCursorStyle(it) },
            onCursorBlinkChange = { viewModel.setCursorBlink(it) },
            onDismiss = { appearanceSheetTab = null }
        )
    }

    if (showAutoLockDialog) {
        AutoLockTimeoutDialog(
            currentSeconds = prefs.autoLockSeconds,
            onSelect = { sec ->
                viewModel.setAutoLockSeconds(sec)
                showAutoLockDialog = false
            },
            onDismiss = { showAutoLockDialog = false }
        )
    }

    if (showPinDialog) {
        VaultPinSetupDialog(
            hasExistingPin = prefs.appPinHash.isNotBlank(),
            onSavePin = { pin ->
                viewModel.setAppPin(pin)
                showPinDialog = false
            },
            onRemovePin = {
                viewModel.clearAppPin()
                showPinDialog = false
            },
            onDismiss = { showPinDialog = false }
        )
    }

    if (showTempScreenshotDialog) {
        AlertDialog(
            onDismissRequest = { showTempScreenshotDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Temporarily Allow Screenshots", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Pause Screen Capture Protection for a short window, then re-lock automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                viewModel.allowScreenshotsForMinutes(5)
                                showTempScreenshotDialog = false
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) { Text("5 min") }
                        FilledTonalButton(
                            onClick = {
                                viewModel.allowScreenshotsForMinutes(15)
                                showTempScreenshotDialog = false
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) { Text("15 min") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTempScreenshotDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingExportUri?.let { uri ->
        PassphrasePromptDialog(
            title = "Export Backup",
            description = "Choose a passphrase (at least 6 characters) to protect your backup file.",
            confirmLabel = "Export",
            requireConfirmation = true,
            onDismiss = { pendingExportUri = null },
            onConfirm = { pass ->
                viewModel.exportVaultToUri(uri, pass)
                pendingExportUri = null
            }
        )
    }

    pendingImportUri?.let { uri ->
        PassphrasePromptDialog(
            title = "Restore Backup",
            description = "Enter the passphrase used when creating this backup file.",
            confirmLabel = "Restore",
            requireConfirmation = false,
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
            message = "This restores appearance, terminal font, cursor, gesture, and lock preferences to defaults. Your saved hosts, keys, and snippets will not be deleted.",
            confirmLabel = "Reset",
            onConfirm = { viewModel.resetPreferences() },
            onDismiss = { showResetConfirm = false }
        )
    }
}

@Composable
private fun MainSettingsDirectory(
    prefs: UserPreferences,
    appName: String,
    activeSessionCount: Int,
    deviceSupportsBiometric: Boolean,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onOpenColorSchemes: () -> Unit,
    onOpenTypography: () -> Unit,
    onOpenKeyboardGestures: () -> Unit,
    onCompressionChange: (Boolean) -> Unit,
    onAutoReconnectChange: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onDisconnectAll: () -> Unit,
    onBiometricLockChange: (Boolean) -> Unit,
    onOpenPinSetup: () -> Unit,
    onOpenAutoLockPicker: () -> Unit,
    onLockNow: () -> Unit,
    onScreenPrivacyChange: (Boolean) -> Unit,
    onOpenTempScreenshotAllow: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onImportSshConfig: () -> Unit,
    onExportSshConfig: () -> Unit,
    onReplayWelcome: () -> Unit,
    onRequestReset: () -> Unit
) {
    val activeScheme = remember(prefs.defaultThemeId) { TerminalThemes.byId(prefs.defaultThemeId) }
    val activeFont = remember(prefs.terminalFontId) { TerminalFontOption.fromId(prefs.terminalFontId) }
    val autoLockLabel = remember(prefs.autoLockSeconds) {
        autoLockOptions.firstOrNull { it.first == prefs.autoLockSeconds }?.second ?: "Immediately"
    }
    val hasPin = prefs.appPinHash.isNotBlank()
    val lockActive = (prefs.biometricLockEnabled && deviceSupportsBiometric) || hasPin

    Column(
        modifier = Modifier
            .fillMaxSize()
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

            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Appearance, terminal controls, connections & vault security",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(20.dp))

            // 1. APPEARANCE
            SectionHeading("Appearance", modifier = Modifier.padding(bottom = 8.dp))
            val appearanceCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 2 else 1
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = expressiveGroupShape(0, appearanceCount)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ExpressiveIconMedallion(
                                icon = Icons.Filled.Palette,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                size = 40.dp,
                                iconSize = 20.dp,
                                shape = CircleShape
                            )
                            Column {
                                Text(
                                    text = "App Theme",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Interface color mode",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        SegmentedPillBar(
                            items = AppThemeMode.entries.map { it.label },
                            selectedIndex = AppThemeMode.entries.indexOf(prefs.appThemeMode).coerceAtLeast(0),
                            onSelect = { idx -> onThemeModeChange(AppThemeMode.entries[idx]) },
                            testTagPrefix = "chip_theme"
                        )
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsToggleRow(
                        index = 1,
                        count = appearanceCount,
                        icon = Icons.Filled.ColorLens,
                        iconBg = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        title = "Dynamic Color",
                        subtitle = "Match Material You accents to your wallpaper",
                        checked = prefs.dynamicColorEnabled,
                        onCheckedChange = onDynamicColorChange
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // 2. TERMINAL
            SectionHeading("Terminal", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsNavigationRow(
                    index = 0,
                    count = 3,
                    leadingContent = { MiniSchemeSwatch(scheme = activeScheme) },
                    title = "Color Scheme",
                    subtitle = "${activeScheme.name} · ${TerminalThemes.allThemes.size} themes",
                    onClick = onOpenColorSchemes,
                    testTag = "btn_all_terminal_themes"
                )
                SettingsNavigationRow(
                    index = 1,
                    count = 3,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.FormatSize,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Typography & Cursor",
                    subtitle = "${activeFont.displayName} · ${prefs.terminalFontSizeSp.toInt()}sp · ${prefs.cursorStyle.label}",
                    onClick = onOpenTypography,
                    testTag = "btn_terminal_typography"
                )
                SettingsNavigationRow(
                    index = 2,
                    count = 3,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.Keyboard,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Keyboard, Gestures & Buffer",
                    subtitle = "Scrollback ${prefs.scrollbackLines}, volume keys, shake, bell & logs",
                    onClick = onOpenKeyboardGestures,
                    testTag = "btn_keyboard_gestures"
                )
            }

            Spacer(Modifier.height(22.dp))

            // 3. CONNECTIONS & RELIABILITY
            SectionHeading("Connections & Background", modifier = Modifier.padding(bottom = 8.dp))
            val connCount = if (activeSessionCount > 0) 4 else 3
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsToggleRow(
                    index = 0,
                    count = connCount,
                    icon = Icons.Filled.WifiProtectedSetup,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Auto-Reconnect on Network Change",
                    subtitle = "Recover dropped SSH sessions when switching Wi-Fi/5G",
                    checked = prefs.autoReconnectOnNetworkChange,
                    onCheckedChange = onAutoReconnectChange
                )
                SettingsToggleRow(
                    index = 1,
                    count = connCount,
                    icon = Icons.Filled.Compress,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Default SSH Compression",
                    subtitle = "Enable zlib compression on slow cellular links",
                    checked = prefs.defaultCompression,
                    onCheckedChange = onCompressionChange
                )
                SettingsNavigationRow(
                    index = 2,
                    count = connCount,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.BatteryChargingFull,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Battery Optimization",
                    subtitle = "Allow unrestricted background SSH & port tunnels",
                    onClick = onOpenBatterySettings,
                    testTag = "btn_battery_settings"
                )
                if (activeSessionCount > 0) {
                    SettingsNavigationRow(
                        index = 3,
                        count = connCount,
                        leadingContent = {
                            ExpressiveIconMedallion(
                                icon = Icons.Filled.PowerSettingsNew,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                size = 40.dp,
                                iconSize = 20.dp,
                                shape = CircleShape
                            )
                        },
                        title = "Disconnect All Active Sessions",
                        subtitle = "Close $activeSessionCount open terminal, SFTP & tunnel connections",
                        titleColor = MaterialTheme.colorScheme.error,
                        onClick = onDisconnectAll,
                        testTag = "btn_disconnect_all"
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // 4. SECURITY & PRIVACY
            SectionHeading("Security & Privacy", modifier = Modifier.padding(bottom = 8.dp))
            val secItemsCount = 3 + (if (lockActive) 2 else 0) + (if (prefs.screenPrivacyEnabled) 1 else 0)
            var secIdx = 0
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsToggleRow(
                    index = secIdx++,
                    count = secItemsCount,
                    icon = Icons.Filled.Fingerprint,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Biometric & Device Lock",
                    subtitle = if (deviceSupportsBiometric) {
                        "Require fingerprint, face, or device PIN on launch"
                    } else {
                        "Set up a screen lock in Android Settings or use App Passcode below"
                    },
                    checked = prefs.biometricLockEnabled && deviceSupportsBiometric,
                    enabled = deviceSupportsBiometric,
                    onCheckedChange = onBiometricLockChange
                )
                SettingsNavigationRow(
                    index = secIdx++,
                    count = secItemsCount,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.Pin,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "App Passcode",
                    subtitle = if (hasPin) "Passcode enabled — tap to change or remove"
                    else "Add a 4–6 digit passcode to lock the app",
                    trailingBadge = if (hasPin) "ON" else null,
                    onClick = onOpenPinSetup,
                    testTag = "btn_vault_pin"
                )
                if (lockActive) {
                    SettingsNavigationRow(
                        index = secIdx++,
                        count = secItemsCount,
                        leadingContent = {
                            ExpressiveIconMedallion(
                                icon = Icons.Filled.Timer,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                size = 40.dp,
                                iconSize = 20.dp,
                                shape = CircleShape
                            )
                        },
                        title = "Auto-Lock Timeout",
                        subtitle = autoLockLabel,
                        onClick = onOpenAutoLockPicker,
                        testTag = "btn_auto_lock_timeout"
                    )
                }
                SettingsToggleRow(
                    index = secIdx++,
                    count = secItemsCount,
                    icon = Icons.Filled.ScreenshotMonitor,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Screen Capture Protection",
                    subtitle = "Block screenshots & Recents previews",
                    checked = prefs.screenPrivacyEnabled,
                    onCheckedChange = onScreenPrivacyChange
                )
                if (prefs.screenPrivacyEnabled) {
                    val tempRemainingMin = ((prefs.screenshotAllowUntilMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
                    SettingsNavigationRow(
                        index = secIdx++,
                        count = secItemsCount,
                        leadingContent = {
                            ExpressiveIconMedallion(
                                icon = Icons.Filled.Timer,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                size = 40.dp,
                                iconSize = 20.dp,
                                shape = CircleShape
                            )
                        },
                        title = "Allow Screenshots Temporarily",
                        subtitle = if (tempRemainingMin > 0) "Active (~$tempRemainingMin min left)" else "Pause protection for 5 or 15 minutes",
                        onClick = onOpenTempScreenshotAllow,
                        testTag = "btn_temp_screenshot"
                    )
                }
                if (lockActive) {
                    SettingsNavigationRow(
                        index = secIdx++,
                        count = secItemsCount,
                        leadingContent = {
                            ExpressiveIconMedallion(
                                icon = Icons.Filled.Lock,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                size = 40.dp,
                                iconSize = 20.dp,
                                shape = CircleShape
                            )
                        },
                        title = "Lock $appName Now",
                        subtitle = "Lock the app immediately",
                        onClick = onLockNow,
                        testTag = "btn_lock_now"
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // 5. BACKUP & IMPORT
            SectionHeading("Backup & Import", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsNavigationRow(
                    index = 0,
                    count = 6,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.Upload,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Export Encrypted Backup",
                    subtitle = "Save hosts, keys & snippets (.tvault)",
                    onClick = onExportBackup,
                    testTag = "btn_export_vault"
                )
                SettingsNavigationRow(
                    index = 1,
                    count = 6,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.Download,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Restore from Backup",
                    subtitle = "Decrypt and merge a .tvault file",
                    onClick = onImportBackup,
                    testTag = "btn_import_vault"
                )
                SettingsNavigationRow(
                    index = 2,
                    count = 6,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.Terminal,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Import OpenSSH Config",
                    subtitle = "Parse hosts from a ~/.ssh/config file",
                    onClick = onImportSshConfig,
                    testTag = "btn_import_ssh_config"
                )
                SettingsNavigationRow(
                    index = 3,
                    count = 6,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.Description,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Export OpenSSH Config",
                    subtitle = "Generate a standard ~/.ssh/config file",
                    onClick = onExportSshConfig,
                    testTag = "btn_export_ssh_config"
                )
                SettingsNavigationRow(
                    index = 4,
                    count = 6,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.WavingHand,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Replay Welcome Guide",
                    subtitle = "Reopen interactive setup & theme picker",
                    onClick = onReplayWelcome,
                    testTag = "btn_replay_welcome"
                )
                SettingsNavigationRow(
                    index = 5,
                    count = 6,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.RestartAlt,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Reset App Preferences",
                    subtitle = "Restore theme, font & gesture defaults",
                    titleColor = MaterialTheme.colorScheme.error,
                    onClick = onRequestReset,
                    testTag = "btn_reset_preferences"
                )
            }

            Spacer(Modifier.height(22.dp))

            // 6. ABOUT FOOTER CARD
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF081327)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_splash_mark),
                            contentDescription = appName,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = appName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "SSH • SFTP • Terminal",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun KeyboardGesturesSubScreen(
    prefs: UserPreferences,
    viewModel: TermiVaultViewModel,
    onOpenCustomizeKeyboard: () -> Unit,
    onBack: () -> Unit
) {
    var showScrollbackDialog by remember { mutableStateOf(false) }
    var showVolUpDialog by remember { mutableStateOf(false) }
    var showVolDownDialog by remember { mutableStateOf(false) }
    var showShakeDialog by remember { mutableStateOf(false) }
    var showCustomKeysDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("btn_settings_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Settings",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = "Keyboard, Gestures & Buffer",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(Modifier.height(14.dp))

            SectionHeading("Touch & Gestures", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsToggleRow(
                    index = 0,
                    count = 5,
                    icon = Icons.Filled.TouchApp,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Double-Tap for Tab",
                    subtitle = "Autocomplete commands with a quick double-tap",
                    checked = prefs.doubleTapTabEnabled,
                    onCheckedChange = { viewModel.setDoubleTapTab(it) }
                )
                SettingsToggleRow(
                    index = 1,
                    count = 5,
                    icon = Icons.Filled.OpenWith,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Long-Press Trackpad",
                    subtitle = "Hold and drag anywhere on terminal to move cursor",
                    checked = prefs.gestureTrackpadEnabled,
                    onCheckedChange = { viewModel.setGestureTrackpad(it) }
                )
                SettingsToggleRow(
                    index = 2,
                    count = 5,
                    icon = Icons.Filled.Pinch,
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    title = "Pinch-to-Zoom",
                    subtitle = "Resize terminal text using two fingers",
                    checked = prefs.pinchZoomEnabled,
                    onCheckedChange = { viewModel.setPinchZoom(it) }
                )
                SettingsToggleRow(
                    index = 3,
                    count = 5,
                    icon = Icons.Filled.ScreenLockPortrait,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Keep Screen On",
                    subtitle = "Prevent sleep while an active terminal is open",
                    checked = prefs.keepScreenOn,
                    onCheckedChange = { viewModel.setKeepScreenOn(it) }
                )
                SettingsToggleRow(
                    index = 4,
                    count = 5,
                    icon = Icons.Filled.Keyboard,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Legacy Backspace (Ctrl+H)",
                    subtitle = "Send ^H (0x08) instead of DEL (0x7F) for legacy shells",
                    checked = prefs.legacyBackspace,
                    onCheckedChange = { viewModel.setLegacyBackspace(it) }
                )
            }

            Spacer(Modifier.height(22.dp))

            SectionHeading("Hardware Keys & Ribbon", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsNavigationRow(
                    index = 0,
                    count = 5,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.Keyboard,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Customize Extra Keyboard Bar",
                    subtitle = "Reorder key groups, toggle signals, tmux & F-keys",
                    onClick = onOpenCustomizeKeyboard,
                    testTag = "btn_customize_keyboard"
                )
                SettingsNavigationRow(
                    index = 1,
                    count = 5,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.VolumeUp,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Volume Up Action",
                    subtitle = prefs.volumeUpAction.label,
                    onClick = { showVolUpDialog = true }
                )
                SettingsNavigationRow(
                    index = 2,
                    count = 5,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.VolumeUp,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Volume Down Action",
                    subtitle = prefs.volumeDownAction.label,
                    onClick = { showVolDownDialog = true }
                )
                SettingsNavigationRow(
                    index = 3,
                    count = 5,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.Smartphone,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Shake Device Action",
                    subtitle = prefs.shakeAction.label,
                    onClick = { showShakeDialog = true }
                )
                SettingsNavigationRow(
                    index = 4,
                    count = 5,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.Tune,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Custom Extra-Key Symbols",
                    subtitle = prefs.customExtraKeys.ifBlank { "Default (|, ~, /, -, _, :, &&, >, {})" },
                    onClick = { showCustomKeysDialog = true }
                )
            }

            Spacer(Modifier.height(22.dp))

            SectionHeading("Feedback & Alerts", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsToggleRow(
                    index = 0,
                    count = 3,
                    icon = Icons.Filled.Vibration,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Extra Keyboard Haptics",
                    subtitle = "Tactile pulse on Esc, Tab, Ctrl, and arrow keys",
                    checked = prefs.hapticFeedback,
                    onCheckedChange = { viewModel.setHapticFeedback(it) }
                )
                SettingsToggleRow(
                    index = 1,
                    count = 3,
                    icon = Icons.Filled.NotificationsActive,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Audible Terminal Bell",
                    subtitle = "Play a short notification tone on terminal alerts",
                    checked = prefs.audibleBell,
                    onCheckedChange = { viewModel.setAudibleBell(it) }
                )
                SettingsToggleRow(
                    index = 2,
                    count = 3,
                    icon = Icons.Filled.Vibration,
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    title = "Vibrate on Terminal Bell",
                    subtitle = "Brief haptic buzz when remote emits BEL (\\a)",
                    checked = prefs.bellVibration,
                    onCheckedChange = { viewModel.setBellVibration(it) }
                )
            }

            Spacer(Modifier.height(22.dp))

            SectionHeading("Buffer, History & Recording", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsNavigationRow(
                    index = 0,
                    count = 3,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.Speed,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Scrollback Buffer Size",
                    subtitle = "${prefs.scrollbackLines} lines per session",
                    onClick = { showScrollbackDialog = true }
                )
                SettingsToggleRow(
                    index = 1,
                    count = 3,
                    icon = Icons.Filled.Description,
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    title = "Auto-Record Session Logs",
                    subtitle = "Save closed terminal transcripts under Logs",
                    checked = prefs.autoRecordLogs,
                    onCheckedChange = { viewModel.setAutoRecordLogs(it) }
                )
                SettingsNavigationRow(
                    index = 2,
                    count = 3,
                    leadingContent = {
                        ExpressiveIconMedallion(
                            icon = Icons.Filled.DeleteSweep,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shape = CircleShape
                        )
                    },
                    title = "Clear Command History",
                    subtitle = "Delete saved command autocomplete history",
                    titleColor = MaterialTheme.colorScheme.error,
                    onClick = { viewModel.clearCommandHistory() }
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    if (showScrollbackDialog) {
        OptionRadioDialog(
            title = "Scrollback Buffer Size",
            options = scrollbackOptions,
            selectedValue = prefs.scrollbackLines,
            onSelect = {
                viewModel.setScrollbackLines(it)
                showScrollbackDialog = false
            },
            onDismiss = { showScrollbackDialog = false }
        )
    }

    if (showVolUpDialog) {
        OptionRadioDialog(
            title = "Volume Up Key Action",
            options = HardwareKeyAction.entries.map { it to it.label },
            selectedValue = prefs.volumeUpAction,
            onSelect = {
                viewModel.setVolumeUpAction(it)
                showVolUpDialog = false
            },
            onDismiss = { showVolUpDialog = false }
        )
    }

    if (showVolDownDialog) {
        OptionRadioDialog(
            title = "Volume Down Key Action",
            options = HardwareKeyAction.entries.map { it to it.label },
            selectedValue = prefs.volumeDownAction,
            onSelect = {
                viewModel.setVolumeDownAction(it)
                showVolDownDialog = false
            },
            onDismiss = { showVolDownDialog = false }
        )
    }

    if (showShakeDialog) {
        OptionRadioDialog(
            title = "Shake Gesture Action",
            options = ShakeAction.entries.map { it to it.label },
            selectedValue = prefs.shakeAction,
            onSelect = {
                viewModel.setShakeAction(it)
                showShakeDialog = false
            },
            onDismiss = { showShakeDialog = false }
        )
    }

    if (showCustomKeysDialog) {
        var text by remember { mutableStateOf(prefs.customExtraKeys) }
        AlertDialog(
            onDismissRequest = { showCustomKeysDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Custom Extra-Key Symbols", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter space-separated tokens to show on the terminal shortcut ribbon (leave empty for defaults).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Tokens (e.g. ~ / | - _ : . && $)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setCustomExtraKeys(text.trim())
                        showCustomKeysDialog = false
                    },
                    shape = CircleShape
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCustomKeysDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun <T> OptionRadioDialog(
    title: String,
    options: List<Pair<T, String>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                options.forEach { (value, label) ->
                    val selected = selectedValue == value
                    Surface(
                        onClick = { onSelect(value) },
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected, onClick = { onSelect(value) })
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) { Text("Close") }
        }
    )
}

@Composable
private fun VaultPinSetupDialog(
    hasExistingPin: Boolean,
    onSavePin: (String) -> Unit,
    onRemovePin: () -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    val valid = pin.length in 4..6 && pin == confirmPin

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                if (hasExistingPin) "Manage Passcode" else "Set App Passcode",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Choose a 4 to 6 digit passcode to lock the app on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                    label = { Text("New PIN (4–6 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter(Char::isDigit).take(6) },
                    label = { Text("Confirm PIN") },
                    isError = confirmPin.isNotEmpty() && confirmPin != pin,
                    supportingText = {
                        if (confirmPin.isNotEmpty() && confirmPin != pin) Text("PINs do not match")
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (hasExistingPin) {
                    OutlinedButton(
                        onClick = onRemovePin,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Remove Existing PIN", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSavePin(pin) },
                enabled = valid,
                shape = CircleShape
            ) { Text("Save PIN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MiniSchemeSwatch(scheme: TerminalColorScheme) {
    Surface(
        color = scheme.background,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.size(40.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(scheme.foreground.copy(alpha = 0.9f))
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(scheme.ansiColors.getOrElse(2) { scheme.cursor })
                )
                Box(
                    modifier = Modifier
                        .weight(0.6f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(scheme.ansiColors.getOrElse(4) { scheme.foreground })
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(scheme.cursor)
            )
        }
    }
}

@Composable
private fun SettingsNavigationRow(
    index: Int,
    count: Int,
    leadingContent: @Composable () -> Unit,
    title: String,
    subtitle: String,
    trailingBadge: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = expressiveGroupShape(index, count),
        modifier = Modifier
            .fillMaxWidth()
            .let { mod -> if (testTag != null) mod.testTag(testTag) else mod }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            leadingContent()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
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
            if (!trailingBadge.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CircleShape
                ) {
                    Text(
                        text = trailingBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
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

@Composable
private fun SettingsToggleRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { if (enabled) onCheckedChange(!checked) },
        enabled = enabled,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = expressiveGroupShape(index, count)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.55f)
                .padding(horizontal = 16.dp, vertical = 13.dp),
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
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun AutoLockTimeoutDialog(
    currentSeconds: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    OptionRadioDialog(
        title = "Auto-Lock Timeout",
        options = autoLockOptions,
        selectedValue = currentSeconds,
        onSelect = onSelect,
        onDismiss = onDismiss
    )
}

@Composable
private fun PassphrasePromptDialog(
    title: String,
    description: String,
    confirmLabel: String,
    requireConfirmation: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    val tooShort = passphrase.isNotEmpty() && passphrase.length < 6
    val mismatch = requireConfirmation && confirmPassphrase.isNotEmpty() && confirmPassphrase != passphrase
    val isValid = passphrase.length >= 6 && (!requireConfirmation || confirmPassphrase == passphrase)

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
                    isError = tooShort,
                    supportingText = {
                        if (tooShort) Text("Must be at least 6 characters")
                    },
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
                if (requireConfirmation) {
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        label = { Text("Confirm Passphrase") },
                        isError = mismatch,
                        supportingText = {
                            if (mismatch) Text("Passphrases do not match")
                        },
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(passphrase) },
                enabled = isValid,
                shape = CircleShape
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, shape = CircleShape) { Text("Cancel") } }
    )
}
