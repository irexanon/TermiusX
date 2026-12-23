package com.termiusx.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.termiusx.monitor.ServerOpsParsers
import com.termiusx.monitor.WolHostConfig
import com.termiusx.ui.theme.TerminalFontOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "termivault_prefs")

enum class CursorStyle(val label: String) {
    BLOCK("Block"),
    UNDERLINE("Underline"),
    BAR("Vertical Bar")
}

enum class HardwareKeyAction(val label: String) {
    NONE("Disabled"),
    FONT_UP("Increase font size"),
    FONT_DOWN("Decrease font size"),
    CLOSE("Close"),
    HIDE("Hide"),
    PAGE_UP("Terminal Scroll Up"),
    PAGE_DOWN("Terminal Scroll Down"),
    NEXT_TAB("Next Terminal Tab"),
    PREV_TAB("Previous Terminal Tab"),
    CTRL("Latch Ctrl"),
    ESC("Send Esc"),
    TAB("Send Tab")
}

enum class ShakeAction(val label: String) {
    NONE("Disabled"),
    FONT_UP("Increase font size"),
    FONT_DOWN("Decrease font size"),
    CLOSE("Close"),
    HIDE("Hide"),
    PAGE_UP("Terminal Scroll Up"),
    PAGE_DOWN("Terminal Scroll Down"),
    NEXT_TAB("Next Terminal Tab"),
    PREV_TAB("Previous Terminal Tab"),
    CLEAR("Clear Terminal"),
    HIDE_KEYBOARD("Toggle Keyboard"),
    TOGGLE_BROADCAST("Toggle Broadcast Mode")
}

enum class HostSortMode(val label: String) {
    RECENT("Recently Connected"),
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    PROTOCOL("Protocol")
}

data class UserPreferences(
    val hasCompletedOnboarding: Boolean = false,
    val dynamicColorEnabled: Boolean = false,
    val defaultThemeId: String = "termius_dark",
    val terminalFontId: String = TerminalFontOption.JETBRAINS_MONO.id,
    val terminalFontSizeSp: Float = 12f,
    val cursorStyle: CursorStyle = CursorStyle.BLOCK,
    val cursorBlink: Boolean = true,
    val hapticFeedback: Boolean = true,
    val audibleBell: Boolean = false,
    val bellVibration: Boolean = true,
    val keepScreenOn: Boolean = true,
    val scrollbackLines: Int = 4000,
    val biometricLockEnabled: Boolean = false,
    val appPinHash: String = "",
    val autoLockSeconds: Int = 60,
    val screenPrivacyEnabled: Boolean = false,
    val screenshotAllowUntilMs: Long = 0L,
    val autoRecordLogs: Boolean = false,
    val doubleTapTabEnabled: Boolean = false,
    val pinchZoomEnabled: Boolean = true,
    val gestureTrackpadEnabled: Boolean = true,
    val hostsGridView: Boolean = false,
    val hostSortMode: HostSortMode = HostSortMode.RECENT,
    val volumeUpAction: HardwareKeyAction = HardwareKeyAction.NONE,
    val volumeDownAction: HardwareKeyAction = HardwareKeyAction.NONE,
    val shakeAction: ShakeAction = ShakeAction.NONE,
    val customExtraKeys: String = "",
    val keyboardGroupsOrder: String = "common_nav,modifiers,symbols,fn_keys",
    val terminalType: String = "xterm-256color",
    val hotkeysMode: String = "Use Ctrl",
    val cursorSpeed: String = "Normal",
    val keepAliveIntervalSec: Int = 60,
    val keepAliveMaxCount: Int = 1,
    val defaultCompression: Boolean = false,
    val autoReconnectOnNetworkChange: Boolean = true,
    val legacyBackspace: Boolean = false,
    val sftpShowFoldersFirst: Boolean = true,
    val sftpOpenLastPath: Boolean = true,
    val wolConfigs: Map<Long, WolHostConfig> = emptyMap()
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("has_completed_onboarding")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val DEFAULT_THEME = stringPreferencesKey("default_theme_id")
        val TERMINAL_FONT_ID = stringPreferencesKey("terminal_font_id")
        val FONT_SIZE = floatPreferencesKey("terminal_font_size_sp")
        val CURSOR_STYLE = stringPreferencesKey("cursor_style")
        val CURSOR_BLINK = booleanPreferencesKey("cursor_blink")
        val HAPTIC = booleanPreferencesKey("haptic_feedback")
        val BELL = booleanPreferencesKey("audible_bell")
        val BELL_VIBRATION = booleanPreferencesKey("bell_vibration")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SCROLLBACK_LINES = intPreferencesKey("scrollback_lines")
        val BIOMETRIC = booleanPreferencesKey("biometric_lock_enabled")
        val APP_PIN_HASH = stringPreferencesKey("app_pin_hash")
        val AUTO_LOCK_SEC = intPreferencesKey("auto_lock_seconds")
        val SCREEN_PRIVACY = booleanPreferencesKey("screen_privacy_enabled")
        val SCREENSHOT_ALLOW_UNTIL = longPreferencesKey("screenshot_allow_until_ms")
        val AUTO_LOGS = booleanPreferencesKey("auto_record_logs")
        val DOUBLE_TAP_TAB = booleanPreferencesKey("double_tap_tab")
        val PINCH_ZOOM = booleanPreferencesKey("pinch_zoom")
        val GESTURE_TRACKPAD = booleanPreferencesKey("gesture_trackpad")
        val HOSTS_GRID_VIEW = booleanPreferencesKey("hosts_grid_view")
        val HOST_SORT_MODE = stringPreferencesKey("host_sort_mode")
        val VOL_UP_ACTION = stringPreferencesKey("volume_up_action")
        val VOL_DOWN_ACTION = stringPreferencesKey("volume_down_action")
        val SHAKE_ACTION = stringPreferencesKey("shake_action")
        val CUSTOM_EXTRA_KEYS = stringPreferencesKey("custom_extra_keys")
        val KEYBOARD_GROUPS_ORDER = stringPreferencesKey("keyboard_groups_order")
        val TERMINAL_TYPE = stringPreferencesKey("terminal_type")
        val HOTKEYS_MODE = stringPreferencesKey("hotkeys_mode")
        val CURSOR_SPEED = stringPreferencesKey("cursor_speed")
        val KEEP_ALIVE_INTERVAL = intPreferencesKey("keep_alive_interval_sec")
        val KEEP_ALIVE_MAX_COUNT = intPreferencesKey("keep_alive_max_count")
        val DEFAULT_COMPRESSION = booleanPreferencesKey("default_compression")
        val AUTO_RECONNECT_NET = booleanPreferencesKey("auto_reconnect_network")
        val LEGACY_BACKSPACE = booleanPreferencesKey("legacy_backspace")
        val SFTP_FOLDERS_FIRST = booleanPreferencesKey("sftp_folders_first")
        val SFTP_OPEN_LAST_PATH = booleanPreferencesKey("sftp_open_last_path")
        val WOL_CONFIGS = stringPreferencesKey("wol_configs_v1")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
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
            bellVibration = prefs[Keys.BELL_VIBRATION] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            scrollbackLines = prefs[Keys.SCROLLBACK_LINES] ?: 4000,
            biometricLockEnabled = prefs[Keys.BIOMETRIC] ?: false,
            appPinHash = prefs[Keys.APP_PIN_HASH] ?: "",
            autoLockSeconds = prefs[Keys.AUTO_LOCK_SEC] ?: 60,
            screenPrivacyEnabled = prefs[Keys.SCREEN_PRIVACY] ?: false,
            screenshotAllowUntilMs = prefs[Keys.SCREENSHOT_ALLOW_UNTIL] ?: 0L,
            autoRecordLogs = prefs[Keys.AUTO_LOGS] ?: false,
            doubleTapTabEnabled = prefs[Keys.DOUBLE_TAP_TAB] ?: false,
            pinchZoomEnabled = prefs[Keys.PINCH_ZOOM] ?: true,
            gestureTrackpadEnabled = prefs[Keys.GESTURE_TRACKPAD] ?: true,
            hostsGridView = prefs[Keys.HOSTS_GRID_VIEW] ?: false,
            hostSortMode = prefs[Keys.HOST_SORT_MODE]?.let {
                runCatching { HostSortMode.valueOf(it) }.getOrNull()
            } ?: HostSortMode.RECENT,
            volumeUpAction = prefs[Keys.VOL_UP_ACTION]?.let {
                runCatching { HardwareKeyAction.valueOf(it) }.getOrNull()
            } ?: HardwareKeyAction.NONE,
            volumeDownAction = prefs[Keys.VOL_DOWN_ACTION]?.let {
                runCatching { HardwareKeyAction.valueOf(it) }.getOrNull()
            } ?: HardwareKeyAction.NONE,
            shakeAction = prefs[Keys.SHAKE_ACTION]?.let {
                runCatching { ShakeAction.valueOf(it) }.getOrNull()
            } ?: ShakeAction.NONE,
            customExtraKeys = prefs[Keys.CUSTOM_EXTRA_KEYS] ?: "",
            keyboardGroupsOrder = prefs[Keys.KEYBOARD_GROUPS_ORDER] ?: "common_nav,modifiers,symbols,fn_keys",
            terminalType = prefs[Keys.TERMINAL_TYPE] ?: "xterm-256color",
            hotkeysMode = prefs[Keys.HOTKEYS_MODE] ?: "Use Ctrl",
            cursorSpeed = prefs[Keys.CURSOR_SPEED] ?: "Normal",
            keepAliveIntervalSec = prefs[Keys.KEEP_ALIVE_INTERVAL] ?: 60,
            keepAliveMaxCount = prefs[Keys.KEEP_ALIVE_MAX_COUNT] ?: 1,
            defaultCompression = prefs[Keys.DEFAULT_COMPRESSION] ?: false,
            autoReconnectOnNetworkChange = prefs[Keys.AUTO_RECONNECT_NET] ?: true,
            legacyBackspace = prefs[Keys.LEGACY_BACKSPACE] ?: false,
            sftpShowFoldersFirst = prefs[Keys.SFTP_FOLDERS_FIRST] ?: true,
            sftpOpenLastPath = prefs[Keys.SFTP_OPEN_LAST_PATH] ?: true,
            wolConfigs = ServerOpsParsers.decodeWolConfigs(prefs[Keys.WOL_CONFIGS].orEmpty())
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) = context.dataStore.edit { it[Keys.ONBOARDING_DONE] = completed }
    suspend fun updateDynamicColor(enabled: Boolean) = context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    suspend fun updateTheme(themeId: String) = context.dataStore.edit { it[Keys.DEFAULT_THEME] = themeId }
    suspend fun updateTerminalFont(fontId: String) = context.dataStore.edit { it[Keys.TERMINAL_FONT_ID] = fontId }
    suspend fun updateFontSize(sizeSp: Float) = context.dataStore.edit {
        it[Keys.FONT_SIZE] = sizeSp.coerceIn(8f, 28f)
    }
    suspend fun updateCursorStyle(style: CursorStyle) = context.dataStore.edit { it[Keys.CURSOR_STYLE] = style.name }
    suspend fun updateCursorBlink(enabled: Boolean) = context.dataStore.edit { it[Keys.CURSOR_BLINK] = enabled }
    suspend fun updateHapticFeedback(enabled: Boolean) = context.dataStore.edit { it[Keys.HAPTIC] = enabled }
    suspend fun updateAudibleBell(enabled: Boolean) = context.dataStore.edit { it[Keys.BELL] = enabled }
    suspend fun updateBellVibration(enabled: Boolean) = context.dataStore.edit { it[Keys.BELL_VIBRATION] = enabled }
    suspend fun updateKeepScreenOn(enabled: Boolean) = context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    suspend fun updateScrollbackLines(lines: Int) = context.dataStore.edit { it[Keys.SCROLLBACK_LINES] = lines.coerceIn(500, 25000) }
    suspend fun updateBiometricLock(enabled: Boolean) = context.dataStore.edit { it[Keys.BIOMETRIC] = enabled }
    suspend fun updateAppPinHash(hash: String) = context.dataStore.edit { it[Keys.APP_PIN_HASH] = hash }
    suspend fun updateAutoLockSeconds(seconds: Int) = context.dataStore.edit { it[Keys.AUTO_LOCK_SEC] = seconds }
    suspend fun updateScreenPrivacy(enabled: Boolean) = context.dataStore.edit {
        it[Keys.SCREEN_PRIVACY] = enabled
        if (enabled) it[Keys.SCREENSHOT_ALLOW_UNTIL] = 0L
    }
    suspend fun allowScreenshotsTemporarily(untilMs: Long) = context.dataStore.edit {
        it[Keys.SCREENSHOT_ALLOW_UNTIL] = untilMs
    }
    suspend fun updateAutoRecordLogs(enabled: Boolean) = context.dataStore.edit { it[Keys.AUTO_LOGS] = enabled }
    suspend fun updateDoubleTapTab(enabled: Boolean) = context.dataStore.edit { it[Keys.DOUBLE_TAP_TAB] = enabled }
    suspend fun updatePinchZoom(enabled: Boolean) = context.dataStore.edit { it[Keys.PINCH_ZOOM] = enabled }
    suspend fun updateGestureTrackpad(enabled: Boolean) = context.dataStore.edit { it[Keys.GESTURE_TRACKPAD] = enabled }
    suspend fun updateHostsGridView(enabled: Boolean) = context.dataStore.edit { it[Keys.HOSTS_GRID_VIEW] = enabled }
    suspend fun updateHostSortMode(mode: HostSortMode) = context.dataStore.edit { it[Keys.HOST_SORT_MODE] = mode.name }
    suspend fun updateVolumeUpAction(action: HardwareKeyAction) = context.dataStore.edit { it[Keys.VOL_UP_ACTION] = action.name }
    suspend fun updateVolumeDownAction(action: HardwareKeyAction) = context.dataStore.edit { it[Keys.VOL_DOWN_ACTION] = action.name }
    suspend fun updateShakeAction(action: ShakeAction) = context.dataStore.edit { it[Keys.SHAKE_ACTION] = action.name }
    suspend fun updateCustomExtraKeys(raw: String) = context.dataStore.edit { it[Keys.CUSTOM_EXTRA_KEYS] = raw }
    suspend fun updateKeyboardGroupsOrder(order: String) = context.dataStore.edit { it[Keys.KEYBOARD_GROUPS_ORDER] = order }
    suspend fun updateTerminalType(type: String) = context.dataStore.edit { it[Keys.TERMINAL_TYPE] = type }
    suspend fun updateHotkeysMode(mode: String) = context.dataStore.edit { it[Keys.HOTKEYS_MODE] = mode }
    suspend fun updateCursorSpeed(speed: String) = context.dataStore.edit { it[Keys.CURSOR_SPEED] = speed }
    suspend fun updateKeepAliveIntervalSec(sec: Int) = context.dataStore.edit { it[Keys.KEEP_ALIVE_INTERVAL] = sec.coerceIn(0, 3600) }
    suspend fun updateKeepAliveMaxCount(count: Int) = context.dataStore.edit { it[Keys.KEEP_ALIVE_MAX_COUNT] = count.coerceIn(1, 20) }
    suspend fun updateDefaultCompression(enabled: Boolean) = context.dataStore.edit { it[Keys.DEFAULT_COMPRESSION] = enabled }
    suspend fun updateAutoReconnectOnNetworkChange(enabled: Boolean) = context.dataStore.edit { it[Keys.AUTO_RECONNECT_NET] = enabled }
    suspend fun updateLegacyBackspace(enabled: Boolean) = context.dataStore.edit { it[Keys.LEGACY_BACKSPACE] = enabled }
    suspend fun updateSftpShowFoldersFirst(enabled: Boolean) = context.dataStore.edit { it[Keys.SFTP_FOLDERS_FIRST] = enabled }
    suspend fun updateSftpOpenLastPath(enabled: Boolean) = context.dataStore.edit { it[Keys.SFTP_OPEN_LAST_PATH] = enabled }
    suspend fun saveWolConfig(hostId: Long, config: WolHostConfig?) = context.dataStore.edit { prefs ->
        val current = ServerOpsParsers.decodeWolConfigs(prefs[Keys.WOL_CONFIGS].orEmpty()).toMutableMap()
        if (config == null || config.macAddress.isBlank()) {
            current.remove(hostId)
        } else {
            val normalized = ServerOpsParsers.normalizeMacAddress(config.macAddress) ?: return@edit
            current[hostId] = config.copy(macAddress = normalized)
        }
        prefs[Keys.WOL_CONFIGS] = ServerOpsParsers.encodeWolConfigs(current)
    }

    suspend fun resetAllPreferences() = context.dataStore.edit { prefs ->
        val done = prefs[Keys.ONBOARDING_DONE] ?: true
        prefs.clear()
        prefs[Keys.ONBOARDING_DONE] = done
    }
}
