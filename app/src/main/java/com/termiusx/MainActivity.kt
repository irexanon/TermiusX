package com.termiusx

import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.termiusx.data.preferences.AppThemeMode
import com.termiusx.ui.MainDestination
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.VaultCategory
import com.termiusx.ui.components.ExpressiveSplashReveal
import com.termiusx.ui.security.BiometricLockOverlay
import com.termiusx.ui.security.HostKeyVerificationDialog
import com.termiusx.ui.settings.SettingsScreen
import com.termiusx.ui.sftp.SftpScreen
import com.termiusx.ui.terminal.TerminalWorkspaceScreen
import com.termiusx.ui.theme.TermiVaultTheme
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.vaults.VaultsScreen
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.BIOMETRIC_WEAK or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            val viewModel: TermiVaultViewModel = viewModel()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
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
                var showSplash by rememberSaveable { mutableStateOf(true) }

                fun launchBiometricPrompt() {
                    if (!deviceSupportsAuth) {
                        viewModel.unlockVault()
                        return
                    }
                    biometricError = null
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
                                biometricError = errString.toString()
                            }

                            override fun onAuthenticationFailed() {
                                biometricError = "Authentication not recognized. Try again."
                            }
                        }
                    )
                    val promptInfo = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock TermiusX")
                        .setSubtitle("Access your encrypted SSH keys and hosts")
                        .setAllowedAuthenticators(authenticators)
                        .build()
                    prompt.authenticate(promptInfo)
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    TermiVaultAppRoot(
                        viewModel = viewModel,
                        deviceSupportsAuth = deviceSupportsAuth,
                        biometricError = biometricError,
                        splashActive = showSplash,
                        onRequestUnlock = { launchBiometricPrompt() },
                        onTerminalDarkBarOverride = { terminalDarkBarOverride = it },
                        onScreenPrivacyChanged = { enabled ->
                            if (enabled) {
                                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                            } else {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                            }
                        }
                    )

                    if (showSplash) {
                        ExpressiveSplashReveal(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }
}

@Composable
private fun TermiVaultAppRoot(
    viewModel: TermiVaultViewModel,
    deviceSupportsAuth: Boolean,
    biometricError: String?,
    splashActive: Boolean,
    onRequestUnlock: () -> Unit,
    onTerminalDarkBarOverride: (Boolean?) -> Unit,
    onScreenPrivacyChanged: (Boolean) -> Unit
) {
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
    val terminalTabs by viewModel.sessionManager.terminalTabs.collectAsStateWithLifecycle()
    val activeTerminalTabId by viewModel.sessionManager.activeTerminalTabId.collectAsStateWithLifecycle()
    val sftpTabs by viewModel.sessionManager.sftpTabs.collectAsStateWithLifecycle()
    val hostKeyPrompt by viewModel.sessionManager.hostKeyPrompt.collectAsStateWithLifecycle()

    val extras = TermiVaultThemeExtras
    var currentDestinationName by rememberSaveable { mutableStateOf(MainDestination.VAULTS.name) }
    val currentDestination = remember(currentDestinationName) {
        runCatching { MainDestination.valueOf(currentDestinationName) }.getOrDefault(MainDestination.VAULTS)
    }
    fun navigateTo(dest: MainDestination) { currentDestinationName = dest.name }
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val isActiveTerminalScreen = currentDestination == MainDestination.TERMINAL && terminalTabs.isNotEmpty()
    val activeTermTab = terminalTabs.firstOrNull { it.id == activeTerminalTabId } ?: terminalTabs.lastOrNull()
    val activeTermScheme = com.termiusx.ui.theme.TerminalThemes.byId(activeTermTab?.themeId ?: prefs.defaultThemeId)

    LaunchedEffect(isActiveTerminalScreen, activeTermScheme.id) {
        if (isActiveTerminalScreen) {
            onTerminalDarkBarOverride(activeTermScheme.background.luminance() < 0.5f)
        } else {
            onTerminalDarkBarOverride(null)
        }
    }

    LaunchedEffect(prefs.biometricLockEnabled, deviceSupportsAuth) {
        viewModel.evaluateInitialLock(prefs.biometricLockEnabled, deviceSupportsAuth)
    }

    LaunchedEffect(prefs.screenPrivacyEnabled) {
        onScreenPrivacyChanged(prefs.screenPrivacyEnabled)
    }

    // Reuse a single ToneGenerator and release native AudioTrack on dispose (prevents AudioTrack leak)
    DisposableEffect(prefs.audibleBell) {
        val generator = if (prefs.audibleBell) {
            runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60) }.getOrNull()
        } else null
        viewModel.sessionManager.onBellCallback = {
            if (prefs.audibleBell) {
                runCatching { generator?.startTone(ToneGenerator.TONE_PROP_BEEP, 80) }
            }
        }
        onDispose {
            viewModel.sessionManager.onBellCallback = {}
            runCatching { generator?.release() }
        }
    }

    // Trigger biometric prompt cleanly once the splash reveal finishes
    LaunchedEffect(isLocked, splashActive) {
        if (isLocked && !splashActive) {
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

    if (drawerState.isOpen) {
        BackHandler { scope.launch { drawerState.close() } }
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
                        // Branded Local Vault Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_splash_mark),
                                contentDescription = stringResource(R.string.app_name),
                                tint = Color.Unspecified,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "SSH • SFTP • Terminal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )

                        DrawerSectionLabel("TOOLS")

                        val vaultItems = listOf(
                            Triple(VaultCategory.HOSTS, Icons.Filled.Dns, hosts.size),
                            Triple(VaultCategory.KEYCHAIN, Icons.Filled.VpnKey, keychain.size),
                            Triple(VaultCategory.PORT_FORWARDING, Icons.Filled.Router, portForwards.size),
                            Triple(VaultCategory.SNIPPETS, Icons.Filled.Code, snippets.size),
                            Triple(VaultCategory.KNOWN_HOSTS, Icons.Filled.Shield, knownHosts.size),
                            Triple(VaultCategory.LOGS, Icons.Filled.Description, sessionLogs.size)
                        )

                        vaultItems.forEach { (category, icon, count) ->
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
                            modifier = Modifier.padding(vertical = 10.dp)
                        )

                        DrawerSectionLabel("WORKSPACE")

                        DrawerActionItem(
                            icon = Icons.Filled.Terminal,
                            iconTint = MaterialTheme.colorScheme.primary,
                            label = "Local Terminal",
                            badgeText = if (terminalTabs.isNotEmpty()) "${terminalTabs.size}" else null,
                            selected = false,
                            onClick = {
                                viewModel.launchLocalShell()
                                navigateTo(MainDestination.TERMINAL)
                                scope.launch { drawerState.close() }
                            },
                            testTag = "drawer_local_terminal"
                        )

                        DrawerActionItem(
                            icon = Icons.Filled.FolderOpen,
                            iconTint = extras.statusSftp,
                            label = "SFTP Browser",
                            badgeText = if (sftpTabs.isNotEmpty()) "${sftpTabs.size}" else null,
                            selected = currentDestination == MainDestination.SFTP,
                            onClick = {
                                navigateTo(MainDestination.SFTP)
                                scope.launch { drawerState.close() }
                            },
                            testTag = "drawer_sftp"
                        )

                        DrawerActionItem(
                            icon = Icons.Filled.Settings,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "Settings",
                            badgeText = null,
                            selected = currentDestination == MainDestination.SETTINGS,
                            onClick = {
                                navigateTo(MainDestination.SETTINGS)
                                scope.launch { drawerState.close() }
                            },
                            testTag = "drawer_settings"
                        )

                        if (prefs.biometricLockEnabled) {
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
                                        text = "Lock TermiusX",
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
                                    onClick = { navigateTo(dest) },
                                    icon = { DestinationIcon(dest, selected, terminalTabs.size, sftpTabs.size) },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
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
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onNavigate = { navigateTo(it) }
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
                            modifier = Modifier
                                .imePadding()
                                .padding(bottom = if (isActiveTerminalScreen) 108.dp else 88.dp)
                        )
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
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onNavigate = { navigateTo(it) }
                        )

                        // Floating Pill Navigation Dock — tucks away on active terminal sessions
                        if (!isActiveTerminalScreen) {
                            FloatingPillNavDock(
                                currentDestination = currentDestination,
                                terminalCount = terminalTabs.size,
                                sftpCount = sftpTabs.size,
                                onSelect = { navigateTo(it) },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        hostKeyPrompt?.let { prompt ->
            HostKeyVerificationDialog(
                prompt = prompt,
                onDecision = { trusted -> viewModel.sessionManager.resolveHostKeyPrompt(trusted) }
            )
        }

        if (isLocked) {
            BiometricLockOverlay(
                authError = biometricError,
                onUnlockClick = onRequestUnlock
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
private fun DrawerActionItem(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    badgeText: String?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    NavigationDrawerItem(
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else iconTint,
                modifier = Modifier.size(20.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        },
        badge = {
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        },
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
            unselectedContainerColor = Color.Transparent,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurface
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .testTag(testTag)
    )
}

@Composable
private fun DestinationContent(
    destination: MainDestination,
    viewModel: TermiVaultViewModel,
    isExpandedScreen: Boolean,
    deviceSupportsAuth: Boolean,
    onOpenDrawer: () -> Unit,
    onNavigate: (MainDestination) -> Unit
) {
    when (destination) {
        MainDestination.VAULTS -> VaultsScreen(
            viewModel = viewModel,
            isExpandedScreen = isExpandedScreen,
            onOpenDrawer = onOpenDrawer,
            onOpenTerminalWorkspace = { onNavigate(MainDestination.TERMINAL) },
            onOpenSftpWorkspace = { onNavigate(MainDestination.SFTP) }
        )
        MainDestination.TERMINAL -> TerminalWorkspaceScreen(
            viewModel = viewModel,
            onOpenSftpWorkspace = { onNavigate(MainDestination.SFTP) },
            onNavigateToVaults = { onNavigate(MainDestination.VAULTS) }
        )
        MainDestination.SFTP -> SftpScreen(
            viewModel = viewModel,
            onOpenTerminalWorkspace = { onNavigate(MainDestination.TERMINAL) }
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

@Composable
private fun FloatingPillNavDock(
    currentDestination: MainDestination,
    terminalCount: Int,
    sftpCount: Int,
    onSelect: (MainDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        shadowElevation = 10.dp,
        tonalElevation = 4.dp,
        modifier = modifier
            .widthIn(max = 420.dp)
            .height(64.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainDestination.entries.forEach { dest ->
                val isCurrent = currentDestination == dest
                val bg by animateColorAsState(
                    targetValue = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = tween(180),
                    label = "dock_bg_${dest.route}"
                )
                val fg by animateColorAsState(
                    targetValue = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "dock_fg_${dest.route}"
                )
                val count = when (dest) {
                    MainDestination.TERMINAL -> terminalCount
                    MainDestination.SFTP -> sftpCount
                    else -> 0
                }
                val icon = when (dest) {
                    MainDestination.VAULTS -> if (isCurrent) Icons.Filled.Dns else Icons.Outlined.Dns
                    MainDestination.TERMINAL -> if (isCurrent) Icons.Filled.Terminal else Icons.Outlined.Terminal
                    MainDestination.SFTP -> if (isCurrent) Icons.Filled.FolderOpen else Icons.Outlined.FolderOpen
                    MainDestination.SETTINGS -> if (isCurrent) Icons.Filled.Settings else Icons.Outlined.Settings
                }

                Surface(
                    onClick = { onSelect(dest) },
                    color = bg,
                    contentColor = fg,
                    shape = CircleShape,
                    modifier = Modifier
                        .height(52.dp)
                        .semantics { selected = isCurrent }
                        .testTag("nav_${dest.route}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isCurrent) 16.dp else 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (count > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text("$count", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            ) {
                                Icon(icon, contentDescription = dest.label, modifier = Modifier.size(22.dp))
                            }
                        } else {
                            Icon(icon, contentDescription = dest.label, modifier = Modifier.size(22.dp))
                        }
                        if (isCurrent) {
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}


