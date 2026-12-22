package com.termiusx.ui.onboarding

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.R
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val playfulPrompts = listOf(
    "ssh prod" to "connected",
    "echo \"hello, builder!\"" to "ready",
    "tmux attach -t ship" to "live",
    "sftp sync ./deploy" to "fast"
)

@Composable
fun WelcomeOnboardingScreen(
    viewModel: TermiVaultViewModel,
    onFinish: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val appName = stringResource(R.string.app_name)
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()

    var entered by remember { mutableStateOf(false) }
    var promptIndex by remember { mutableIntStateOf(0) }
    var heroBooped by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { entered = true }
    LaunchedEffect(heroBooped) {
        if (heroBooped) {
            delay(180)
            heroBooped = false
        }
    }

    val heroEntryScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.7f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "hero_entry_scale"
    )
    val heroBounceScale by animateFloatAsState(
        targetValue = if (heroBooped) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioHighBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "hero_boop_scale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "welcome_playful")
    val scallopRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scallop_rot"
    )
    val floatBob by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_bob"
    )
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_blink"
    )
    val arrowNudge by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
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

    fun tapHaptic() {
        if (prefs.hapticFeedback) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    fun cyclePlayfulPrompt() {
        tapHaptic()
        heroBooped = true
        promptIndex = (promptIndex + 1) % playfulPrompts.size
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val backgroundColor = MaterialTheme.colorScheme.background

    Surface(
        color = backgroundColor,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Atmospheric midnight radial aura + playful sparkles
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.22f),
                            primaryColor.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.34f),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.5f, h * 0.34f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryColor.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.82f, h * 0.62f),
                        radius = w * 0.52f
                    ),
                    radius = w * 0.52f,
                    center = Offset(w * 0.82f, h * 0.62f)
                )

                val drift = if (reducedMotion) 0f else floatBob * 2.2f
                // Subtle decorative orbit ring
                drawCircle(
                    color = primaryColor.copy(alpha = 0.09f),
                    radius = w * 0.36f,
                    center = Offset(w * 0.5f, h * 0.33f),
                    style = Stroke(width = 1.5f, cap = StrokeCap.Round)
                )
                // Playful floating dots
                drawCircle(
                    color = secondaryColor.copy(alpha = 0.45f),
                    radius = 5.dp.toPx(),
                    center = Offset(w * 0.16f, h * 0.24f + drift)
                )
                drawCircle(
                    color = tertiaryColor.copy(alpha = 0.38f),
                    radius = 3.5.dp.toPx(),
                    center = Offset(w * 0.84f, h * 0.27f - drift)
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.35f),
                    radius = 4.dp.toPx(),
                    center = Offset(w * 0.22f, h * 0.55f - drift * 0.8f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Playful tappable scalloped hero framing the app icon + floating terminal badge
                    val badgeContainer = MaterialTheme.colorScheme.primaryContainer
                    val effectiveHeroScale = if (reducedMotion) 1f else heroEntryScale * heroBounceScale

                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .scale(effectiveHeroScale)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = ::cyclePlayfulPrompt
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .size(144.dp)
                                .rotate(if (reducedMotion) 0f else scallopRotation)
                        ) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val baseR = size.minDimension * 0.44f
                            val lobes = 10
                            val steps = 120
                            val path = Path()
                            for (i in 0..steps) {
                                val angle = (2.0 * PI * i / steps)
                                val r = baseR * (1f + 0.085f * cos(lobes * angle).toFloat())
                                val x = cx + r * cos(angle).toFloat()
                                val y = cy + r * sin(angle).toFloat()
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            path.close()
                            drawPath(
                                path = path,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        badgeContainer,
                                        primaryColor.copy(alpha = 0.42f)
                                    )
                                )
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            shadowElevation = 12.dp,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(80.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_art),
                                contentDescription = "$appName icon",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Floating overlapping ">_" badge with pulsing emerald indicator
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = CircleShape,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, secondaryColor.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(
                                    x = (-6).dp,
                                    y = (10 + if (reducedMotion) 0f else floatBob * 0.6f).dp
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .alpha(if (reducedMotion) 1f else cursorAlpha)
                                        .clip(CircleShape)
                                        .background(secondaryColor)
                                )
                                Icon(
                                    imageVector = Icons.Filled.Terminal,
                                    contentDescription = null,
                                    tint = primaryColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Surface(
                        color = secondaryColor.copy(alpha = 0.14f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, secondaryColor.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = "SSH · SFTP · SHELL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                            color = secondaryColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = "Welcome to",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryColor
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1.2).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Your pocket command center — fast terminals, secure keys, and effortless server control.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 23.sp
                    )

                    Spacer(Modifier.height(28.dp))

                    // Playful mini terminal greeting pill (tap for fun command cycle, no settings/selectors)
                    val (cmd, statusTag) = playfulPrompts[promptIndex]
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = primaryColor),
                                role = Role.Button,
                                onClick = ::cyclePlayfulPrompt
                            )
                            .testTag("welcome_terminal_preview")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFF6B6B))
                                )
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFFC96B))
                                )
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(secondaryColor)
                                )
                            }

                            AnimatedContent(
                                targetState = cmd,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + slideInVertically { it / 2 })
                                        .togetherWith(fadeOut(tween(140)) + slideOutVertically { -it / 2 })
                                },
                                label = "welcome_prompt_line",
                                modifier = Modifier.weight(1f)
                            ) { currentCmd ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(color = secondaryColor, fontWeight = FontWeight.Bold)) {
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
                                            .background(primaryColor)
                                    )
                                }
                            }

                            Surface(
                                color = secondaryColor.copy(alpha = 0.16f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = statusTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = secondaryColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                }

                // Playful bouncy primary CTA
                Button(
                    onClick = {
                        tapHaptic()
                        onFinish()
                    },
                    interactionSource = ctaInteraction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .height(56.dp)
                        .scale(if (reducedMotion) 1f else ctaScale)
                        .testTag("btn_onboarding_finish")
                ) {
                    Text(
                        text = "Let's Go",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier
                            .size(20.dp)
                            .offset(x = if (reducedMotion) 0.dp else arrowNudge.dp)
                    )
                }
            }
        }
    }
}
