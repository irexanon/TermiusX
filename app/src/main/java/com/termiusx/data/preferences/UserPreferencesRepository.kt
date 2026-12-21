package com.termiusx.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.termiusx.ui.theme.TerminalFontOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "termivault_prefs")

enum class CursorStyle(val label: String) {
    BLOCK("Block"),
    UNDERLINE("Underline"),
    BAR("Vertical Bar")
}

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

data class UserPreferences(
    val appThemeMode: AppThemeMode = AppThemeMode.DARK,
    val dynamicColorEnabled: Boolean = false,
    val defaultThemeId: String = "termius_dark",
    val terminalFontId: String = TerminalFontOption.JETBRAINS_MONO.id,
    val terminalFontSizeSp: Float = 12f,
    val cursorStyle: CursorStyle = CursorStyle.BLOCK,
    val cursorBlink: Boolean = true,
    val hapticFeedback: Boolean = true,
    val audibleBell: Boolean = false,
    val biometricLockEnabled: Boolean = true,
    val autoLockSeconds: Int = 60,
    val screenPrivacyEnabled: Boolean = false,
    val autoRecordLogs: Boolean = true,
    val doubleTapTabEnabled: Boolean = true,
    val pinchZoomEnabled: Boolean = true,
    val gestureTrackpadEnabled: Boolean = true,
    val hostsGridView: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val DEFAULT_THEME = stringPreferencesKey("default_theme_id")
        val TERMINAL_FONT_ID = stringPreferencesKey("terminal_font_id")
        val FONT_SIZE = floatPreferencesKey("terminal_font_size_sp")
        val CURSOR_STYLE = stringPreferencesKey("cursor_style")
        val CURSOR_BLINK = booleanPreferencesKey("cursor_blink")
        val HAPTIC = booleanPreferencesKey("haptic_feedback")
        val BELL = booleanPreferencesKey("audible_bell")
        val BIOMETRIC = booleanPreferencesKey("biometric_lock_enabled")
        val AUTO_LOCK_SEC = intPreferencesKey("auto_lock_seconds")
        val SCREEN_PRIVACY = booleanPreferencesKey("screen_privacy_enabled")
        val AUTO_LOGS = booleanPreferencesKey("auto_record_logs")
        val DOUBLE_TAP_TAB = booleanPreferencesKey("double_tap_tab")
        val PINCH_ZOOM = booleanPreferencesKey("pinch_zoom")
        val GESTURE_TRACKPAD = booleanPreferencesKey("gesture_trackpad")
        val HOSTS_GRID_VIEW = booleanPreferencesKey("hosts_grid_view")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            appThemeMode = prefs[Keys.APP_THEME_MODE]?.let {
                runCatching { AppThemeMode.valueOf(it) }.getOrNull()
            } ?: AppThemeMode.DARK,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: false,
            defaultThemeId = prefs[Keys.DEFAULT_THEME] ?: "termius_dark",
            terminalFontId = prefs[Keys.TERMINAL_FONT_ID] ?: TerminalFontOption.JETBRAINS_MONO.id,
            terminalFontSizeSp = prefs[Keys.FONT_SIZE] ?: 12f,
            cursorStyle = prefs[Keys.CURSOR_STYLE]?.let {
                runCatching { CursorStyle.valueOf(it) }.getOrNull()
            } ?: CursorStyle.BLOCK,
            cursorBlink = prefs[Keys.CURSOR_BLINK] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC] ?: true,
            audibleBell = prefs[Keys.BELL] ?: false,
            biometricLockEnabled = prefs[Keys.BIOMETRIC] ?: true,
            autoLockSeconds = prefs[Keys.AUTO_LOCK_SEC] ?: 60,
            screenPrivacyEnabled = prefs[Keys.SCREEN_PRIVACY] ?: false,
            autoRecordLogs = prefs[Keys.AUTO_LOGS] ?: true,
            doubleTapTabEnabled = prefs[Keys.DOUBLE_TAP_TAB] ?: true,
            pinchZoomEnabled = prefs[Keys.PINCH_ZOOM] ?: true,
            gestureTrackpadEnabled = prefs[Keys.GESTURE_TRACKPAD] ?: true,
            hostsGridView = prefs[Keys.HOSTS_GRID_VIEW] ?: true
        )
    }

    suspend fun updateAppThemeMode(mode: AppThemeMode) = context.dataStore.edit { it[Keys.APP_THEME_MODE] = mode.name }
    suspend fun updateDynamicColor(enabled: Boolean) = context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    suspend fun updateTheme(themeId: String) = context.dataStore.edit { it[Keys.DEFAULT_THEME] = themeId }
    suspend fun updateTerminalFont(fontId: String) = context.dataStore.edit { it[Keys.TERMINAL_FONT_ID] = fontId }
    suspend fun updateFontSize(sizeSp: Float) = context.dataStore.edit {
        it[Keys.FONT_SIZE] = sizeSp.coerceIn(8f, 28f)
    }
    suspend fun updateCursorStyle(style: CursorStyle) = context.dataStore.edit {
        it[Keys.CURSOR_STYLE] = style.name
    }
    suspend fun updateCursorBlink(enabled: Boolean) = context.dataStore.edit { it[Keys.CURSOR_BLINK] = enabled }
    suspend fun updateHapticFeedback(enabled: Boolean) = context.dataStore.edit { it[Keys.HAPTIC] = enabled }
    suspend fun updateAudibleBell(enabled: Boolean) = context.dataStore.edit { it[Keys.BELL] = enabled }
    suspend fun updateBiometricLock(enabled: Boolean) = context.dataStore.edit { it[Keys.BIOMETRIC] = enabled }
    suspend fun updateAutoLockSeconds(seconds: Int) = context.dataStore.edit { it[Keys.AUTO_LOCK_SEC] = seconds }
    suspend fun updateScreenPrivacy(enabled: Boolean) = context.dataStore.edit { it[Keys.SCREEN_PRIVACY] = enabled }
    suspend fun updateAutoRecordLogs(enabled: Boolean) = context.dataStore.edit { it[Keys.AUTO_LOGS] = enabled }
    suspend fun updateDoubleTapTab(enabled: Boolean) = context.dataStore.edit { it[Keys.DOUBLE_TAP_TAB] = enabled }
    suspend fun updatePinchZoom(enabled: Boolean) = context.dataStore.edit { it[Keys.PINCH_ZOOM] = enabled }
    suspend fun updateGestureTrackpad(enabled: Boolean) = context.dataStore.edit { it[Keys.GESTURE_TRACKPAD] = enabled }
    suspend fun updateHostsGridView(enabled: Boolean) = context.dataStore.edit { it[Keys.HOSTS_GRID_VIEW] = enabled }
    suspend fun resetAllPreferences() = context.dataStore.edit { it.clear() }
}
