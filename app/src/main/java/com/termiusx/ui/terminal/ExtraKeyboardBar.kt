package com.termiusx.ui.terminal

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.terminal.ArrowDirection
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TerminalColorScheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ModifierKeyState {
    OFF,
    ONE_SHOT,
    LOCKED;

    val isActive: Boolean get() = this != OFF
}

enum class ExtraKeyboardGroup(
    val id: String,
    val title: String,
    val previewKeys: String
) {
    COMMON_NAV(
        id = "common_nav",
        title = "Essentials & Arrows",
        previewKeys = "shift+tab  ctrl  esc  ←  ↑  ↓  →  alt  tab"
    ),
    SIGNALS(
        id = "signals",
        title = "UNIX Signals",
        previewKeys = "^C  ^D  ^Z  ^L"
    ),
    PAGE_NAV(
        id = "page_nav",
        title = "Page Navigation",
        previewKeys = "home  end  pgup  pgdn  del"
    ),
    TMUX(
        id = "tmux",
        title = "Tmux Shortcuts",
        previewKeys = "^B  new  next  prev  split"
    ),
    SYMBOLS(
        id = "symbols",
        title = "Programming Symbols",
        previewKeys = "|  ~  /  -  _  :  &&  >  {}"
    ),
    FN_KEYS(
        id = "fn_keys",
        title = "Function Keys",
        previewKeys = "F1  F2  F3  ...  F12"
    );

    companion object {
        val defaultOrder: List<ExtraKeyboardGroup> = listOf(
            COMMON_NAV,
            SIGNALS,
            PAGE_NAV,
            SYMBOLS,
            FN_KEYS
        )

        fun parseEnabled(raw: String): List<ExtraKeyboardGroup> {
            if (raw.isBlank()) return defaultOrder
            val resolved = raw.split(",")
                .map { it.trim().lowercase() }
                .mapNotNull { token ->
                    when (token) {
                        "common_nav" -> COMMON_NAV
                        "modifiers", "signals" -> SIGNALS
                        "page_nav", "navigation" -> PAGE_NAV
                        "tmux" -> TMUX
                        "symbols" -> SYMBOLS
                        "fn_keys" -> FN_KEYS
                        else -> entries.firstOrNull { it.id == token }
                    }
                }
                .distinct()
            return resolved.ifEmpty { listOf(COMMON_NAV) }
        }

        fun serialize(groups: List<ExtraKeyboardGroup>): String =
            groups.distinct().joinToString(",") { it.id }
    }
}

@Composable
fun ExtraKeyboardBar(
    colorScheme: TerminalColorScheme,
    fontFamily: FontFamily = JetBrainsMonoFamily,
    ctrlState: ModifierKeyState,
    altState: ModifierKeyState,
    hapticEnabled: Boolean,
    customExtraKeys: String = "",
    keyboardGroupsOrder: String = "common_nav,signals,page_nav,symbols,fn_keys",
    onToggleCtrl: () -> Unit,
    onLockCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onLockAlt: () -> Unit,
    onSendSequence: (String) -> Unit,
    onSendArrow: (ArrowDirection) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val isLightScheme = colorScheme.background.luminance() > 0.5f

    val barBg = lerp(
        colorScheme.background,
        colorScheme.foreground,
        if (isLightScheme) 0.08f else 0.09f
    )
    val topHairline = colorScheme.foreground.copy(alpha = if (isLightScheme) 0.10f else 0.08f)
    val accentKeyColor = colorScheme.cursor
    val secondaryKeyColor = colorScheme.foreground.copy(alpha = 0.90f)
    val latchedBg = colorScheme.cursor.copy(alpha = 0.24f)
    val lockedFg = if (colorScheme.cursor.luminance() > 0.5f) Color(0xFF0A0F14) else Color.White
    val groupSepColor = colorScheme.foreground.copy(alpha = 0.14f)

    val enabledGroups = remember(keyboardGroupsOrder) {
        ExtraKeyboardGroup.parseEnabled(keyboardGroupsOrder)
    }

    val customSymbols = remember(customExtraKeys) {
        val parsed = customExtraKeys
            .split(',', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        parsed.ifEmpty { listOf("|", "~", "/", "-", "_", ":", "&&", ">", "{}") }
    }

    fun fireHaptic() {
        if (hapticEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(barBg)
        ) {
            HorizontalDivider(thickness = 0.5.dp, color = topHairline)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                enabledGroups.forEachIndexed { groupIdx, group ->
                    if (groupIdx > 0) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .width(1.dp)
                                .height(20.dp)
                                .background(groupSepColor)
                        )
                    }

                    when (group) {
                        ExtraKeyboardGroup.COMMON_NAV -> {
                            FlushKeyItem(
                                label = "shift+tab",
                                fontFamily = fontFamily,
                                keyFg = accentKeyColor,
                                rippleColor = accentKeyColor,
                                modifier = Modifier.testTag("key_shift_tab"),
                                onClick = { fireHaptic(); onSendSequence("\u001B[Z") }
                            )
                            FlushModifierKeyItem(
                                label = "ctrl",
                                state = ctrlState,
                                fontFamily = fontFamily,
                                keyFg = accentKeyColor,
                                oneShotBg = latchedBg,
                                oneShotFg = accentKeyColor,
                                lockedBg = accentKeyColor,
                                lockedFg = lockedFg,
                                modifier = Modifier.testTag("key_ctrl"),
                                onClick = { fireHaptic(); onToggleCtrl() },
                                onLongClick = { fireHaptic(); onLockCtrl() }
                            )
                            FlushKeyItem(
                                label = "esc",
                                fontFamily = fontFamily,
                                keyFg = accentKeyColor,
                                rippleColor = accentKeyColor,
                                modifier = Modifier.testTag("key_esc"),
                                onClick = { fireHaptic(); onSendSequence("\u001B") }
                            )
                            FlushRepeatIconKey(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Left arrow",
                                tint = accentKeyColor,
                                onClick = { fireHaptic(); onSendArrow(ArrowDirection.LEFT) }
                            )
                            FlushRepeatIconKey(
                                icon = Icons.Filled.ArrowUpward,
                                contentDescription = "Up arrow",
                                tint = accentKeyColor,
                                onClick = { fireHaptic(); onSendArrow(ArrowDirection.UP) }
                            )
                            FlushRepeatIconKey(
                                icon = Icons.Filled.ArrowDownward,
                                contentDescription = "Down arrow",
                                tint = accentKeyColor,
                                onClick = { fireHaptic(); onSendArrow(ArrowDirection.DOWN) }
                            )
                            FlushRepeatIconKey(
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Right arrow",
                                tint = accentKeyColor,
                                onClick = { fireHaptic(); onSendArrow(ArrowDirection.RIGHT) }
                            )
                            FlushModifierKeyItem(
                                label = "alt",
                                state = altState,
                                fontFamily = fontFamily,
                                keyFg = accentKeyColor,
                                oneShotBg = latchedBg,
                                oneShotFg = accentKeyColor,
                                lockedBg = accentKeyColor,
                                lockedFg = lockedFg,
                                modifier = Modifier.testTag("key_alt"),
                                onClick = { fireHaptic(); onToggleAlt() },
                                onLongClick = { fireHaptic(); onLockAlt() }
                            )
                            FlushKeyItem(
                                label = "tab",
                                fontFamily = fontFamily,
                                keyFg = accentKeyColor,
                                rippleColor = accentKeyColor,
                                modifier = Modifier.testTag("key_tab"),
                                onClick = { fireHaptic(); onSendSequence("\t") }
                            )
                        }

                        ExtraKeyboardGroup.SIGNALS -> {
                            val signals = listOf(
                                "^C" to "\u0003",
                                "^D" to "\u0004",
                                "^Z" to "\u001A",
                                "^L" to "\u000C"
                            )
                            signals.forEach { (lbl, seq) ->
                                FlushKeyItem(
                                    label = lbl,
                                    fontFamily = fontFamily,
                                    keyFg = secondaryKeyColor,
                                    rippleColor = accentKeyColor,
                                    onClick = { fireHaptic(); onSendSequence(seq) }
                                )
                            }
                        }

                        ExtraKeyboardGroup.PAGE_NAV -> {
                            val nav = listOf(
                                "home" to "\u001B[H",
                                "end" to "\u001B[F",
                                "pgup" to "\u001B[5~",
                                "pgdn" to "\u001B[6~",
                                "del" to "\u001B[3~"
                            )
                            nav.forEach { (lbl, seq) ->
                                FlushKeyItem(
                                    label = lbl,
                                    fontFamily = fontFamily,
                                    keyFg = secondaryKeyColor,
                                    rippleColor = accentKeyColor,
                                    onClick = { fireHaptic(); onSendSequence(seq) }
                                )
                            }
                        }

                        ExtraKeyboardGroup.TMUX -> {
                            val tmux = listOf(
                                "^B" to "\u0002",
                                "new" to "\u0002c",
                                "next" to "\u0002n",
                                "prev" to "\u0002p",
                                "vsplit" to "\u0002%",
                                "hsplit" to "\u0002\"",
                                "detach" to "\u0002d"
                            )
                            tmux.forEach { (lbl, seq) ->
                                FlushKeyItem(
                                    label = lbl,
                                    fontFamily = fontFamily,
                                    keyFg = secondaryKeyColor,
                                    rippleColor = accentKeyColor,
                                    onClick = { fireHaptic(); onSendSequence(seq) }
                                )
                            }
                        }

                        ExtraKeyboardGroup.SYMBOLS -> {
                            customSymbols.forEach { sym ->
                                FlushKeyItem(
                                    label = sym,
                                    fontFamily = fontFamily,
                                    keyFg = secondaryKeyColor,
                                    rippleColor = accentKeyColor,
                                    onClick = { fireHaptic(); onSendSequence(sym) }
                                )
                            }
                        }

                        ExtraKeyboardGroup.FN_KEYS -> {
                            val fn = listOf(
                                "F1" to "\u001BOP",
                                "F2" to "\u001BOQ",
                                "F3" to "\u001BOR",
                                "F4" to "\u001BOS",
                                "F5" to "\u001B[15~",
                                "F6" to "\u001B[17~",
                                "F7" to "\u001B[18~",
                                "F8" to "\u001B[19~",
                                "F9" to "\u001B[20~",
                                "F10" to "\u001B[21~",
                                "F11" to "\u001B[23~",
                                "F12" to "\u001B[24~"
                            )
                            fn.forEach { (lbl, seq) ->
                                FlushKeyItem(
                                    label = lbl,
                                    fontFamily = fontFamily,
                                    keyFg = secondaryKeyColor,
                                    rippleColor = accentKeyColor,
                                    onClick = { fireHaptic(); onSendSequence(seq) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlushKeyItem(
    label: String,
    fontFamily: FontFamily,
    keyFg: Color,
    rippleColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = rippleColor),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 5.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = keyFg,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FlushModifierKeyItem(
    label: String,
    state: ModifierKeyState,
    fontFamily: FontFamily,
    keyFg: Color,
    oneShotBg: Color,
    oneShotFg: Color,
    lockedBg: Color,
    lockedFg: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val bg = when (state) {
        ModifierKeyState.OFF -> Color.Transparent
        ModifierKeyState.ONE_SHOT -> oneShotBg
        ModifierKeyState.LOCKED -> lockedBg
    }
    val fg = when (state) {
        ModifierKeyState.OFF -> keyFg
        ModifierKeyState.ONE_SHOT -> oneShotFg
        ModifierKeyState.LOCKED -> lockedFg
    }
    Box(
        modifier = modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(bg)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = oneShotFg),
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 5.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                fontFamily = fontFamily,
                fontSize = 12.5.sp,
                fontWeight = if (state.isActive) FontWeight.Bold else FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
            if (state == ModifierKeyState.LOCKED) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(lockedFg)
                )
            }
        }
    }
}

@Composable
private fun FlushRepeatIconKey(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = Modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .clip(shape)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .indication(interactionSource, ripple(color = tint))
            .pointerInput(onClick) {
                detectTapGestures(
                    onPress = { offset ->
                        val press = PressInteraction.Press(offset)
                        interactionSource.tryEmit(press)
                        onClick()
                        val repeatJob = scope.launch {
                            delay(300)
                            while (true) {
                                onClick()
                                delay(65)
                            }
                        }
                        val released = tryAwaitRelease()
                        repeatJob.cancel()
                        interactionSource.tryEmit(
                            if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press)
                        )
                    }
                )
            }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(17.dp)
        )
    }
}
