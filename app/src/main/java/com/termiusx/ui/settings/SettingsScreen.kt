package com.termiusx.ui.settings

import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pinch
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.BuildConfig
import com.termiusx.R
import com.termiusx.data.preferences.AppThemeMode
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
    KEYBOARD_GESTURES
}

private val autoLockOptions = listOf(
    0 to "Immediately",
    60 to "After 1 minute",
    300 to "After 5 minutes",
    -1 to "On app launch only"
)

@Composable
fun SettingsScreen(
    viewModel: TermiVaultViewModel,
    deviceSupportsBiometric: Boolean
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val appName = stringResource(R.string.app_name)
    var currentPage by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showAutoLockDialog by remember { mutableStateOf(false) }
    var appearanceSheetTab by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = currentPage != SettingsPage.MAIN) {
        currentPage = SettingsPage.MAIN
    }

    val exportCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        pendingExportUri = uri
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingImportUri = uri
    }

    AnimatedContent(
        targetState = currentPage,
        transitionSpec = {
            if (targetState == SettingsPage.KEYBOARD_GESTURES) {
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
                deviceSupportsBiometric = deviceSupportsBiometric,
                onThemeModeChange = { viewModel.setAppThemeMode(it) },
                onDynamicColorChange = { viewModel.setDynamicColor(it) },
                onOpenColorSchemes = { appearanceSheetTab = 0 },
                onOpenTypography = { appearanceSheetTab = 1 },
                onOpenKeyboardGestures = { currentPage = SettingsPage.KEYBOARD_GESTURES },
                onBiometricLockChange = { viewModel.setBiometricLock(it) },
                onOpenAutoLockPicker = { showAutoLockDialog = true },
                onLockNow = { viewModel.lockVaultNow() },
                onScreenPrivacyChange = { viewModel.setScreenPrivacy(it) },
                onExportBackup = { exportCreator.launch("vault_backup.tvault") },
                onImportBackup = { importPicker.launch(arrayOf("*/*")) },
                onRequestReset = { showResetConfirm = true }
            )
            SettingsPage.KEYBOARD_GESTURES -> KeyboardGesturesSubScreen(
                prefs = prefs,
                viewModel = viewModel,
                onBack = { currentPage = SettingsPage.MAIN }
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

    pendingExportUri?.let { uri ->
        PassphrasePromptDialog(
            title = "Encrypt Vault Backup",
            description = "Choose a strong passphrase (at least 6 characters) to encrypt your .tvault backup file.",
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
            title = "Restore Vault Backup",
            description = "Enter the passphrase used when creating this .tvault backup.",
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
    deviceSupportsBiometric: Boolean,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onOpenColorSchemes: () -> Unit,
    onOpenTypography: () -> Unit,
    onOpenKeyboardGestures: () -> Unit,
    onBiometricLockChange: (Boolean) -> Unit,
    onOpenAutoLockPicker: () -> Unit,
    onLockNow: () -> Unit,
    onScreenPrivacyChange: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRequestReset: () -> Unit
) {
    val activeScheme = remember(prefs.defaultThemeId) { TerminalThemes.byId(prefs.defaultThemeId) }
    val activeFont = remember(prefs.terminalFontId) { TerminalFontOption.fromId(prefs.terminalFontId) }
    val enabledGestureCount = remember(prefs) {
        listOf(
            prefs.hapticFeedback,
            prefs.doubleTapTabEnabled,
            prefs.gestureTrackpadEnabled,
            prefs.pinchZoomEnabled,
            prefs.audibleBell,
            prefs.autoRecordLogs
        ).count { it }
    }
    val autoLockLabel = remember(prefs.autoLockSeconds) {
        autoLockOptions.firstOrNull { it.first == prefs.autoLockSeconds }?.second ?: "Immediately"
    }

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

            // Clean studio header
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Appearance, terminal behavior, and vault security",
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

            // 2. TERMINAL (Clean drill-down summary rows — zero raw inline clutter)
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
                    title = "Keyboard & Gestures",
                    subtitle = "Touch controls, haptics, bell & logging",
                    trailingBadge = "$enabledGestureCount/6 on",
                    onClick = onOpenKeyboardGestures,
                    testTag = "btn_keyboard_gestures"
                )
            }

            Spacer(Modifier.height(22.dp))

            // 3. SECURITY & PRIVACY
            SectionHeading("Security & Privacy", modifier = Modifier.padding(bottom = 8.dp))
            val lockActive = prefs.biometricLockEnabled && deviceSupportsBiometric
            val secCount = if (lockActive) 4 else 2
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsToggleRow(
                    index = 0,
                    count = secCount,
                    icon = Icons.Filled.Fingerprint,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Biometric & Device Lock",
                    subtitle = if (deviceSupportsBiometric) {
                        "Require fingerprint, face, or PIN on launch"
                    } else {
                        "Set up a device screen lock in Android Settings"
                    },
                    checked = lockActive,
                    enabled = deviceSupportsBiometric,
                    onCheckedChange = onBiometricLockChange
                )
                if (lockActive) {
                    SettingsNavigationRow(
                        index = 1,
                        count = secCount,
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
                    index = if (lockActive) 2 else 1,
                    count = secCount,
                    icon = Icons.Filled.ScreenshotMonitor,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Screen Capture Protection",
                    subtitle = "Block screenshots & Recents previews",
                    checked = prefs.screenPrivacyEnabled,
                    onCheckedChange = onScreenPrivacyChange
                )
                if (lockActive) {
                    SettingsNavigationRow(
                        index = 3,
                        count = secCount,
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
                        subtitle = "Immediately lock your encrypted vault",
                        onClick = onLockNow,
                        testTag = "btn_lock_now"
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // 4. VAULT & DATA
            SectionHeading("Vault & Data", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsNavigationRow(
                    index = 0,
                    count = 3,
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
                    count = 3,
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
                    subtitle = "Decrypt and import a .tvault file",
                    onClick = onImportBackup,
                    testTag = "btn_import_vault"
                )
                SettingsNavigationRow(
                    index = 2,
                    count = 3,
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

            // 5. ABOUT FOOTER CARD (Branded vector mark)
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
                            .background(Color(0xFF0E1422)),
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
                            text = "Local Encrypted SSH • SFTP • Terminal",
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
    onBack: () -> Unit
) {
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
                    text = "Keyboard & Gestures",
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
                    count = 3,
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
                    count = 3,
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
                    count = 3,
                    icon = Icons.Filled.Pinch,
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    title = "Pinch-to-Zoom",
                    subtitle = "Resize terminal text using two fingers",
                    checked = prefs.pinchZoomEnabled,
                    onCheckedChange = { viewModel.setPinchZoom(it) }
                )
            }

            Spacer(Modifier.height(22.dp))

            SectionHeading("Feedback & Alerts", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsToggleRow(
                    index = 0,
                    count = 2,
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
                    count = 2,
                    icon = Icons.Filled.NotificationsActive,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Audible Terminal Bell",
                    subtitle = "Play a short notification tone on terminal alerts",
                    checked = prefs.audibleBell,
                    onCheckedChange = { viewModel.setAudibleBell(it) }
                )
            }

            Spacer(Modifier.height(22.dp))

            SectionHeading("Session Recording", modifier = Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingsToggleRow(
                    index = 0,
                    count = 1,
                    icon = Icons.Filled.Description,
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    title = "Auto-Record Session Logs",
                    subtitle = "Save closed terminal transcripts under Logs",
                    checked = prefs.autoRecordLogs,
                    onCheckedChange = { viewModel.setAutoRecordLogs(it) }
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Auto-Lock Timeout", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                autoLockOptions.forEach { (seconds, label) ->
                    val selected = currentSeconds == seconds
                    Surface(
                        onClick = { onSelect(seconds) },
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
                            RadioButton(selected = selected, onClick = { onSelect(seconds) })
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
