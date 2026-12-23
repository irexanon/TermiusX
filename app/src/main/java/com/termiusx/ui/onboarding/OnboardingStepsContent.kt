package com.termiusx.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.R
import com.termiusx.ui.components.expressiveCookieShape
import com.termiusx.ui.components.expressiveGroupShape
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class OnboardingUseCase(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    SSH_TERMINAL(
        id = "ssh",
        title = "SSH Terminal",
        subtitle = "TrueColor shell, tmux & snippets",
        icon = Icons.Filled.Terminal
    ),
    SFTP_FILES(
        id = "sftp",
        title = "SFTP Transfers",
        subtitle = "Direct device storage & server pane",
        icon = Icons.Filled.FolderOpen
    ),
    SERVER_MONITOR(
        id = "monitor",
        title = "Server Monitor",
        subtitle = "Live CPU, Docker, processes & services",
        icon = Icons.Filled.MonitorHeart
    ),
    TUNNELS_KEEPALIVE(
        id = "tunnels",
        title = "Port Tunnels",
        subtitle = "Keep sessions alive in background",
        icon = Icons.Filled.Router
    )
}

private val playfulCommands = listOf(
    Triple("ssh prod-cluster", "connected", "24-bit TrueColor"),
    Triple("docker ps --stats", "4 running", "Live containers"),
    Triple("sftp sync ./deploy", "18.4 MB/s", "Direct storage"),
    Triple("systemctl status nginx", "active", "Instant ops")
)

@Composable
internal fun OnboardingWelcomeStep(
    appName: String,
    reducedMotion: Boolean,
    onTapHaptic: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val extras = TermiVaultThemeExtras

    var entered by remember { mutableStateOf(false) }
    var promptIndex by remember { mutableIntStateOf(0) }
    var booped by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { entered = true }
    LaunchedEffect(booped) {
        if (booped) {
            delay(170)
            booped = false
        }
    }
    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            while (true) {
                delay(3600)
                promptIndex = (promptIndex + 1) % playfulCommands.size
            }
        }
    }

    val entryScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "welcome_entry_scale"
    )
    val boopScale by animateFloatAsState(
        targetValue = if (booped) 1.13f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioHighBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "welcome_boop_scale"
    )

    val inf = rememberInfiniteTransition(label = "hero_motion")
    val scallopRot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
        label = "scallop_rot"
    )
    val bob by inf.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(2100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "hero_bob"
    )
    val cursorAlpha by inf.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "cursor_blink"
    )

    fun boopHero() {
        onTapHaptic()
        booped = true
        promptIndex = (promptIndex + 1) % playfulCommands.size
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Playful orbiting hero with scalloped crest + 3 floating feature chips
        Box(
            modifier = Modifier
                .size(214.dp)
                .scale(if (reducedMotion) 1f else entryScale * boopScale)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = ::boopHero
                ),
            contentAlignment = Alignment.Center
        ) {
            val badgeContainer = MaterialTheme.colorScheme.primaryContainer
            Canvas(
                modifier = Modifier
                    .size(148.dp)
                    .rotate(if (reducedMotion) 0f else scallopRot)
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val baseR = size.minDimension * 0.45f
                val lobes = 10
                val steps = 120
                val path = Path()
                for (i in 0..steps) {
                    val angle = 2.0 * PI * i / steps
                    val r = baseR * (1f + 0.09f * cos(lobes * angle).toFloat())
                    val x = cx + r * cos(angle).toFloat()
                    val y = cy + r * sin(angle).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(
                        colors = listOf(badgeContainer, primary.copy(alpha = 0.48f))
                    )
                )
            }

            Surface(
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 14.dp,
                border = BorderStroke(1.2.dp, primary.copy(alpha = 0.38f)),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(84.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_art),
                    contentDescription = "$appName logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            val drift = if (reducedMotion) 0f else bob
            OrbitMiniPill(
                label = "SSH",
                icon = Icons.Filled.Terminal,
                accent = primary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = (14 + drift * 0.7f).dp)
            )
            OrbitMiniPill(
                label = "SFTP",
                icon = Icons.Filled.FolderOpen,
                accent = extras.statusSftp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = 2.dp, y = (-18 - drift * 0.7f).dp)
            )
            OrbitMiniPill(
                label = "Live",
                icon = Icons.Filled.MonitorHeart,
                accent = extras.statusConnected,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-2).dp, y = (-12 + drift * 0.5f).dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Meet $appName",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.0).sp,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Your offline pocket server studio — SSH, direct SFTP, live monitoring & Docker in one playful dark cockpit.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 23.sp
        )

        Spacer(Modifier.height(22.dp))

        // Interactive tappable live command showcase card
        val (cmd, statusTag, caption) = playfulCommands[promptIndex]
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = primary),
                    role = Role.Button,
                    onClick = ::boopHero
                )
                .testTag("welcome_terminal_preview")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(extras.statusConnecting))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(extras.statusConnected))
                    }
                    Text(
                        text = "$caption • tap to cycle",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedContent(
                        targetState = cmd,
                        transitionSpec = {
                            (fadeIn(tween(200)) + slideInVertically { it / 2 })
                                .togetherWith(fadeOut(tween(150)) + slideOutVertically { -it / 2 })
                        },
                        label = "welcome_cmd_cycle",
                        modifier = Modifier.weight(1f)
                    ) { currentCmd ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = secondary, fontWeight = FontWeight.Bold)) {
                                        append("$ ")
                                    }
                                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface)) {
                                        append(currentCmd)
                                    }
                                },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(7.dp)
                                    .height(15.dp)
                                    .alpha(if (reducedMotion) 1f else cursorAlpha)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(tertiary)
                            )
                        }
                    }

                    Surface(
                        color = extras.statusConnected.copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = statusTag,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = extras.statusConnected,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OrbitMiniPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = CircleShape,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun OnboardingUseCaseStep(
    selectedCases: Set<OnboardingUseCase>,
    keepScreenOn: Boolean,
    autoReconnect: Boolean,
    hapticFeedback: Boolean,
    reducedMotion: Boolean,
    onToggleCase: (OnboardingUseCase) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onAutoReconnectChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit
) {
    val extras = TermiVaultThemeExtras
    val items = OnboardingUseCase.entries
    val inf = rememberInfiniteTransition(label = "usecase_crest")
    val crestRot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(28000, easing = LinearEasing), RepeatMode.Restart),
        label = "usecase_crest_rot"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Expressive M3 sculpted header crest + centered bold headline
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .rotate(if (reducedMotion) 0f else crestRot)
                        .clip(expressiveCookieShape(8, 0.08f))
                        .background(extras.statusSftp.copy(alpha = 0.2f))
                )
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = extras.statusSftp,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "Pick your daily toolkit",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Tap what you'll use most — we'll customize your permissions next.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        // Playful 2x2 expressive cards with spring bounce + subtle expressive tilt
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { item ->
                        val selected = item in selectedCases
                        val accent = when (item) {
                            OnboardingUseCase.SSH_TERMINAL -> MaterialTheme.colorScheme.primary
                            OnboardingUseCase.SFTP_FILES -> extras.statusSftp
                            OnboardingUseCase.SERVER_MONITOR -> extras.statusConnected
                            OnboardingUseCase.TUNNELS_KEEPALIVE -> extras.statusConnecting
                        }
                        UseCaseTileCard(
                            item = item,
                            selected = selected,
                            accent = accent,
                            reducedMotion = reducedMotion,
                            onClick = { onToggleCase(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // M3 Expressive segmented preferences deck (outer 24dp, inner 6dp)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "QUICK PREFERENCES",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 0.9.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 6.dp, bottom = 5.dp)
            )
            SetupToggleCard(
                title = "Keep screen awake",
                subtitle = "Prevent sleep during live SSH sessions",
                checked = keepScreenOn,
                shape = expressiveGroupShape(0, 3, outerRadius = 22.dp, innerRadius = 6.dp),
                onCheckedChange = onKeepScreenOnChange,
                testTag = "toggle_setup_keep_screen"
            )
            SetupToggleCard(
                title = "Auto-reconnect on network switch",
                subtitle = "Recover sessions across Wi-Fi & 5G drops",
                checked = autoReconnect,
                shape = expressiveGroupShape(1, 3, outerRadius = 22.dp, innerRadius = 6.dp),
                onCheckedChange = onAutoReconnectChange,
                testTag = "toggle_setup_autoreconnect"
            )
            SetupToggleCard(
                title = "Tactile haptic feedback",
                subtitle = "Subtle buzz on terminal keys & taps",
                checked = hapticFeedback,
                shape = expressiveGroupShape(2, 3, outerRadius = 22.dp, innerRadius = 6.dp),
                onCheckedChange = onHapticChange,
                testTag = "toggle_setup_haptic"
            )
        }
    }
}

@Composable
private fun UseCaseTileCard(
    item: OnboardingUseCase,
    selected: Boolean,
    accent: Color,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "usecase_scale_${item.id}"
    )
    val iconRotation by animateFloatAsState(
        targetValue = if (selected) 0f else -8f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "usecase_icon_rot_${item.id}"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(220),
        label = "usecase_bg_${item.id}"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.78f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        animationSpec = tween(220),
        label = "usecase_border_${item.id}"
    )

    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(if (selected) 1.5.dp else 0.8.dp, borderColor),
        modifier = modifier
            .scale(if (reducedMotion) 1f else scale)
            .testTag("onboarding_usecase_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .rotate(if (reducedMotion) 0f else iconRotation)
                        .clip(expressiveCookieShape(8, 0.06f))
                        .background(accent.copy(alpha = if (selected) 0.28f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                AnimatedVisibility(
                    visible = selected,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = fadeOut()
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selected",
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
private fun SetupToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: Shape,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = shape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
internal fun OnboardingPermissionsStep(
    selectedCases: Set<OnboardingUseCase>,
    notificationsGranted: Boolean,
    storageGranted: Boolean,
    biometricAvailable: Boolean,
    biometricEnabled: Boolean,
    reducedMotion: Boolean,
    onRequestNotifications: () -> Unit,
    onRequestStorage: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit
) {
    val extras = TermiVaultThemeExtras
    val primary = MaterialTheme.colorScheme.primary
    val wantsSftp = OnboardingUseCase.SFTP_FILES in selectedCases
    val wantsBackground = OnboardingUseCase.TUNNELS_KEEPALIVE in selectedCases ||
        OnboardingUseCase.SSH_TERMINAL in selectedCases ||
        wantsSftp

    val totalPerms = 2
    val grantedPerms = (if (notificationsGranted) 1 else 0) + (if (storageGranted) 1 else 0)
    val allGranted = grantedPerms == totalPerms

    val ringSweep by animateFloatAsState(
        targetValue = if (totalPerms > 0) grantedPerms.toFloat() / totalPerms.toFloat() else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "perm_ring_sweep"
    )
    val heroAccent by animateColorAsState(
        targetValue = if (allGranted) extras.statusConnected else extras.statusConnecting,
        animationSpec = tween(320),
        label = "perm_hero_accent"
    )
    val heroPop by animateFloatAsState(
        targetValue = if (allGranted) 1.07f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "perm_hero_pop"
    )

    val inf = rememberInfiniteTransition(label = "perm_crest_anim")
    val crestRot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Restart),
        label = "perm_crest_rot"
    )
    val cardCount = if (biometricAvailable) 3 else 2

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Playful Material 3 Expressive Permission Hero with live radial progress ring
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(108.dp)
                    .scale(if (reducedMotion) 1f else heroPop),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 5.dp.toPx()
                    val inset = strokePx / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    drawArc(
                        color = heroAccent.copy(alpha = 0.16f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    if (ringSweep > 0f) {
                        drawArc(
                            color = heroAccent,
                            startAngle = -90f,
                            sweepAngle = 360f * ringSweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .rotate(if (reducedMotion) 0f else crestRot)
                        .clip(expressiveCookieShape(8, 0.08f))
                        .background(heroAccent.copy(alpha = 0.2f))
                )

                Icon(
                    imageVector = if (allGranted) Icons.Filled.VerifiedUser else Icons.Filled.Key,
                    contentDescription = null,
                    tint = heroAccent,
                    modifier = Modifier.size(34.dp)
                )
            }

            Surface(
                color = heroAccent.copy(alpha = 0.15f),
                shape = CircleShape,
                border = BorderStroke(0.8.dp, heroAccent.copy(alpha = 0.35f))
            ) {
                Text(
                    text = if (allGranted) "ALL $totalPerms PERMISSIONS UNLOCKED" else "$grantedPerms OF $totalPerms READY",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = heroAccent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            Text(
                text = "Unlock your toolkit",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Tailored to your picks — grant now for the smoothest experience, or adjust anytime in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        // Material 3 Expressive Segmented Deck (outer 28dp, inner 8dp, zero text truncation!)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            ExpressivePermissionCard(
                icon = Icons.Filled.NotificationsActive,
                accent = primary,
                title = "Live Session Notifications",
                badgeText = if (wantsBackground) "Recommended" else "Optional",
                badgeAccent = if (wantsBackground) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                description = "Keeps active SSH tabs, SFTP progress, and port tunnels alive while you switch apps.",
                granted = notificationsGranted,
                buttonLabel = "Allow Notifications",
                shape = expressiveGroupShape(0, cardCount, outerRadius = 28.dp, innerRadius = 8.dp),
                reducedMotion = reducedMotion,
                testTag = "btn_perm_notifications",
                onClick = onRequestNotifications
            )

            ExpressivePermissionCard(
                icon = Icons.Filled.SdStorage,
                accent = extras.statusSftp,
                title = "Device Storage for SFTP",
                badgeText = if (wantsSftp) "Needed for SFTP" else "Optional",
                badgeAccent = if (wantsSftp) extras.statusSftp else MaterialTheme.colorScheme.onSurfaceVariant,
                description = "Browse /storage/emulated/0 directly inside the dual-pane SFTP manager with zero picker friction.",
                granted = storageGranted,
                buttonLabel = "Grant Storage Access",
                shape = expressiveGroupShape(1, cardCount, outerRadius = 28.dp, innerRadius = 8.dp),
                reducedMotion = reducedMotion,
                testTag = "btn_perm_storage",
                onClick = onRequestStorage
            )

            if (biometricAvailable) {
                Surface(
                    onClick = { onToggleBiometric(!biometricEnabled) },
                    color = if (biometricEnabled) extras.statusConnected.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceContainer,
                    shape = expressiveGroupShape(2, cardCount, outerRadius = 28.dp, innerRadius = 8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (biometricEnabled) extras.statusConnected.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(expressiveCookieShape(8, 0.06f))
                                .background(extras.statusConnected.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                tint = extras.statusConnected,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Biometric Vault Lock",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Protect saved SSH keys & passwords with fingerprint or face unlock.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 17.sp
                            )
                        }
                        Switch(
                            checked = biometricEnabled,
                            onCheckedChange = onToggleBiometric,
                            modifier = Modifier.testTag("btn_perm_biometric")
                        )
                    }
                }
            }
        }

        // Grounding offline privacy reassurance pill
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = CircleShape,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = extras.statusConnected,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "100% offline • Zero tracking, stays on your device",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ExpressivePermissionCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    badgeText: String,
    badgeAccent: Color,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    shape: Shape,
    reducedMotion: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    val cardBorder by animateColorAsState(
        targetValue = if (granted) extras.statusConnected.copy(alpha = 0.58f)
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        animationSpec = tween(250),
        label = "perm_border"
    )
    val cardBg by animateColorAsState(
        targetValue = if (granted) extras.statusConnected.copy(alpha = 0.11f)
        else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(250),
        label = "perm_bg"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (granted) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "perm_icon_scale"
    )

    Surface(
        color = cardBg,
        shape = shape,
        border = BorderStroke(if (granted) 1.3.dp else 0.8.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Row: Sculpted Expressive Medallion + Full Untruncated Title & Priority Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .scale(if (reducedMotion) 1f else iconScale)
                        .clip(expressiveCookieShape(8, 0.06f))
                        .background((if (granted) extras.statusConnected else accent).copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (granted) Icons.Filled.Check else icon,
                        contentDescription = null,
                        tint = if (granted) extras.statusConnected else accent,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = (if (granted) extras.statusConnected else badgeAccent).copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = if (granted) "Granted & Active" else badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (granted) extras.statusConnected else badgeAccent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Crisp full-width description with comfortable spacing
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )

            // Dedicated full-width expressive action strip (zero horizontal cramping)
            AnimatedContent(
                targetState = granted,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(tween(180)))
                        .togetherWith(fadeOut(tween(120)))
                },
                label = "perm_action_state"
            ) { isGranted ->
                if (isGranted) {
                    Surface(
                        color = extras.statusConnected.copy(alpha = 0.16f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, extras.statusConnected.copy(alpha = 0.42f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Permission granted",
                                tint = extras.statusConnected,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Unlocked & Ready",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = extras.statusConnected
                            )
                        }
                    }
                } else {
                    FilledTonalButton(
                        onClick = onClick,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = accent.copy(alpha = 0.22f),
                            contentColor = accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag(testTag)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = buttonLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OnboardingReadyStep(
    appName: String,
    selectedCases: Set<OnboardingUseCase>,
    notificationsGranted: Boolean,
    storageGranted: Boolean,
    biometricEnabled: Boolean,
    reducedMotion: Boolean
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val extras = TermiVaultThemeExtras

    val burstProgress = remember { Animatable(0f) }
    val checkScale = remember { Animatable(if (reducedMotion) 1f else 0.4f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            burstProgress.animateTo(1f, animationSpec = tween(900, easing = FastOutSlowInEasing))
        }
    }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            checkScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val summaryChips = remember(selectedCases, notificationsGranted, storageGranted, biometricEnabled) {
        buildList {
            if (OnboardingUseCase.SSH_TERMINAL in selectedCases) add("TrueColor SSH")
            if (OnboardingUseCase.SFTP_FILES in selectedCases) {
                add(if (storageGranted) "Direct SFTP Ready" else "SFTP Ready")
            }
            if (OnboardingUseCase.SERVER_MONITOR in selectedCases) add("Live Monitor & Docker")
            if (OnboardingUseCase.TUNNELS_KEEPALIVE in selectedCases) add("Port Tunnels")
            if (notificationsGranted) add("Live Alerts On")
            if (biometricEnabled) add("Biometric Lock On")
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(176.dp),
            contentAlignment = Alignment.Center
        ) {
            if (!reducedMotion) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = burstProgress.value
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val colors = listOf(primary, extras.statusConnected, tertiary, extras.statusConnecting, secondary)
                    val count = 14
                    for (i in 0 until count) {
                        val angle = (2.0 * PI * i / count) - PI / 2.0
                        val dist = (28f + 56f * p) * density
                        val px = cx + cos(angle).toFloat() * dist
                        val py = cy + sin(angle).toFloat() * dist
                        val alpha = (1f - p * 0.45f).coerceIn(0f, 1f)
                        val radius = (3.5f + (i % 3) * 1.5f) * density * (1f - p * 0.2f)
                        drawCircle(
                            color = colors[i % colors.size].copy(alpha = alpha),
                            radius = radius,
                            center = Offset(px, py)
                        )
                    }
                }
            }

            Surface(
                color = extras.statusConnected.copy(alpha = 0.16f),
                shape = expressiveCookieShape(10, 0.07f),
                border = BorderStroke(2.dp, extras.statusConnected.copy(alpha = 0.55f)),
                modifier = Modifier
                    .size(112.dp)
                    .scale(checkScale.value)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.RocketLaunch,
                        contentDescription = "All set",
                        tint = extras.statusConnected,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
        }

        Text(
            text = "All set for takeoff!",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Text(
            text = "$appName is tuned for your workflow — 100% offline, hardware-encrypted, and ready to connect.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 23.sp
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
        ) {
            summaryChips.forEach { chip ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CircleShape,
                    border = BorderStroke(0.8.dp, extras.statusConnected.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = extras.statusConnected,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = chip,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
