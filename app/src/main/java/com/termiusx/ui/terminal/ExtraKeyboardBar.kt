package com.termiusx.ui.terminal

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.termiusx.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ModifierKeyState {
    OFF,
    ONE_SHOT,
    LOCKED;

    val isActive: Boolean get() = this != OFF
}

@Composable
fun ExtraKeyboardBar(
    colorScheme: TerminalColorScheme,
    fontFamily: FontFamily = JetBrainsMonoFamily,
    ctrlState: ModifierKeyState,
    altState: ModifierKeyState,
    hapticEnabled: Boolean,
    isImeVisible: Boolean,
    customExtraKeys: String = "",
    onToggleCtrl: () -> Unit,
    onLockCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onLockAlt: () -> Unit,
    onSendSequence: (String) -> Unit,
    onSendArrow: (ArrowDirection) -> Unit,
    onPaste: () -> Unit,
    onToggleKeyboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    var showFunctionRow by remember { mutableStateOf(false) }

    val isLightScheme = colorScheme.background.luminance() > 0.5f
    val barBg = lerp(
        colorScheme.background,
        colorScheme.foreground,
        if (isLightScheme) 0.06f else 0.09f
    )
    val keyBg = lerp(
        colorScheme.background,
        colorScheme.foreground,
        if (isLightScheme) 0.11f else 0.15f
    )
    val keyFg = colorScheme.foreground
    val accent = colorScheme.cursor
    val accentOnSolid = if (accent.luminance() > 0.5f) Color(0xFF0A0F14) else Color.White
    val subtleDivider = colorScheme.foreground.copy(alpha = 0.14f)

    val customSymbols = remember(customExtraKeys) {
        val parsed = customExtraKeys
            .split(',', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        parsed.ifEmpty { listOf("|", "/", "-", "~", "_", ":") }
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
            HorizontalDivider(color = subtleDivider, thickness = 1.dp)

            AnimatedVisibility(
                visible = showFunctionRow,
                enter = if (reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                exit = if (reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val fnKeys = listOf(
                            "^C" to "\u0003",
                            "^D" to "\u0004",
                            "^Z" to "\u001A",
                            "^L" to "\u000C",
                            "^A" to "\u0001",
                            "^E" to "\u0005",
                            "^R" to "\u0012",
                            "Home" to "\u001B[H",
                            "End" to "\u001B[F",
                            "PgUp" to "\u001B[5~",
                            "PgDn" to "\u001B[6~",
                            "S-Tab" to "\u001B[Z",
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
                            "F12" to "\u001B[24~",
                            "&&" to "&&",
                            ">" to ">",
                            "{}" to "{}",
                            "[]" to "[]"
                        )
                        fnKeys.forEach { (label, seq) ->
                            KeyCap(
                                label = label,
                                fontFamily = fontFamily,
                                background = keyBg,
                                contentColor = keyFg,
                                rippleColor = accent,
                                onClick = {
                                    fireHaptic()
                                    onSendSequence(seq)
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = subtleDivider, thickness = 1.dp)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KeyCap(
                        label = "ESC",
                        fontFamily = fontFamily,
                        background = keyBg,
                        contentColor = keyFg,
                        rippleColor = accent,
                        modifier = Modifier.testTag("key_esc"),
                        onClick = { fireHaptic(); onSendSequence("\u001B") }
                    )
                    KeyCap(
                        label = "TAB",
                        fontFamily = fontFamily,
                        background = keyBg,
                        contentColor = keyFg,
                        rippleColor = accent,
                        modifier = Modifier.testTag("key_tab"),
                        onClick = { fireHaptic(); onSendSequence("\t") }
                    )
                    ModifierKeyCap(
                        label = "CTRL",
                        state = ctrlState,
                        fontFamily = fontFamily,
                        idleBg = keyBg,
                        idleFg = keyFg,
                        accent = accent,
                        accentOnSolid = accentOnSolid,
                        modifier = Modifier.testTag("key_ctrl"),
                        onClick = { fireHaptic(); onToggleCtrl() },
                        onLongClick = { fireHaptic(); onLockCtrl() }
                    )
                    ModifierKeyCap(
                        label = "ALT",
                        state = altState,
                        fontFamily = fontFamily,
                        idleBg = keyBg,
                        idleFg = keyFg,
                        accent = accent,
                        accentOnSolid = accentOnSolid,
                        modifier = Modifier.testTag("key_alt"),
                        onClick = { fireHaptic(); onToggleAlt() },
                        onLongClick = { fireHaptic(); onLockAlt() }
                    )

                    RepeatIconKeyCap(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Left arrow",
                        background = keyBg,
                        tint = keyFg,
                        rippleColor = accent,
                        onClick = { fireHaptic(); onSendArrow(ArrowDirection.LEFT) }
                    )
                    RepeatIconKeyCap(
                        icon = Icons.Filled.KeyboardArrowUp,
                        contentDescription = "Up arrow",
                        background = keyBg,
                        tint = keyFg,
                        rippleColor = accent,
                        onClick = { fireHaptic(); onSendArrow(ArrowDirection.UP) }
                    )
                    RepeatIconKeyCap(
                        icon = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Down arrow",
                        background = keyBg,
                        tint = keyFg,
                        rippleColor = accent,
                        onClick = { fireHaptic(); onSendArrow(ArrowDirection.DOWN) }
                    )
                    RepeatIconKeyCap(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Right arrow",
                        background = keyBg,
                        tint = keyFg,
                        rippleColor = accent,
                        onClick = { fireHaptic(); onSendArrow(ArrowDirection.RIGHT) }
                    )

                    KeyCap(
                        label = "^C",
                        fontFamily = fontFamily,
                        background = keyBg,
                        contentColor = keyFg,
                        rippleColor = accent,
                        modifier = Modifier.testTag("key_ctrl_c"),
                        onClick = { fireHaptic(); onSendSequence("\u0003") }
                    )

                    customSymbols.forEach { sym ->
                        KeyCap(
                            label = sym,
                            fontFamily = fontFamily,
                            background = keyBg,
                            contentColor = keyFg,
                            rippleColor = accent,
                            onClick = { fireHaptic(); onSendSequence(sym) }
                        )
                    }

                    IconKeyCap(
                        icon = Icons.Filled.ContentPaste,
                        contentDescription = "Paste",
                        background = keyBg,
                        tint = keyFg,
                        rippleColor = accent,
                        modifier = Modifier.testTag("key_paste"),
                        onClick = { fireHaptic(); onPaste() }
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(1.dp)
                        .height(22.dp)
                        .background(subtleDivider)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KeyCap(
                        label = "Fn",
                        fontFamily = fontFamily,
                        background = if (showFunctionRow) accent.copy(alpha = 0.24f) else keyBg,
                        contentColor = if (showFunctionRow) accent else keyFg,
                        rippleColor = accent,
                        isBold = showFunctionRow,
                        modifier = Modifier.testTag("btn_term_fn_row"),
                        onClick = { fireHaptic(); showFunctionRow = !showFunctionRow }
                    )
                    IconKeyCap(
                        icon = if (isImeVisible) Icons.Filled.KeyboardHide else Icons.Filled.Keyboard,
                        contentDescription = if (isImeVisible) "Hide keyboard" else "Show keyboard",
                        background = keyBg,
                        tint = accent,
                        rippleColor = accent,
                        modifier = Modifier.testTag("btn_term_toggle_keyboard"),
                        onClick = { fireHaptic(); onToggleKeyboard() }
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyCap(
    label: String,
    fontFamily: FontFamily,
    background: Color,
    contentColor: Color,
    rippleColor: Color,
    onClick: () -> Unit,
    isBold: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(shape)
            .background(background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = rippleColor),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontSize = 12.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ModifierKeyCap(
    label: String,
    state: ModifierKeyState,
    fontFamily: FontFamily,
    idleBg: Color,
    idleFg: Color,
    accent: Color,
    accentOnSolid: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val bg = when (state) {
        ModifierKeyState.OFF -> idleBg
        ModifierKeyState.ONE_SHOT -> accent.copy(alpha = 0.24f)
        ModifierKeyState.LOCKED -> accent
    }
    val fg = when (state) {
        ModifierKeyState.OFF -> idleFg
        ModifierKeyState.ONE_SHOT -> accent
        ModifierKeyState.LOCKED -> accentOnSolid
    }
    Box(
        modifier = modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .then(
                if (state == ModifierKeyState.ONE_SHOT) {
                    Modifier.border(1.dp, accent.copy(alpha = 0.75f), shape)
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = accent),
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                fontFamily = fontFamily,
                fontSize = 12.sp,
                fontWeight = if (state.isActive) FontWeight.Bold else FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
            if (state == ModifierKeyState.LOCKED) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accentOnSolid)
                )
            }
        }
    }
}

@Composable
private fun IconKeyCap(
    icon: ImageVector,
    contentDescription: String,
    background: Color,
    tint: Color,
    rippleColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .size(width = 36.dp, height = 34.dp)
            .clip(shape)
            .background(background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = rippleColor),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun RepeatIconKeyCap(
    icon: ImageVector,
    contentDescription: String,
    background: Color,
    tint: Color,
    rippleColor: Color,
    onClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .size(width = 34.dp, height = 34.dp)
            .clip(shape)
            .background(background)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .indication(interactionSource, ripple(color = rippleColor))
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
                                delay(55)
                            }
                        }
                        val released = tryAwaitRelease()
                        repeatJob.cancel()
                        interactionSource.tryEmit(
                            if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press)
                        )
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}
