package com.termiusx.ui.components

import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.R
import com.termiusx.terminal.SessionStatus
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Signature Material 3 Expressive segmented-list shape (Android 16 / Pixel Settings style):
 * Outer edges have generous 24dp corners while inner touching edges tighten to 6dp.
 */
fun expressiveGroupShape(
    index: Int,
    count: Int,
    outerRadius: Dp = 24.dp,
    innerRadius: Dp = 6.dp
): Shape {
    if (count <= 1) return RoundedCornerShape(outerRadius)
    return when (index) {
        0 -> RoundedCornerShape(
            topStart = outerRadius,
            topEnd = outerRadius,
            bottomStart = innerRadius,
            bottomEnd = innerRadius
        )
        count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            topEnd = innerRadius,
            bottomStart = outerRadius,
            bottomEnd = outerRadius
        )
        else -> RoundedCornerShape(innerRadius)
    }
}

/**
 * Organic 8-lobed soft-scallop badge shape inspired by Material 3 Expressive shapes
 * for hero empty states, brand highlights, and key counters.
 */
fun expressiveCookieShape(lobes: Int = 8, amplitude: Float = 0.08f): Shape =
    GenericShape { size, _ ->
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseR = minOf(cx, cy) * (1f - amplitude)
        val steps = 72
        for (i in 0..steps) {
            val angle = (2.0 * PI * i) / steps
            val r = baseR * (1f + amplitude * sin(lobes * angle).toFloat())
            val x = cx + r * cos(angle).toFloat()
            val y = cy + r * sin(angle).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

@Composable
fun ConfirmDestructiveDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(expressiveCookieShape(8, 0.07f))
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(confirmLabel, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun StatusPillBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = CircleShape,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun SectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        trailing?.invoke()
    }
}

/**
 * Tactile tonal icon medallion used inside expressive list rows & settings groups.
 */
@Composable
fun ExpressiveIconMedallion(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    shape: Shape = RoundedCornerShape(16.dp),
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Termius-inspired Material 3 Expressive host icon medallion with an animated rounded-square
 * perimeter progress comet while connecting/reconnecting, a crisp emerald glow ring when active,
 * and an attention error ring on failure.
 */
@Composable
fun AnimatedHostIconBadge(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    status: SessionStatus?,
    size: Dp = 46.dp,
    iconSize: Dp = 23.dp,
    cornerRadius: Dp = 14.dp,
    ringStrokeWidth: Dp = 2.6.dp,
    ringGap: Dp = 2.2.dp,
    modifier: Modifier = Modifier
) {
    val extras = TermiVaultThemeExtras
    val reducedMotion = rememberReducedMotion()
    val isConnecting = status == SessionStatus.CONNECTING || status == SessionStatus.RECONNECTING
    val isConnected = status == SessionStatus.CONNECTED
    val isError = status == SessionStatus.ERROR
    val hasRing = isConnecting || isConnected || isError

    val connectingColor = extras.statusConnecting
    val connectingHighlight = lerp(connectingColor, Color.White, 0.45f)
    val connectedColor = extras.statusConnected
    val errorColor = MaterialTheme.colorScheme.error

    val ringExpansion by animateFloatAsState(
        targetValue = if (hasRing) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "host_ring_expand"
    )
    val iconScale by animateFloatAsState(
        targetValue = when {
            isConnecting -> 0.94f
            isConnected -> 1f
            else -> 1f
        },
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "host_icon_scale"
    )

    val headProgress: Float
    val arcFraction: Float
    val pulseAlpha: Float
    if (isConnecting && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "host_ring_comet")
        headProgress = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1280, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "comet_head"
        ).value
        arcFraction = infinite.animateFloat(
            initialValue = 0.26f,
            targetValue = 0.44f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 920, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "comet_span"
        ).value
        pulseAlpha = infinite.animateFloat(
            initialValue = 0.22f,
            targetValue = 0.46f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 920, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "comet_glow"
        ).value
    } else if (isError && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "host_ring_error")
        headProgress = 0f
        arcFraction = 1f
        pulseAlpha = infinite.animateFloat(
            initialValue = 0.18f,
            targetValue = 0.48f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "error_pulse"
        ).value
    } else {
        headProgress = 0f
        arcFraction = 0.36f
        pulseAlpha = 0.28f
    }

    val ringAllowance = (ringStrokeWidth + ringGap) * 2
    val totalBoxSize = size + ringAllowance
    val outerCornerRadius = cornerRadius + ringGap + (ringStrokeWidth / 2f)

    Box(
        modifier = modifier.size(totalBoxSize),
        contentAlignment = Alignment.Center
    ) {
        if (ringExpansion > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = ringStrokeWidth.toPx() * ringExpansion
                val inset = strokePx / 2f + 1.dp.toPx()
                val rect = RectF(inset, inset, this.size.width - inset, this.size.height - inset)
                val radiusPx = outerCornerRadius.toPx().coerceAtMost(minOf(rect.width(), rect.height()) / 2f)

                val perimeterPath = android.graphics.Path().apply {
                    addRoundRect(rect, radiusPx, radiusPx, android.graphics.Path.Direction.CW)
                }

                when {
                    isConnecting && !reducedMotion -> {
                        // Subtle tinted track around the squircle
                        drawPath(
                            path = perimeterPath.asComposePath(),
                            color = connectingColor.copy(alpha = 0.18f * ringExpansion),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )

                        val pm = PathMeasure(perimeterPath, false)
                        val totalLen = pm.length
                        if (totalLen > 0f) {
                            val tailLen = totalLen * arcFraction
                            val endDist = headProgress * totalLen
                            val startDist = endDist - tailLen

                            val cometPath = android.graphics.Path()
                            if (startDist >= 0f) {
                                pm.getSegment(startDist, endDist, cometPath, true)
                            } else {
                                pm.getSegment(totalLen + startDist, totalLen, cometPath, true)
                                pm.getSegment(0f, endDist, cometPath, true)
                            }

                            val composeComet = cometPath.asComposePath()
                            // Soft outer bloom halo
                            drawPath(
                                path = composeComet,
                                color = connectingColor.copy(alpha = pulseAlpha * ringExpansion),
                                style = Stroke(width = strokePx * 2.15f, cap = StrokeCap.Round)
                            )
                            // Crisp vibrant comet stroke
                            drawPath(
                                path = composeComet,
                                color = connectingColor.copy(alpha = 0.96f * ringExpansion),
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )

                            // Bright leading tip sparkle (front 12% of the comet)
                            val tipLen = totalLen * 0.08f
                            val tipStart = endDist - tipLen
                            val tipPath = android.graphics.Path()
                            if (tipStart >= 0f) {
                                pm.getSegment(tipStart, endDist, tipPath, true)
                            } else {
                                pm.getSegment(totalLen + tipStart, totalLen, tipPath, true)
                                pm.getSegment(0f, endDist, tipPath, true)
                            }
                            drawPath(
                                path = tipPath.asComposePath(),
                                color = connectingHighlight.copy(alpha = 0.95f * ringExpansion),
                                style = Stroke(width = strokePx * 1.05f, cap = StrokeCap.Round)
                            )
                        }
                    }
                    isConnecting -> {
                        // Reduced-motion connecting state
                        drawPath(
                            path = perimeterPath.asComposePath(),
                            color = connectingColor.copy(alpha = 0.85f * ringExpansion),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    isConnected -> {
                        val composePerimeter = perimeterPath.asComposePath()
                        drawPath(
                            path = composePerimeter,
                            color = connectedColor.copy(alpha = 0.22f * ringExpansion),
                            style = Stroke(width = strokePx * 2.0f, cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = composePerimeter,
                            color = connectedColor.copy(alpha = 0.95f * ringExpansion),
                            style = Stroke(width = strokePx * 0.95f, cap = StrokeCap.Round)
                        )
                    }
                    isError -> {
                        val composePerimeter = perimeterPath.asComposePath()
                        drawPath(
                            path = composePerimeter,
                            color = errorColor.copy(alpha = pulseAlpha * ringExpansion),
                            style = Stroke(width = strokePx * 2.0f, cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = composePerimeter,
                            color = errorColor.copy(alpha = 0.92f * ringExpansion),
                            style = Stroke(width = strokePx * 0.95f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(size)
                .scale(iconScale)
                .clip(RoundedCornerShape(cornerRadius))
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun EmptyOrFilteredState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(expressiveCookieShape(lobes = 8, amplitude = 0.08f))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onAction,
                shape = CircleShape,
                modifier = Modifier.height(50.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
            }
        }
    }
}

/**
 * Tactile 3-bar miniature terminal preview card for color scheme selection.
 */
@Composable
fun TerminalThemePreviewCard(
    scheme: com.termiusx.ui.theme.TerminalColorScheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            onClick = onClick,
            color = scheme.background,
            shape = RoundedCornerShape(14.dp),
            border = if (selected) {
                androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            } else {
                androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Row 1: full command line bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(scheme.foreground.copy(alpha = 0.9f))
                )
                // Row 2: split output bars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.65f)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(scheme.ansiColors.getOrElse(2) { scheme.foreground }.copy(alpha = 0.85f))
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.35f)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(scheme.ansiColors.getOrElse(4) { scheme.cursor }.copy(alpha = 0.65f))
                    )
                }
                // Row 3: prompt + command + cursor block
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.24f)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(scheme.ansiColors.getOrElse(6) { scheme.cursor })
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.38f)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(scheme.foreground.copy(alpha = 0.78f))
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.2f)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(scheme.ansiColors.getOrElse(3) { scheme.foreground }.copy(alpha = 0.7f))
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 6.dp, height = 11.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(scheme.cursor)
                    )
                }
            }
        }
        Text(
            text = scheme.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

fun formatByteCount(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.getDefault(), "%.1f MB", mb)
    return String.format(Locale.getDefault(), "%.2f GB", mb / 1024.0)
}
