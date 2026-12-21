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
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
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
import com.termiusx.data.preferences.AppThemeMode
import com.termiusx.data.preferences.HardwareKeyAction
import com.termiusx.data.preferences.ShakeAction
import com.termiusx.ssh.SshConfigParser
import com.termiusx.ui.MainDestination
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.VaultCategory
import com.termiusx.ui.onboarding.WelcomeOnboardingScreen
import com.termiusx.ui.security.BiometricLockOverlay
import com.termiusx.ui.security.HostKeyVerificationDialog
import com.termiusx.ui.security.KeyboardInteractiveDialog
import com.termiusx.ui.settings.SettingsScreen
import com.termiusx.ui.sftp.SftpScreen
import com.termiusx.ui.terminal.TerminalWorkspaceScreen
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultTheme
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
            val systemDark = isSystemInDarkTheme()
            val effectiveDark = when (prefs.appThemeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> systemDark
            }
            var terminalDarkBarOverride by remember { mutableStateOf<Boolean?>(null) }
            val resolvedDarkBars = terminalDarkBarOverride ?: effectiveDark

            LaunchedEffect(resolvedDarkBars) {
                val style = if (resolvedDarkBars) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            TermiVaultTheme(
                themeMode = prefs.appThemeMode,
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
    val hostKeyPrompt by viewModel.sessionManager.hostKeyPrompt.collectAsStateWithLifecycle()
    val kbiPrompt by viewModel.sessionManager.keyboardInteractivePrompt.collectAsStateWithLifecycle()

    val appName = stringResource(R.string.app_name)
    var currentDestinationName by rememberSaveable { mutableStateOf(MainDestination.VAULTS.name) }
    var isTerminalFullscreen by rememberSaveable { mutableStateOf(false) }
    val currentDestination = remember(currentDestinationName) {
        runCatching { MainDestination.valueOf(currentDestinationName) }.getOrDefault(MainDestination.VAULTS)
    }
    fun navigateTo(dest: MainDestination) { currentDestinationName = dest.name }
    fun openTerminalFullscreen() {
        isTerminalFullscreen = true
        navigateTo(MainDestination.TERMINAL)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(terminalTabs.isEmpty()) {
        if (terminalTabs.isEmpty()) {
            isTerminalFullscreen = false
        }
    }
    val isActiveTerminalScreen = currentDestination == MainDestination.TERMINAL && isTerminalFullscreen && terminalTabs.isNotEmpty()
    val activeTermTab = terminalTabs.firstOrNull { it.id == activeTerminalTabId } ?: terminalTabs.lastOrNull()
    val activeTermScheme = com.termiusx.ui.theme.TerminalThemes.byId(activeTermTab?.themeId ?: prefs.defaultThemeId)

    // Process deep links (ssh://, telnet://), launcher shortcuts, and Share-to-SFTP intents
    LaunchedEffect(incomingIntent) {
        val intent = incomingIntent ?: return@LaunchedEffect
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri ->
                    SshConfigParser.parseDeepLinkUri(uri)?.let { parsed ->
                        val spec = "${parsed.username}@${parsed.address}:${parsed.port}"
                        viewModel.setPendingQuickConnect(spec)
                        viewModel.selectCategory(VaultCategory.HOSTS)
                        navigateTo(MainDestination.VAULTS)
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
            "com.termiusx.ACTION_QUICK_CONNECT" -> {
                viewModel.selectCategory(VaultCategory.HOSTS)
                viewModel.setPendingQuickConnect("")
                navigateTo(MainDestination.VAULTS)
            }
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

    LaunchedEffect(prefs.biometricLockEnabled, prefs.appPinHash, deviceSupportsAuth) {
        viewModel.evaluateInitialLock(prefs.biometricLockEnabled, prefs.appPinHash.isNotBlank(), deviceSupportsAuth)
    }

    // FLAG_SECURE with timed temporary screenshot allow window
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
    DisposableEffect(isActiveTerminalScreen, activeTermTab?.id, prefs.volumeUpAction, prefs.volumeDownAction, prefs.terminalFontSizeSp) {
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
                }
            }
        }
        onDispose { onRegisterVolumeHandler(null) }
    }

    // Optional Shake Gesture detector while on active terminal
    DisposableEffect(isActiveTerminalScreen, activeTermTab?.id, prefs.shakeAction) {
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
                            ShakeAction.HIDE_KEYBOARD -> viewModel.postMessage("Shake detected")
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
                    onVerifyPin = { viewModel.verifyPinAndUnlock(it) }
                )
            }
        }
        return
    }

    if (drawerState.isOpen) {
        BackHandler { scope.launch { drawerState.close() } }
    } else if (isActiveTerminalScreen) {
        BackHandler { isTerminalFullscreen = false }
    } else if (currentDestination != MainDestination.VAULTS) {
        BackHandler { navigateTo(MainDestination.VAULTS) }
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

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = currentDestination == MainDestination.VAULTS || drawerState.isOpen,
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
                                    .background(Color(0xFF081327)),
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

                        val primaryItems = listOf(
                            Triple(VaultCategory.HOSTS, Icons.Filled.Dns, hosts.size),
                            Triple(VaultCategory.KEYCHAIN, Icons.Filled.VpnKey, keychain.size),
                            Triple(VaultCategory.PORT_FORWARDING, Icons.Filled.Router, portForwards.size),
                            Triple(VaultCategory.SNIPPETS, Icons.Filled.Code, snippets.size)
                        )

                        primaryItems.forEach { (category, icon, count) ->
                            val selected = currentDestination == MainDestination.VAULTS && selectedCategory == category
                            NavigationDrawerItem(
                                selected = selected,
                                onClick = {
                                    viewModel.selectCategory(category)
                                    navigateTo(MainDestination.VAULTS)
                                    scope.launch { drawerState.close() }
                                },
                                icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                label = {
                                    Text(
                                        text = category.label,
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
                                colors = drawerItemColors,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                                    .testTag("drawer_${category.name.lowercase()}")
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
                            val selected = currentDestination == MainDestination.VAULTS && selectedCategory == category
                            NavigationDrawerItem(
                                selected = selected,
                                onClick = {
                                    viewModel.selectCategory(category)
                                    navigateTo(MainDestination.VAULTS)
                                    scope.launch { drawerState.close() }
                                },
                                icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                label = {
                                    Text(
                                        text = category.label,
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
                                colors = drawerItemColors,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                                    .testTag("drawer_${category.name.lowercase()}")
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
            val chromeInsets = if (isActiveTerminalScreen) {
                WindowInsets(0)
            } else {
                WindowInsets.systemBars.union(WindowInsets.displayCutout)
            }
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
                                        if (dest == MainDestination.TERMINAL) {
                                            isTerminalFullscreen = false
                                        }
                                        navigateTo(dest)
                                    },
                                    icon = { DestinationIcon(dest, selected, terminalTabs.size, sftpTabs.size) },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            DestinationContent(
                                destination = currentDestination,
                                viewModel = viewModel,
                                isExpandedScreen = true,
                                deviceSupportsAuth = deviceSupportsAuth,
                                isTerminalFullscreen = isTerminalFullscreen,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onNavigate = { navigateTo(it) },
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
                        if (!isActiveTerminalScreen) {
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
                                                if (dest == MainDestination.TERMINAL) {
                                                    isTerminalFullscreen = false
                                                }
                                                navigateTo(dest)
                                            },
                                            icon = { DestinationIcon(dest, selected, terminalTabs.size, sftpTabs.size) },
                                            label = {
                                                Text(
                                                    text = dest.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
                        DestinationContent(
                            destination = currentDestination,
                            viewModel = viewModel,
                            isExpandedScreen = false,
                            deviceSupportsAuth = deviceSupportsAuth,
                            isTerminalFullscreen = isTerminalFullscreen,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onNavigate = { navigateTo(it) },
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
                shape = RoundedCornerShape(28.dp),
                title = { Text("Upload Shared File via SFTP", style = MaterialTheme.typography.headlineSmall) },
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
                                        navigateTo(MainDestination.SFTP)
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
                                        val tabId = viewModel.openSftpForHost(host)
                                        viewModel.setPendingShareUri(null)
                                        navigateTo(MainDestination.SFTP)
                                        scope.launch {
                                            delay(1500)
                                            viewModel.sessionManager.enqueueSftpUpload(tabId, uri)
                                        }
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

        if (isLocked) {
            BiometricLockOverlay(
                authError = biometricError,
                hasPin = prefs.appPinHash.isNotBlank(),
                biometricAvailable = prefs.biometricLockEnabled && deviceSupportsAuth,
                onUnlockClick = onRequestUnlock,
                onVerifyPin = { viewModel.verifyPinAndUnlock(it) }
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
private fun DestinationContent(
    destination: MainDestination,
    viewModel: TermiVaultViewModel,
    isExpandedScreen: Boolean,
    deviceSupportsAuth: Boolean,
    isTerminalFullscreen: Boolean,
    onOpenDrawer: () -> Unit,
    onNavigate: (MainDestination) -> Unit,
    onOpenTerminalFullscreen: () -> Unit,
    onExitTerminalFullscreen: () -> Unit
) {
    when (destination) {
        MainDestination.VAULTS -> VaultsScreen(
            viewModel = viewModel,
            isExpandedScreen = isExpandedScreen,
            onOpenDrawer = onOpenDrawer,
            onOpenTerminalWorkspace = onOpenTerminalFullscreen,
            onOpenSftpWorkspace = { onNavigate(MainDestination.SFTP) }
        )
        MainDestination.TERMINAL -> TerminalWorkspaceScreen(
            viewModel = viewModel,
            isFullscreen = isTerminalFullscreen,
            onEnterFullscreen = onOpenTerminalFullscreen,
            onExitFullscreen = onExitTerminalFullscreen,
            onOpenSftpWorkspace = { onNavigate(MainDestination.SFTP) }
        )
        MainDestination.SFTP -> SftpScreen(
            viewModel = viewModel,
            onOpenTerminalWorkspace = onOpenTerminalFullscreen
        )
        MainDestination.SETTINGS -> SettingsScreen(
            viewModel = viewModel,
            deviceSupportsBiometric = deviceSupportsAuth
        )
    }
}

@Composable
private fun DestinationIcon(
    dest: MainDestination,
    selected: Boolean,
    terminalCount: Int,
    sftpCount: Int
) {
    val icon = when (dest) {
        MainDestination.VAULTS -> if (selected) Icons.Filled.Dns else Icons.Outlined.Dns
        MainDestination.TERMINAL -> if (selected) Icons.Filled.Terminal else Icons.Outlined.Terminal
        MainDestination.SFTP -> if (selected) Icons.Filled.FolderOpen else Icons.Outlined.FolderOpen
        MainDestination.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    }
    val count = when (dest) {
        MainDestination.TERMINAL -> terminalCount
        MainDestination.SFTP -> sftpCount
        else -> 0
    }
    if (count > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text("$count", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        ) {
            Icon(icon, contentDescription = dest.label)
        }
    } else {
        Icon(icon, contentDescription = dest.label)
    }
}
