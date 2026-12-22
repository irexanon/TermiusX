package com.termiusx.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val TermiVaultDarkScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceLowest,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    inverseSurface = Color(0xFFEBEFF6),
    inverseOnSurface = Color(0xFF10141F),
    inversePrimary = Color(0xFF1565D8)
)

@Immutable
data class TermiVaultExtras(
    val statusConnected: Color,
    val statusConnecting: Color,
    val statusSftp: Color,
    val statusTunnel: Color,
    val statusLocal: Color,
    val statusTelnet: Color,
    val keycapSurface: Color,
    val keycapLatched: Color,
    val onKeycapLatched: Color,
    val splashBackground: Color,
    val isDark: Boolean = true
)

private fun buildExtras(colorScheme: ColorScheme): TermiVaultExtras =
    TermiVaultExtras(
        statusConnected = DarkStatusConnected,
        statusConnecting = DarkStatusConnecting,
        statusSftp = colorScheme.primary,
        statusTunnel = DarkStatusTunnel,
        statusLocal = DarkStatusLocal,
        statusTelnet = DarkStatusTelnet,
        keycapSurface = colorScheme.surfaceContainer,
        keycapLatched = colorScheme.primaryContainer,
        onKeycapLatched = colorScheme.onPrimaryContainer,
        splashBackground = DarkBackground,
        isDark = true
    )

val LocalTermiVaultExtras = staticCompositionLocalOf { buildExtras(TermiVaultDarkScheme) }

val TermiVaultThemeExtras: TermiVaultExtras
    @Composable
    @ReadOnlyComposable
    get() = LocalTermiVaultExtras.current

// Cohesive Material 3 Expressive Shape Scale
val TermiVaultShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Checks Android's animator duration scale so expressive motion gracefully reduces
 * when the user enables Reduce Motion / removes animations in system settings.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun TermiVaultTheme(
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        TermiVaultDarkScheme
    }
    val extras = remember(colorScheme) { buildExtras(colorScheme) }

    CompositionLocalProvider(LocalTermiVaultExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TermiVaultTypography,
            shapes = TermiVaultShapes,
            content = content
        )
    }
}
