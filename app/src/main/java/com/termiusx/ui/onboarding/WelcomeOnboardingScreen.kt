package com.termiusx.ui.onboarding

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.R
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.rememberReducedMotion

private const val TOTAL_STEPS = 4

@Composable
fun WelcomeOnboardingScreen(
    viewModel: TermiVaultViewModel,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val appName = stringResource(R.string.app_name)
    val reducedMotion = rememberReducedMotion()
    val workspace = viewModel.sessionManager.localWorkspace
    val extras = TermiVaultThemeExtras

    var step by rememberSaveable { mutableIntStateOf(0) }
    var selectedCases by remember {
        mutableStateOf(
            setOf(
                OnboardingUseCase.SSH_TERMINAL,
                OnboardingUseCase.SFTP_FILES,
                OnboardingUseCase.SERVER_MONITOR
            )
        )
    }

    fun checkNotificationsGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun checkBatteryExemption(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java)
        return runCatching { pm?.isIgnoringBatteryOptimizations(context.packageName) == true }.getOrDefault(false)
    }

    var notificationsGranted by remember { mutableStateOf(checkNotificationsGranted()) }
    var storageGranted by remember { mutableStateOf(workspace.hasFullStorageAccess()) }
    var batteryIgnored by remember { mutableStateOf(checkBatteryExemption()) }

    val biometricAvailable = remember(context) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        runCatching {
            BiometricManager.from(context).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
    }

    // Re-check permissions immediately when returning from Android Settings (All Files / Battery)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsGranted = checkNotificationsGranted()
                storageGranted = workspace.hasFullStorageAccess()
                batteryIgnored = checkBatteryExemption()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted || checkNotificationsGranted()
    }

    val legacyStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        storageGranted = workspace.hasFullStorageAccess() || results.values.all { it }
    }

    fun tapHaptic() {
        if (prefs.hapticFeedback) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    fun requestNotifications() {
        tapHaptic()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationsGranted = true
        }
    }

    fun requestStorageAccess() {
        tapHaptic()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.startActivity(workspace.createManageAllFilesIntent()) }
                .onFailure {
                    runCatching { context.startActivity(workspace.createManageAllFilesFallbackIntent()) }
                }
        } else {
            legacyStorageLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    fun requestBatteryExemption() {
        tapHaptic()
        runCatching {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                )
            }
        }
    }

    if (step > 0) {
        BackHandler {
            tapHaptic()
            step = (step - 1).coerceAtLeast(0)
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    val auraTargetColor = when (step) {
        0 -> primaryColor
        1 -> extras.statusSftp
        2 -> extras.statusConnecting
        else -> extras.statusConnected
    }
    val auraColor by animateColorAsState(
        targetValue = auraTargetColor,
        animationSpec = tween(550),
        label = "aura_color"
    )

    val inf = rememberInfiniteTransition(label = "bg_drift")
    val drift by inf.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(tween(3400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bg_float"
    )
    val arrowNudge by inf.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "arrow_nudge"
    )

    val ctaInteraction = remember { MutableInteractionSource() }
    val ctaPressed by ctaInteraction.collectIsPressedAsState()
    val ctaScale by animateFloatAsState(
        targetValue = if (ctaPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "cta_scale"
    )

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Morphing atmospheric aurora background responding to wizard step
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val dy = if (reducedMotion) 0f else drift * density
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            auraColor.copy(alpha = 0.22f),
                            auraColor.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.25f + dy * 0.4f),
                        radius = w * 0.78f
                    ),
                    radius = w * 0.78f,
                    center = Offset(w * 0.5f, h * 0.25f + dy * 0.4f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryColor.copy(alpha = 0.13f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.85f, h * 0.76f - dy * 0.4f),
                        radius = w * 0.55f
                    ),
                    radius = w * 0.55f,
                    center = Offset(w * 0.85f, h * 0.76f - dy * 0.4f)
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.34f),
                    radius = 4.dp.toPx(),
                    center = Offset(w * 0.15f, h * 0.22f + dy * 0.6f)
                )
                drawCircle(
                    color = tertiaryColor.copy(alpha = 0.32f),
                    radius = 3.dp.toPx(),
                    center = Offset(w * 0.86f, h * 0.32f - dy * 0.6f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Bar: Back Button + Spring Pill Stepper + Skip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(64.dp), contentAlignment = Alignment.CenterStart) {
                        if (step > 0) {
                            IconButton(
                                onClick = {
                                    tapHaptic()
                                    step = (step - 1).coerceAtLeast(0)
                                },
                                modifier = Modifier.testTag("btn_onboarding_back")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Previous step",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (idx in 0 until TOTAL_STEPS) {
                            val active = idx == step
                            val completed = idx < step
                            val pillWidth by animateDpAsState(
                                targetValue = if (active) 28.dp else 8.dp,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "step_pill_$idx"
                            )
                            val pillColor by animateColorAsState(
                                targetValue = when {
                                    active -> auraColor
                                    completed -> auraColor.copy(alpha = 0.5f)
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                },
                                animationSpec = tween(220),
                                label = "step_color_$idx"
                            )
                            Box(
                                modifier = Modifier
                                    .width(pillWidth)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(pillColor)
                            )
                        }
                    }

                    Box(modifier = Modifier.width(64.dp), contentAlignment = Alignment.CenterEnd) {
                        if (step < TOTAL_STEPS - 1) {
                            TextButton(
                                onClick = {
                                    tapHaptic()
                                    onFinish()
                                },
                                modifier = Modifier.testTag("btn_onboarding_skip")
                            ) {
                                Text(
                                    text = "Skip",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Animated step viewport
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            val forward = targetState >= initialState
                            if (reducedMotion) {
                                fadeIn(tween(150)).togetherWith(fadeOut(tween(120)))
                            } else if (forward) {
                                (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 2 } + fadeIn(tween(220)))
                                    .togetherWith(slideOutHorizontally(tween(180)) { -it / 3 } + fadeOut(tween(150)))
                            } else {
                                (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { -it / 2 } + fadeIn(tween(220)))
                                    .togetherWith(slideOutHorizontally(tween(180)) { it / 3 } + fadeOut(tween(150)))
                            }
                        },
                        label = "onboarding_step_pager"
                    ) { currentStep ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = if (currentStep == 1) {
                                Arrangement.Top
                            } else {
                                Arrangement.Center
                            }
                        ) {
                            when (currentStep) {
                                0 -> OnboardingWelcomeStep(
                                    appName = appName,
                                    reducedMotion = reducedMotion,
                                    onTapHaptic = ::tapHaptic
                                )
                                1 -> OnboardingUseCaseStep(
                                    selectedCases = selectedCases,
                                    keepScreenOn = prefs.keepScreenOn,
                                    autoReconnect = prefs.autoReconnectOnNetworkChange,
                                    hapticFeedback = prefs.hapticFeedback,
                                    reducedMotion = reducedMotion,
                                    onToggleCase = { item ->
                                        tapHaptic()
                                        selectedCases = if (item in selectedCases && selectedCases.size > 1) {
                                            selectedCases - item
                                        } else {
                                            selectedCases + item
                                        }
                                    },
                                    onKeepScreenOnChange = {
                                        tapHaptic()
                                        viewModel.setKeepScreenOn(it)
                                    },
                                    onAutoReconnectChange = {
                                        tapHaptic()
                                        viewModel.setAutoReconnectOnNetworkChange(it)
                                    },
                                    onHapticChange = {
                                        viewModel.setHapticFeedback(it)
                                    }
                                )
                                2 -> OnboardingPermissionsStep(
                                    selectedCases = selectedCases,
                                    notificationsGranted = notificationsGranted,
                                    storageGranted = storageGranted,
                                    batteryOptimizationIgnored = batteryIgnored,
                                    biometricAvailable = biometricAvailable,
                                    biometricEnabled = prefs.biometricLockEnabled,
                                    reducedMotion = reducedMotion,
                                    onRequestNotifications = ::requestNotifications,
                                    onRequestStorage = ::requestStorageAccess,
                                    onRequestBatteryOptimization = ::requestBatteryExemption,
                                    onToggleBiometric = {
                                        tapHaptic()
                                        viewModel.setBiometricLock(it)
                                    }
                                )
                                else -> OnboardingReadyStep(
                                    appName = appName,
                                    selectedCases = selectedCases,
                                    notificationsGranted = notificationsGranted,
                                    storageGranted = storageGranted,
                                    batteryOptimizationIgnored = batteryIgnored,
                                    biometricEnabled = prefs.biometricLockEnabled,
                                    reducedMotion = reducedMotion
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Bottom bouncy primary CTA
                val isFinalStep = step == TOTAL_STEPS - 1
                val ctaLabel = when (step) {
                    0 -> "Let's Set Up"
                    1 -> "Continue to Permissions"
                    2 -> if (notificationsGranted && batteryIgnored && (OnboardingUseCase.SFTP_FILES !in selectedCases || storageGranted)) {
                        "All Granted — Next"
                    } else {
                        "Continue"
                    }
                    else -> "Launch $appName"
                }

                Button(
                    onClick = {
                        tapHaptic()
                        if (isFinalStep) onFinish() else step = (step + 1).coerceAtMost(TOTAL_STEPS - 1)
                    },
                    interactionSource = ctaInteraction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isFinalStep) extras.statusConnected else primaryColor,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .height(56.dp)
                        .scale(if (reducedMotion) 1f else ctaScale)
                        .testTag(if (isFinalStep) "btn_onboarding_finish" else "btn_onboarding_next")
                ) {
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = if (isFinalStep) Icons.Filled.RocketLaunch else Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier
                            .size(20.dp)
                            .offset(x = if (reducedMotion || isFinalStep) 0.dp else arrowNudge.dp)
                    )
                }
            }
        }
    }
}
