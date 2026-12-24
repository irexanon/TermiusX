package com.termiusx

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.preferences.HardwareKeyAction
import com.termiusx.data.preferences.ShakeAction
import com.termiusx.monitor.ServerConnStatus
import com.termiusx.ssh.SshConfigParser
import com.termiusx.terminal.SessionStatus
import com.termiusx.terminal.TerminalTabState
import com.termiusx.ui.MainDestination
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.VaultCategory
import com.termiusx.ui.components.AnimatedHostIconBadge
import com.termiusx.ui.monitor.ServerDetailScreen
import com.termiusx.ui.monitor.ServerMonitorScreen
import com.termiusx.ui.onboarding.WelcomeOnboardingScreen
import com.termiusx.ui.security.BiometricLockOverlay
import com.termiusx.ui.security.HostKeyVerificationDialog
import com.termiusx.ui.security.KeyboardInteractiveDialog
import com.termiusx.ui.settings.SettingsScreen
import com.termiusx.ui.sftp.SftpScreen
import com.termiusx.ui.terminal.TerminalWorkspaceScreen
import com.termiusx.ui.theme.HostIconStyle
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultTheme
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.TerminalThemes
import com.termiusx.ui.theme.rememberReducedMotion
import com.termiusx.ui.vaults.VaultsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class MainActivity : FragmentActivity() {

    private val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.BIOMETRIC_WEAK or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL

    private val latestIntent = MutableStateFlow<Intent?>(null)
    private var volumeKeyHandler: ((Int) -> Boolean)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        latestIntent.value = intent
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            val viewModel: TermiVaultViewModel = viewModel()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val incomingIntent by latestIntent.collectAsStateWithLifecycle()
            var terminalDarkBarOverride by remember { mutableStateOf<Boolean?>(null) }
            val resolvedDarkBars = terminalDarkBarOverride ?: true

            LaunchedEffect(resolvedDarkBars) {
                val style = if (resolvedDarkBars) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            TermiVaultTheme(
                dynamicColor = prefs.dynamicColorEnabled
            ) {
                val deviceSupportsAuth = remember {
                    BiometricManager.from(this).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
                }
                var biometricError by remember { mutableStateOf<String?>(null) }

                fun launchBiometricPrompt() {
                    if (!deviceSupportsAuth) {
                        if (prefs.appPinHash.isBlank()) viewModel.unlockVault()
                        return
                    }
                    biometricError = null
                    val appLabel = getString(R.string.app_name)
                    val executor = ContextCompat.getMainExecutor(this)
                    val prompt = BiometricPrompt(
                        this,
                        executor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                biometricError = null
                                viewModel.unlockVault()
                            }

                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                val isUserCancel = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                                    errorCode == BiometricPrompt.ERROR_CANCELED
                                biometricError = if (isUserCancel) null else errString.toString()
                            }

                            override fun onAuthenticationFailed() {
                                biometricError = "Authentication not recognized. Try again."
                            }
                        }
                    )
                    val promptInfo = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock $appLabel")
                        .setSubtitle("Verify your identity to continue")
                        .setAllowedAuthenticators(authenticators)
                        .build()
                    prompt.authenticate(promptInfo)
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    TermiVaultAppRoot(
                        viewModel = viewModel,
                        incomingIntent = incomingIntent,
                        onConsumeIntent = { latestIntent.value = null },
                        deviceSupportsAuth = deviceSupportsAuth,
                        biometricError = biometricError,
                        onRequestUnlock = { launchBiometricPrompt() },
                        onTerminalDarkBarOverride = { terminalDarkBarOverride = it },
                        onScreenPrivacyChanged = { enabled ->
                            if (enabled) {
                                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                            } else {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                            }
                        },
                        onKeepScreenOnChanged = { enabled ->
                            if (enabled) {
                                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            } else {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            }
                        },
                        onRegisterVolumeHandler = { handler -> volumeKeyHandler = handler }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        latestIntent.value = intent
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (volumeKeyHandler?.invoke(keyCode) == true) {
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}

@Composable
private fun TermiVaultAppRoot(
    viewModel: TermiVaultViewModel,
    incomingIntent: Intent?,
    onConsumeIntent: () -> Unit,
    deviceSupportsAuth: Boolean,
    biometricError: String?,
    onRequestUnlock: () -> Unit,
    onTerminalDarkBarOverride: (Boolean?) -> Unit,
    onScreenPrivacyChanged: (Boolean) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onRegisterVolumeHandler: (((Int) -> Boolean)?) -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val preferencesLoaded by viewModel.preferencesLoaded.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val keychain by viewModel.keychain.collectAsStateWithLifecycle()
    val portForwards by viewModel.portForwards.collectAsStateWithLifecycle()
    val snippets by viewModel.snippets.collectAsStateWithLifecycle()
    val knownHosts by viewModel.knownHosts.collectAsStateWithLifecycle()
    val sessionLogs by viewModel.sessionLogs.collectAsStateWithLifecycle()
    val pendingShareUri by viewModel.pendingShareUri.collectAsStateWithLifecycle()
    val terminalTabs by viewModel.sessionManager.terminalTabs.collectAsStateWithLifecycle()
    val activeTerminalTabId by viewModel.sessionManager.activeTerminalTabId.collectAsStateWithLifecycle()
    val sftpTabs by viewModel.sessionManager.sftpTabs.collectAsStateWithLifecycle()
    val monitorStates by viewModel.sessionManager.serverMonitor.states.collectAsStateWithLifecycle()
    val hostKeyPrompt by viewModel.sessionManager.hostKeyPrompt.collectAsStateWithLifecycle()
    val kbiPrompt by viewModel.sessionManager.keyboardInteractivePrompt.collectAsStateWithLifecycle()

    val appName = stringResource(R.string.app_name)
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var currentDestinationName by rememberSaveable { mutableStateOf(MainDestination.HOSTS.name) }
    var isTerminalFullscreen by rememberSaveable { mutableStateOf(false) }
    var isSftpOverlayOpen by rememberSaveable { mutableStateOf(false) }
    var isMonitorOverlayOpen by rememberSaveable { mutableStateOf(false) }
    var monitorDetailHostId by rememberSaveable { mutableStateOf<Long?>(null) }
    var monitorOpenedFromDetailOnly by rememberSaveable { mutableStateOf(false) }
    val monitorDetailHost = remember(monitorDetailHostId, hosts) {
        monitorDetailHostId?.let { id -> hosts.firstOrNull { it.id == id } }
    }
    val currentDestination = remember(currentDestinationName) {
        runCatching { MainDestination.valueOf(currentDestinationName) }.getOrDefault(MainDestination.HOSTS)
    }

    fun navigateTo(dest: MainDestination) {
        isSftpOverlayOpen = false
        isMonitorOverlayOpen = false
        monitorDetailHostId = null
        currentDestinationName = dest.name
    }

    fun openTerminalFullscreen() {
        isSftpOverlayOpen = false
        isMonitorOverlayOpen = false
        monitorDetailHostId = null
        isTerminalFullscreen = true
        currentDestinationName = MainDestination.CONNECTIONS.name
    }

    fun openSftpOverlay() {
        isTerminalFullscreen = false
        isMonitorOverlayOpen = false
        monitorDetailHostId = null
        isSftpOverlayOpen = true
    }

    fun openMonitorOverlay() {
        isTerminalFullscreen = false
        isSftpOverlayOpen = false
        monitorDetailHostId = null
        monitorOpenedFromDetailOnly = false
        isMonitorOverlayOpen = true
    }

    fun openMonitorForHost(host: HostEntity, fromDashboard: Boolean) {
        isTerminalFullscreen = false
        isSftpOverlayOpen = false
        monitorDetailHostId = host.id
        monitorOpenedFromDetailOnly = !fromDashboard
        isMonitorOverlayOpen = true
    }

    fun closeMonitorDetail() {
        if (monitorOpenedFromDetailOnly) {
            isMonitorOverlayOpen = false
            monitorDetailHostId = null
            monitorOpenedFromDetailOnly = false
        } else {
            monitorDetailHostId = null
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(terminalTabs.isEmpty()) {
        if (terminalTabs.isEmpty()) {
            isTerminalFullscreen = false
        }
    }

    val isActiveTerminalScreen = currentDestination == MainDestination.CONNECTIONS &&
        isTerminalFullscreen &&
        !isSftpOverlayOpen &&
        !isMonitorOverlayOpen &&
        terminalTabs.isNotEmpty()
    val activeTermTab = terminalTabs.firstOrNull { it.id == activeTerminalTabId } ?: terminalTabs.lastOrNull()
    val activeTermScheme = TerminalThemes.byId(activeTermTab?.themeId ?: prefs.defaultThemeId)
    val activeHostIconStyle = remember(activeTermTab?.hostId, hosts) {
        val h = hosts.firstOrNull { it.id == activeTermTab?.hostId }
        HostIconStyle.fromId(h?.osIcon)
    }

    val keyboardController = LocalSoftwareKeyboardController.current

    // Deep links, launcher shortcuts & Share-to-SFTP (gated until preferences load and vault unlocks)
    LaunchedEffect(incomingIntent, preferencesLoaded, isLocked) {
        val intent = incomingIntent ?: return@LaunchedEffect
        if (!preferencesLoaded || isLocked) return@LaunchedEffect
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri ->
                    SshConfigParser.parseDeepLinkUri(uri)?.let { parsed ->
                        val spec = "${parsed.username}@${parsed.address}:${parsed.port}"
                        viewModel.setPendingQuickConnect(spec)
                        navigateTo(MainDestination.CONNECTIONS)
                    }
                }
            }
            Intent.ACTION_SEND -> {
                val sharedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (sharedUri != null) {
                    viewModel.setPendingShareUri(sharedUri)
                }
            }
            "com.termiusx.action.QUICK_CONNECT",
            "com.termiusx.ACTION_QUICK_CONNECT" -> {
                viewModel.setPendingQuickConnect("")
                navigateTo(MainDestination.CONNECTIONS)
            }
            "com.termiusx.action.LOCAL_SHELL",
            "com.termiusx.ACTION_LOCAL_SHELL" -> {
                viewModel.sessionManager.openLocalShell(prefs.defaultThemeId, prefs.autoRecordLogs)
                openTerminalFullscreen()
            }
        }
        onConsumeIntent()
    }

    LaunchedEffect(isActiveTerminalScreen, activeTermScheme.id) {
        if (isActiveTerminalScreen) {
            onTerminalDarkBarOverride(activeTermScheme.background.luminance() < 0.5f)
        } else {
            onTerminalDarkBarOverride(null)
        }
    }

    LaunchedEffect(prefs.keepScreenOn, isActiveTerminalScreen) {
        onKeepScreenOnChanged(prefs.keepScreenOn && isActiveTerminalScreen)
    }

    LaunchedEffect(preferencesLoaded, prefs.biometricLockEnabled, prefs.appPinHash, deviceSupportsAuth) {
        if (preferencesLoaded) {
            viewModel.evaluateInitialLock(prefs.biometricLockEnabled, prefs.appPinHash.isNotBlank(), deviceSupportsAuth)
        }
    }

    LaunchedEffect(prefs.screenPrivacyEnabled, prefs.screenshotAllowUntilMs) {
        if (!prefs.screenPrivacyEnabled) {
            onScreenPrivacyChanged(false)
        } else {
            val remaining = prefs.screenshotAllowUntilMs - System.currentTimeMillis()
            if (remaining > 0L) {
                onScreenPrivacyChanged(false)
                delay(remaining)
                onScreenPrivacyChanged(true)
            } else {
                onScreenPrivacyChanged(true)
            }
        }
    }

    // Terminal bell: audible tone + haptic vibration
    DisposableEffect(prefs.audibleBell, prefs.bellVibration) {
        val generator = if (prefs.audibleBell) {
            runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60) }.getOrNull()
        } else null
        viewModel.sessionManager.onBellCallback = {
            if (prefs.audibleBell) {
                runCatching { generator?.startTone(ToneGenerator.TONE_PROP_BEEP, 80) }
            }
            if (prefs.bellVibration) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                        vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            vib?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            vib?.vibrate(45)
                        }
                    }
                }
            }
        }
        onDispose {
            viewModel.sessionManager.onBellCallback = {}
            runCatching { generator?.release() }
        }
    }

    // Hardware Volume Key remapping while on active terminal
    DisposableEffect(isActiveTerminalScreen, activeTermTab?.id, terminalTabs.size, prefs.volumeUpAction, prefs.volumeDownAction, prefs.terminalFontSizeSp) {
        if (!isActiveTerminalScreen || (prefs.volumeUpAction == HardwareKeyAction.NONE && prefs.volumeDownAction == HardwareKeyAction.NONE)) {
            onRegisterVolumeHandler(null)
        } else {
            onRegisterVolumeHandler { keyCode ->
                val action = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) prefs.volumeUpAction else prefs.volumeDownAction
                val tabId = activeTermTab?.id ?: return@onRegisterVolumeHandler false
                when (action) {
                    HardwareKeyAction.NONE -> false
                    HardwareKeyAction.ESC -> { viewModel.sessionManager.sendToTerminal(tabId, "\u001B"); true }
                    HardwareKeyAction.TAB -> { viewModel.sessionManager.sendToTerminal(tabId, "\t"); true }
                    HardwareKeyAction.CTRL -> { viewModel.sessionManager.sendToTerminal(tabId, "\u0003"); true }
                    HardwareKeyAction.FONT_UP -> { viewModel.setFontSize((prefs.terminalFontSizeSp + 1f).coerceAtMost(24f)); true }
                    HardwareKeyAction.FONT_DOWN -> { viewModel.setFontSize((prefs.terminalFontSizeSp - 1f).coerceAtLeast(8f)); true }
                    HardwareKeyAction.PAGE_UP -> { viewModel.sessionManager.sendToTerminal(tabId, "\u001B[5~"); true }
                    HardwareKeyAction.PAGE_DOWN -> { viewModel.sessionManager.sendToTerminal(tabId, "\u001B[6~"); true }
                    HardwareKeyAction.CLOSE -> { viewModel.sessionManager.closeTerminalTab(tabId); true }
                    HardwareKeyAction.HIDE -> { isTerminalFullscreen = false; true }
                    HardwareKeyAction.NEXT_TAB -> {
                        if (terminalTabs.size > 1) {
                            val idx = terminalTabs.indexOfFirst { it.id == tabId }.coerceAtLeast(0)
                            val next = terminalTabs[(idx + 1) % terminalTabs.size]
                            viewModel.sessionManager.selectTerminalTab(next.id)
                        }
                        true
                    }
                    HardwareKeyAction.PREV_TAB -> {
                        if (terminalTabs.size > 1) {
                            val idx = terminalTabs.indexOfFirst { it.id == tabId }.coerceAtLeast(0)
                            val prev = terminalTabs[(idx - 1 + terminalTabs.size) % terminalTabs.size]
                            viewModel.sessionManager.selectTerminalTab(prev.id)
                        }
                        true
                    }
                }
            }
        }
        onDispose { onRegisterVolumeHandler(null) }
    }

    // Shake Gesture detector while on active terminal
    DisposableEffect(isActiveTerminalScreen, activeTermTab?.id, terminalTabs.size, prefs.shakeAction, prefs.terminalFontSizeSp) {
        if (!isActiveTerminalScreen || prefs.shakeAction == ShakeAction.NONE) {
            onDispose { }
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            var lastShakeMs = 0L
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values[0] / SensorManager.GRAVITY_EARTH
                    val y = event.values[1] / SensorManager.GRAVITY_EARTH
                    val z = event.values[2] / SensorManager.GRAVITY_EARTH
                    val gForce = sqrt(x * x + y * y + z * z)
                    val now = System.currentTimeMillis()
                    if (gForce > 2.6f && now - lastShakeMs > 1200L) {
                        lastShakeMs = now
                        val tabId = activeTermTab?.id ?: return
                        when (prefs.shakeAction) {
                            ShakeAction.CLEAR -> viewModel.sessionManager.sendToTerminal(tabId, "\u000C")
                            ShakeAction.TOGGLE_BROADCAST -> viewModel.sessionManager.toggleBroadcastModeForAll()
                            ShakeAction.HIDE_KEYBOARD -> {
                                keyboardController?.hide()
                            }
                            ShakeAction.FONT_UP -> viewModel.setFontSize((prefs.terminalFontSizeSp + 1f).coerceAtMost(24f))
                            ShakeAction.FONT_DOWN -> viewModel.setFontSize((prefs.terminalFontSizeSp - 1f).coerceAtLeast(8f))
                            ShakeAction.CLOSE -> viewModel.sessionManager.closeTerminalTab(tabId)
                            ShakeAction.HIDE -> isTerminalFullscreen = false
                            ShakeAction.PAGE_UP -> viewModel.sessionManager.sendToTerminal(tabId, "\u001B[5~")
                            ShakeAction.PAGE_DOWN -> viewModel.sessionManager.sendToTerminal(tabId, "\u001B[6~")
                            ShakeAction.NEXT_TAB -> {
                                if (terminalTabs.size > 1) {
                                    val idx = terminalTabs.indexOfFirst { it.id == tabId }.coerceAtLeast(0)
                                    viewModel.sessionManager.selectTerminalTab(terminalTabs[(idx + 1) % terminalTabs.size].id)
                                }
                            }
                            ShakeAction.PREV_TAB -> {
                                if (terminalTabs.size > 1) {
                                    val idx = terminalTabs.indexOfFirst { it.id == tabId }.coerceAtLeast(0)
                                    viewModel.sessionManager.selectTerminalTab(terminalTabs[(idx - 1 + terminalTabs.size) % terminalTabs.size].id)
                                }
                            }
                            ShakeAction.NONE -> Unit
                        }
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (accel != null) {
                sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose { sm?.unregisterListener(listener) }
        }
    }

    LaunchedEffect(isLocked) {
        if (isLocked && prefs.biometricLockEnabled && deviceSupportsAuth) {
            onRequestUnlock()
        }
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    DisposableEffect(lifecycleOwner, deviceSupportsAuth) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded(deviceSupportsAuth)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!preferencesLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    if (!prefs.hasCompletedOnboarding) {
        Box(modifier = Modifier.fillMaxSize()) {
            WelcomeOnboardingScreen(
                viewModel = viewModel,
                onFinish = { viewModel.completeOnboarding() }
            )
            if (isLocked) {
                BiometricLockOverlay(
                    authError = biometricError,
                    hasPin = prefs.appPinHash.isNotBlank(),
                    biometricAvailable = prefs.biometricLockEnabled && deviceSupportsAuth,
                    onUnlockClick = onRequestUnlock,
                    onVerifyPin = { viewModel.verifyPinAsync(it) }
                )
            }
        }
        return
    }

    if (drawerState.isOpen) {
        BackHandler { scope.launch { drawerState.close() } }
    } else if (isMonitorOverlayOpen) {
        BackHandler {
            if (monitorDetailHost != null) closeMonitorDetail()
            else {
                isMonitorOverlayOpen = false
                monitorDetailHostId = null
            }
        }
    } else if (isSftpOverlayOpen) {
        BackHandler { isSftpOverlayOpen = false }
    } else if (isActiveTerminalScreen) {
        BackHandler { isTerminalFullscreen = false }
    } else if (currentDestination != MainDestination.HOSTS) {
        BackHandler { navigateTo(MainDestination.HOSTS) }
    }

    val drawerItemColors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
        unselectedContainerColor = Color.Transparent,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurface
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isExpanded = maxWidth >= 600.dp
        val chromeInsets = if (isActiveTerminalScreen) {
            WindowInsets(0)
        } else {
            WindowInsets.systemBars.union(WindowInsets.displayCutout)
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isActiveTerminalScreen && (currentDestination == MainDestination.HOSTS || isSftpOverlayOpen || (isMonitorOverlayOpen && monitorDetailHost == null) || drawerState.isOpen),
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    drawerContentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(296.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_splash_mark),
                                    contentDescription = appName,
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "SSH & SFTP Client",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )

                        DrawerSectionLabel("WORKSPACE")

                        // Hosts
                        run {
                            val selected = !isSftpOverlayOpen && !isMonitorOverlayOpen && currentDestination == MainDestination.HOSTS && selectedCategory == VaultCategory.HOSTS
                            DrawerMenuEntry(
                                label = VaultCategory.HOSTS.label,
                                icon = Icons.Filled.Dns,
                                count = hosts.size,
                                selected = selected,
                                colors = drawerItemColors,
                                testTag = "drawer_hosts",
                                onClick = {
                                    viewModel.selectCategory(VaultCategory.HOSTS)
                                    navigateTo(MainDestination.HOSTS)
                                    scope.launch { drawerState.close() }
                                }
                            )
                        }

                        // SFTP directly in side drawer
                        DrawerMenuEntry(
                            label = "SFTP",
                            icon = Icons.Filled.FolderOpen,
                            count = sftpTabs.size,
                            selected = isSftpOverlayOpen,
                            colors = drawerItemColors,
                            testTag = "drawer_sftp",
                            onClick = {
                                scope.launch { drawerState.close() }
                                openSftpOverlay()
                            }
                        )

                        // Server Monitor directly in side drawer
                        DrawerMenuEntry(
                            label = "Monitor",
                            icon = Icons.Filled.MonitorHeart,
                            count = monitorStates.values.count { it.status == ServerConnStatus.ONLINE },
                            selected = isMonitorOverlayOpen,
                            colors = drawerItemColors,
                            testTag = "drawer_monitor",
                            onClick = {
                                scope.launch { drawerState.close() }
                                openMonitorOverlay()
                            }
                        )

                        val secondaryWorkspaceItems = listOf(
                            Triple(VaultCategory.KEYCHAIN, Icons.Filled.VpnKey, keychain.size),
                            Triple(VaultCategory.PORT_FORWARDING, Icons.Filled.Router, portForwards.size),
                            Triple(VaultCategory.SNIPPETS, Icons.Filled.Code, snippets.size)
                        )

                        secondaryWorkspaceItems.forEach { (category, icon, count) ->
                            val selected = !isSftpOverlayOpen && !isMonitorOverlayOpen && currentDestination == MainDestination.HOSTS && selectedCategory == category
                            DrawerMenuEntry(
                                label = category.label,
                                icon = icon,
                                count = count,
                                selected = selected,
                                colors = drawerItemColors,
                                testTag = "drawer_${category.name.lowercase()}",
                                onClick = {
                                    viewModel.selectCategory(category)
                                    navigateTo(MainDestination.HOSTS)
                                    scope.launch { drawerState.close() }
                                }
                            )
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )

                        DrawerSectionLabel("ADVANCED")

                        val advancedItems = listOf(
                            Triple(VaultCategory.LOGS, Icons.Filled.Description, sessionLogs.size),
                            Triple(VaultCategory.KNOWN_HOSTS, Icons.Filled.Shield, knownHosts.size)
                        )

                        advancedItems.forEach { (category, icon, count) ->
                            val selected = !isSftpOverlayOpen && !isMonitorOverlayOpen && currentDestination == MainDestination.HOSTS && selectedCategory == category
                            DrawerMenuEntry(
                                label = category.label,
                                icon = icon,
                                count = count,
                                selected = selected,
                                colors = drawerItemColors,
                                testTag = "drawer_${category.name.lowercase()}",
                                onClick = {
                                    viewModel.selectCategory(category)
                                    navigateTo(MainDestination.HOSTS)
                                    scope.launch { drawerState.close() }
                                }
                            )
                        }

                        if ((prefs.biometricLockEnabled && deviceSupportsAuth) || prefs.appPinHash.isNotBlank()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                            NavigationDrawerItem(
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    viewModel.lockVaultNow()
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Lock $appName",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                colors = drawerItemColors,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                                    .testTag("drawer_lock_vault")
                            )
                        }
                    }
                }
            }
        ) {
            if (isExpanded) {
                Scaffold(
                    containerColor = if (isActiveTerminalScreen) activeTermScheme.background else MaterialTheme.colorScheme.background,
                    contentWindowInsets = chromeInsets,
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.imePadding()
                        )
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        if (!isSftpOverlayOpen && !isMonitorOverlayOpen) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = if (isActiveTerminalScreen) {
                                    Modifier
                                        .fillMaxHeight()
                                        .systemBarsPadding()
                                } else {
                                    Modifier.fillMaxHeight()
                                }
                            ) {
                                MainDestination.entries.forEach { dest ->
                                    val selected = currentDestination == dest
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            if (dest == MainDestination.HOSTS) {
                                                if (currentDestination == MainDestination.HOSTS && selectedCategory != VaultCategory.HOSTS) {
                                                    viewModel.selectCategory(VaultCategory.HOSTS)
                                                }
                                            } else if (dest == MainDestination.CONNECTIONS) {
                                                isTerminalFullscreen = false
                                            }
                                            navigateTo(dest)
                                        },
                                        icon = {
                                            DestinationIcon(
                                                dest = dest,
                                                selected = selected,
                                                terminalTabs = terminalTabs,
                                                hosts = hosts,
                                                activeTab = activeTermTab,
                                                activeHostIconStyle = activeHostIconStyle
                                            )
                                        },
                                        label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_${dest.route}")
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            MainBodyContent(
                                isSftpOverlayOpen = isSftpOverlayOpen,
                                isMonitorOverlayOpen = isMonitorOverlayOpen,
                                monitorDetailHost = monitorDetailHost,
                                destination = currentDestination,
                                viewModel = viewModel,
                                isExpandedScreen = true,
                                deviceSupportsAuth = deviceSupportsAuth,
                                isTerminalFullscreen = isTerminalFullscreen,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onCloseSftp = { isSftpOverlayOpen = false },
                                onOpenSftp = { openSftpOverlay() },
                                onCloseMonitor = {
                                    isMonitorOverlayOpen = false
                                    monitorDetailHostId = null
                                },
                                onOpenMonitorDetail = { host -> openMonitorForHost(host, fromDashboard = true) },
                                onOpenMonitorFromHost = { host -> openMonitorForHost(host, fromDashboard = false) },
                                onCloseMonitorDetail = { closeMonitorDetail() },
                                onOpenTerminalFullscreen = { openTerminalFullscreen() },
                                onExitTerminalFullscreen = { isTerminalFullscreen = false }
                            )
                        }
                    }
                }
            } else {
                Scaffold(
                    containerColor = if (isActiveTerminalScreen) activeTermScheme.background else MaterialTheme.colorScheme.background,
                    contentWindowInsets = chromeInsets,
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.imePadding()
                        )
                    },
                    bottomBar = {
                        AnimatedVisibility(
                            visible = !isActiveTerminalScreen && !isSftpOverlayOpen && !isMonitorOverlayOpen,
                            enter = slideInVertically(
                                spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMedium)
                            ) { it } + fadeIn(tween(180)),
                            exit = slideOutVertically(tween(150)) { it } + fadeOut(tween(120))
                        ) {
                            Column {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    thickness = 0.5.dp
                                )
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    MainDestination.entries.forEach { dest ->
                                        val selected = currentDestination == dest
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                if (dest == MainDestination.HOSTS) {
                                                    if (currentDestination == MainDestination.HOSTS && selectedCategory != VaultCategory.HOSTS) {
                                                        viewModel.selectCategory(VaultCategory.HOSTS)
                                                    }
                                                } else if (dest == MainDestination.CONNECTIONS) {
                                                    isTerminalFullscreen = false
                                                }
                                                navigateTo(dest)
                                            },
                                            icon = {
                                                DestinationIcon(
                                                    dest = dest,
                                                    selected = selected,
                                                    terminalTabs = terminalTabs,
                                                    hosts = hosts,
                                                    activeTab = activeTermTab,
                                                    activeHostIconStyle = activeHostIconStyle
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = dest.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag("nav_${dest.route}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        MainBodyContent(
                            isSftpOverlayOpen = isSftpOverlayOpen,
                            isMonitorOverlayOpen = isMonitorOverlayOpen,
                            monitorDetailHost = monitorDetailHost,
                            destination = currentDestination,
                            viewModel = viewModel,
                            isExpandedScreen = false,
                            deviceSupportsAuth = deviceSupportsAuth,
                            isTerminalFullscreen = isTerminalFullscreen,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onCloseSftp = { isSftpOverlayOpen = false },
                            onOpenSftp = { openSftpOverlay() },
                            onCloseMonitor = {
                                isMonitorOverlayOpen = false
                                monitorDetailHostId = null
                            },
                            onOpenMonitorDetail = { host -> openMonitorForHost(host, fromDashboard = true) },
                            onOpenMonitorFromHost = { host -> openMonitorForHost(host, fromDashboard = false) },
                            onCloseMonitorDetail = { closeMonitorDetail() },
                            onOpenTerminalFullscreen = { openTerminalFullscreen() },
                            onExitTerminalFullscreen = { isTerminalFullscreen = false }
                        )
                    }
                }
            }
        }

        // Share-to-SFTP picker dialog
        pendingShareUri?.let { uri ->
            val sshHosts = remember(hosts) {
                hosts.filter { it.protocol == ConnectionProtocol.SSH.name || it.protocol == ConnectionProtocol.RESILIENT_SSH.name }
            }
            AlertDialog(
                onDismissRequest = { viewModel.setPendingShareUri(null) },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(24.dp),
                title = { Text("Upload Shared File via SFTP", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (sftpTabs.isNotEmpty()) {
                            Text("Active SFTP Sessions", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            sftpTabs.forEach { tab ->
                                Surface(
                                    onClick = {
                                        viewModel.sessionManager.enqueueSftpUpload(tab.id, uri)
                                        viewModel.setPendingShareUri(null)
                                        openSftpOverlay()
                                        viewModel.postMessage("Uploading to ${tab.hostLabel}:${tab.currentPath}")
                                    },
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(tab.hostLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(tab.currentPath, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        if (sshHosts.isNotEmpty()) {
                            Text("Open New SFTP & Upload", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            sshHosts.forEach { host ->
                                Surface(
                                    onClick = {
                                        viewModel.openSftpForHost(host, pendingUploadUri = uri)
                                        viewModel.setPendingShareUri(null)
                                        openSftpOverlay()
                                        viewModel.postMessage("Connecting SFTP to ${host.label.ifBlank { host.address }}…")
                                    },
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(host.label.ifBlank { host.address }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("${host.username.ifBlank { "root" }}@${host.address}", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        if (sftpTabs.isEmpty() && sshHosts.isEmpty()) {
                            Text("Save an SSH host first to upload files via SFTP.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.setPendingShareUri(null) }) { Text("Cancel") }
                }
            )
        }

        hostKeyPrompt?.let { prompt ->
            HostKeyVerificationDialog(
                prompt = prompt,
                onDecision = { trusted -> viewModel.sessionManager.resolveHostKeyPrompt(trusted) }
            )
        }

        kbiPrompt?.let { prompt ->
            KeyboardInteractiveDialog(
                prompt = prompt,
                onSubmit = { answers -> viewModel.sessionManager.resolveKeyboardInteractivePrompt(answers) },
                onCancel = { viewModel.sessionManager.resolveKeyboardInteractivePrompt(null) }
            )
        }

        if (!preferencesLoaded) {
            // Prevent sensitive vault contents from flashing before persisted lock preferences load
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
        } else if (isLocked) {
            BiometricLockOverlay(
                authError = biometricError,
                hasPin = prefs.appPinHash.isNotBlank(),
                biometricAvailable = prefs.biometricLockEnabled && deviceSupportsAuth,
                onUnlockClick = onRequestUnlock,
                onVerifyPin = { viewModel.verifyPinAsync(it) }
            )
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelSmall,
        letterSpacing = 0.9.sp,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
    )
}

@Composable
private fun DrawerMenuEntry(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int,
    selected: Boolean,
    colors: androidx.compose.material3.NavigationDrawerItemColors,
    testTag: String,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        },
        badge = {
            if (count > 0) {
                Surface(
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "$count",
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        },
        colors = colors,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .testTag(testTag)
    )
}

private sealed interface MainViewStage {
    data class Tab(val destination: MainDestination) : MainViewStage
    data object Sftp : MainViewStage
    data object Monitor : MainViewStage
    data class MonitorDetail(val hostId: Long) : MainViewStage
}

@Composable
private fun MainBodyContent(
    isSftpOverlayOpen: Boolean,
    isMonitorOverlayOpen: Boolean,
    monitorDetailHost: HostEntity?,
    destination: MainDestination,
    viewModel: TermiVaultViewModel,
    isExpandedScreen: Boolean,
    deviceSupportsAuth: Boolean,
    isTerminalFullscreen: Boolean,
    onOpenDrawer: () -> Unit,
    onCloseSftp: () -> Unit,
    onOpenSftp: () -> Unit,
    onCloseMonitor: () -> Unit,
    onOpenMonitorDetail: (HostEntity) -> Unit,
    onOpenMonitorFromHost: (HostEntity) -> Unit,
    onCloseMonitorDetail: () -> Unit,
    onOpenTerminalFullscreen: () -> Unit,
    onExitTerminalFullscreen: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val stage: MainViewStage = when {
        isMonitorOverlayOpen && monitorDetailHost != null -> MainViewStage.MonitorDetail(monitorDetailHost.id)
        isMonitorOverlayOpen -> MainViewStage.Monitor
        isSftpOverlayOpen -> MainViewStage.Sftp
        else -> MainViewStage.Tab(destination)
    }

    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(140)) togetherWith fadeOut(tween(110))
            } else {
                val springSpatial = spring<androidx.compose.ui.unit.IntOffset>(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow
                )
                val springScale = spring<Float>(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMedium
                )
                when {
                    initialState is MainViewStage.Tab && targetState is MainViewStage.Tab -> {
                        val forward = (targetState as MainViewStage.Tab).destination.ordinal >
                            (initialState as MainViewStage.Tab).destination.ordinal
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(springSpatial) { it / 8 * dir } +
                            scaleIn(springScale, initialScale = 0.98f) +
                            fadeIn(tween(200)))
                            .togetherWith(
                                slideOutHorizontally(tween(160)) { -it / 10 * dir } +
                                    scaleOut(tween(160), targetScale = 0.98f) +
                                    fadeOut(tween(140))
                            )
                    }
                    targetState is MainViewStage.MonitorDetail -> {
                        (slideInHorizontally(springSpatial) { it / 4 } +
                            scaleIn(springScale, initialScale = 0.96f) +
                            fadeIn(tween(220)))
                            .togetherWith(
                                slideOutHorizontally(tween(180)) { -it / 8 } + fadeOut(tween(140))
                            )
                    }
                    initialState is MainViewStage.MonitorDetail -> {
                        (slideInHorizontally(springSpatial) { -it / 6 } + fadeIn(tween(200)))
                            .togetherWith(
                                slideOutHorizontally(tween(180)) { it / 4 } +
                                    scaleOut(tween(160), targetScale = 0.96f) +
                                    fadeOut(tween(140))
                            )
                    }
                    targetState is MainViewStage.Sftp || targetState is MainViewStage.Monitor -> {
                        (slideInHorizontally(springSpatial) { it / 6 } +
                            fadeIn(tween(220)))
                            .togetherWith(
                                slideOutHorizontally(tween(180)) { -it / 8 } + fadeOut(tween(140))
                            )
                    }
                    initialState is MainViewStage.Sftp || initialState is MainViewStage.Monitor -> {
                        (slideInHorizontally(springSpatial) { -it / 8 } + fadeIn(tween(200)))
                            .togetherWith(
                                slideOutHorizontally(tween(180)) { it / 6 } + fadeOut(tween(140))
                            )
                    }
                    else -> {
                        (slideInHorizontally(springSpatial) { it / 8 } + fadeIn(tween(200)))
                            .togetherWith(
                                slideOutHorizontally(tween(160)) { -it / 8 } + fadeOut(tween(140))
                            )
                    }
                }
            }
        },
        label = "m3_expressive_workspace_stage",
        modifier = Modifier.fillMaxSize()
    ) { currentStage ->
        when (currentStage) {
            is MainViewStage.MonitorDetail -> {
                val host = monitorDetailHost
                if (host != null) {
                    ServerDetailScreen(
                        host = host,
                        viewModel = viewModel,
                        onBack = onCloseMonitorDetail,
                        onOpenSsh = { h ->
                            viewModel.connectHost(h, forceNewTab = false)
                            onOpenTerminalFullscreen()
                        },
                        onOpenSftp = { h ->
                            viewModel.openSftpForHost(h)
                            onOpenSftp()
                        },
                        onOpenSnippets = {
                            viewModel.selectCategory(VaultCategory.SNIPPETS)
                            onCloseMonitor()
                        }
                    )
                }
            }
            MainViewStage.Monitor -> ServerMonitorScreen(
                viewModel = viewModel,
                onBack = onCloseMonitor,
                onOpenHostDetail = onOpenMonitorDetail,
                onOpenSsh = { host ->
                    viewModel.connectHost(host, forceNewTab = false)
                    onOpenTerminalFullscreen()
                },
                onOpenSftp = { host ->
                    viewModel.openSftpForHost(host)
                    onOpenSftp()
                }
            )
            MainViewStage.Sftp -> SftpScreen(
                viewModel = viewModel,
                onBack = onCloseSftp,
                onOpenTerminalWorkspace = onOpenTerminalFullscreen
            )
            is MainViewStage.Tab -> when (currentStage.destination) {
                MainDestination.HOSTS -> VaultsScreen(
                    viewModel = viewModel,
                    isExpandedScreen = isExpandedScreen,
                    onOpenDrawer = onOpenDrawer,
                    onOpenTerminalWorkspace = onOpenTerminalFullscreen,
                    onOpenSftpWorkspace = onOpenSftp,
                    onOpenMonitor = onOpenMonitorFromHost
                )
                MainDestination.CONNECTIONS -> TerminalWorkspaceScreen(
                    viewModel = viewModel,
                    isFullscreen = isTerminalFullscreen,
                    onEnterFullscreen = onOpenTerminalFullscreen,
                    onExitFullscreen = onExitTerminalFullscreen,
                    onOpenSftpWorkspace = onOpenSftp
                )
                MainDestination.SETTINGS -> SettingsScreen(
                    viewModel = viewModel,
                    deviceSupportsBiometric = deviceSupportsAuth
                )
            }
        }
    }
}

@Composable
private fun DestinationIcon(
    dest: MainDestination,
    selected: Boolean,
    terminalTabs: List<TerminalTabState>,
    hosts: List<com.termiusx.data.local.HostEntity>,
    activeTab: TerminalTabState?,
    activeHostIconStyle: HostIconStyle
) {
    val extras = TermiVaultThemeExtras
    val reducedMotion = rememberReducedMotion()
    val iconScale by animateFloatAsState(
        targetValue = if (selected && !reducedMotion) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_icon_scale_${dest.route}"
    )
    Box(modifier = Modifier.scale(iconScale), contentAlignment = Alignment.Center) {
    when (dest) {
        MainDestination.HOSTS -> {
            Icon(
                imageVector = Icons.Filled.Dns,
                contentDescription = dest.label,
                modifier = Modifier.size(22.dp)
            )
        }
        MainDestination.CONNECTIONS -> {
            if (terminalTabs.size >= 2) {
                val secondTab = terminalTabs.lastOrNull { it.id != activeTab?.id } ?: terminalTabs[1]
                val secondStyle = HostIconStyle.fromId(hosts.firstOrNull { it.id == secondTab.hostId }?.osIcon)
                val firstBorder = when (activeTab?.status) {
                    SessionStatus.CONNECTED -> extras.statusConnected
                    SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> extras.statusConnecting
                    SessionStatus.ERROR -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                }
                val secondBorder = when (secondTab.status) {
                    SessionStatus.CONNECTED -> extras.statusConnected
                    SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> extras.statusConnecting
                    SessionStatus.ERROR -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((-4).dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .border(1.4.dp, firstBorder, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = activeHostIconStyle.icon,
                            contentDescription = dest.label,
                            tint = firstBorder,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .border(1.4.dp, secondBorder, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = secondStyle.icon,
                            contentDescription = null,
                            tint = secondBorder,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            } else if (activeTab != null) {
                val iconTint = when (activeTab.status) {
                    SessionStatus.CONNECTED -> extras.statusConnected
                    SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> extras.statusConnecting
                    SessionStatus.ERROR -> MaterialTheme.colorScheme.error
                    SessionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                }
                AnimatedHostIconBadge(
                    icon = activeHostIconStyle.icon,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = iconTint,
                    status = activeTab.status,
                    size = 20.dp,
                    iconSize = 13.dp,
                    cornerRadius = 5.dp,
                    ringStrokeWidth = 1.6.dp,
                    ringGap = 1.2.dp
                )
            } else {
                val stroke = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.6.dp, stroke.copy(alpha = 0.85f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = dest.label,
                        tint = stroke,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        MainDestination.SETTINGS -> {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = dest.label,
                modifier = Modifier.size(22.dp)
            )
        }
    }
    }
}
