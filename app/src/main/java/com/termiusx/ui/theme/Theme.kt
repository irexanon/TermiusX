package com.termiusx.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.termiusx.data.preferences.AppThemeMode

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
    inverseSurface = LightSurfaceContainer,
    inverseOnSurface = LightOnSurface,
    inversePrimary = LightPrimary
)

private val TermiVaultLightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceLowest,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    inverseSurface = DarkSurfaceContainer,
    inverseOnSurface = DarkOnSurface,
    inversePrimary = DarkPrimary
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
    val isDark: Boolean
)

private fun buildExtras(darkTheme: Boolean, colorScheme: ColorScheme): TermiVaultExtras =
    if (darkTheme) {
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
    } else {
        TermiVaultExtras(
            statusConnected = LightStatusConnected,
            statusConnecting = LightStatusConnecting,
            statusSftp = colorScheme.primary,
            statusTunnel = LightStatusTunnel,
            statusLocal = LightStatusLocal,
            statusTelnet = LightStatusTelnet,
            keycapSurface = colorScheme.surfaceContainerLowest,
            keycapLatched = colorScheme.primaryContainer,
            onKeycapLatched = colorScheme.onPrimaryContainer,
            splashBackground = DarkBackground,
            isDark = false
        )
    }

val LocalTermiVaultExtras = staticCompositionLocalOf { buildExtras(true, TermiVaultDarkScheme) }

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
    themeMode: AppThemeMode = AppThemeMode.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> TermiVaultDarkScheme
        else -> TermiVaultLightScheme
    }
    val extras = remember(darkTheme, colorScheme) { buildExtras(darkTheme, colorScheme) }

    CompositionLocalProvider(LocalTermiVaultExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TermiVaultTypography,
            shapes = TermiVaultShapes,
            content = content
        )
    }
}
