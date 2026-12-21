package com.termiusx.ui.terminal

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import kotlin.math.abs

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
    customExtraKeys: String = "",
    onToggleCtrl: () -> Unit,
    onLockCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onLockAlt: () -> Unit,
    onSendSequence: (String) -> Unit,
    onSendArrow: (ArrowDirection) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    var showFunctionRow by remember { mutableStateOf(false) }

    val isLightScheme = colorScheme.background.luminance() > 0.5f
    val ribbonBg = lerp(
        colorScheme.background,
        colorScheme.foreground,
        if (isLightScheme) 0.07f else 0.10f
    )
    val keyTint = colorScheme.foreground
    val latchedBg = colorScheme.cursor.copy(alpha = 0.22f)
    val latchedFg = colorScheme.cursor
    val lockedFg = if (colorScheme.cursor.luminance() > 0.5f) Color(0xFF0A0F14) else Color.White
    val subtleDivider = colorScheme.foreground.copy(alpha = 0.12f)

    val customSymbols = remember(customExtraKeys) {
        val parsed = customExtraKeys
            .split(',', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        parsed.ifEmpty { listOf("|", "~", "/", "-", "_", ":") }
    }

    fun fireHaptic() {
        if (hapticEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(colorScheme.background)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Surface(
                color = ribbonBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Expandable function keys & common UNIX signals (F1..F12, ^C, ^D, ^Z, ^L, navigation)
                    AnimatedVisibility(
                        visible = showFunctionRow,
                        enter = if (reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                        exit = if (reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val extraKeys = listOf(
                                    "^C" to "\u0003",
                                    "^D" to "\u0004",
                                    "^Z" to "\u001A",
                                    "^L" to "\u000C",
                                    "home" to "\u001B[H",
                                    "end" to "\u001B[F",
                                    "pgup" to "\u001B[5~",
                                    "pgdn" to "\u001B[6~",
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
                                    "{}" to "{}"
                                )
                                extraKeys.forEach { (label, seq) ->
                                    RibbonKeyItem(
                                        label = label,
                                        fontFamily = fontFamily,
                                        isLatched = false,
                                        keyFg = keyTint,
                                        latchedBg = latchedBg,
                                        latchedFg = latchedFg,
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

                    // Cohesive scrollable keycap ribbon with pinned trailing `fn` toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RibbonKeyItem(
                                label = "esc",
                                fontFamily = fontFamily,
                                isLatched = false,
                                keyFg = keyTint,
                                latchedBg = latchedBg,
                                latchedFg = latchedFg,
                                modifier = Modifier.testTag("key_esc"),
                                onClick = { fireHaptic(); onSendSequence("\u001B") }
                            )
                            RibbonKeyItem(
                                label = "tab",
                                fontFamily = fontFamily,
                                isLatched = false,
                                keyFg = keyTint,
                                latchedBg = latchedBg,
                                latchedFg = latchedFg,
                                modifier = Modifier.testTag("key_tab"),
                                onClick = { fireHaptic(); onSendSequence("\t") }
                            )
                            RibbonModifierKeyItem(
                                label = "ctrl",
                                state = ctrlState,
                                fontFamily = fontFamily,
                                keyFg = keyTint,
                                oneShotBg = latchedBg,
                                oneShotFg = latchedFg,
                                lockedBg = colorScheme.cursor,
                                lockedFg = lockedFg,
                                modifier = Modifier.testTag("key_ctrl"),
                                onClick = { fireHaptic(); onToggleCtrl() },
                                onLongClick = { fireHaptic(); onLockCtrl() }
                            )
                            RibbonModifierKeyItem(
                                label = "alt",
                                state = altState,
                                fontFamily = fontFamily,
                                keyFg = keyTint,
                                oneShotBg = latchedBg,
                                oneShotFg = latchedFg,
                                lockedBg = colorScheme.cursor,
                                lockedFg = lockedFg,
                                modifier = Modifier.testTag("key_alt"),
                                onClick = { fireHaptic(); onToggleAlt() },
                                onLongClick = { fireHaptic(); onLockAlt() }
                            )
                            RibbonRepeatIconKey(
                                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Left arrow",
                                tint = keyTint,
                                rippleColor = latchedFg,
                                onClick = { fireHaptic(); onSendArrow(ArrowDirection.LEFT) }
                            )
                            RibbonRepeatIconKey(
                                icon = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Up arrow",
                                tint = keyTint,
                                rippleColor = latchedFg,
                                onClick = { fireHaptic(); onSendArrow(ArrowDirection.UP) }
                            )
                            SpaceTrackpadRibbonKey(
                                fontFamily = fontFamily,
                                keyFg = keyTint,
                                onArrow = { dir ->
                                    fireHaptic()
                                    onSendArrow(dir)
                                },
                                onTapSpace = {
                                    fireHaptic()
                                    onSendSequence(" ")
                                }
                            )
                            RibbonRepeatIconKey(
                                icon = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Down arrow",
                                tint = keyTint,
                                rippleColor = latchedFg,
                                onClick = { fireHaptic(); onSendArrow(ArrowDirection.DOWN) }
                            )
                            RibbonRepeatIconKey(
                                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Right arrow",
                                tint = keyTint,
                                rippleColor = latchedFg,
                                onClick = { fireHaptic(); onSendArrow(ArrowDirection.RIGHT) }
                            )
                            customSymbols.forEach { sym ->
                                RibbonKeyItem(
                                    label = sym,
                                    fontFamily = fontFamily,
                                    isLatched = false,
                                    keyFg = keyTint,
                                    latchedBg = latchedBg,
                                    latchedFg = latchedFg,
                                    onClick = { fireHaptic(); onSendSequence(sym) }
                                )
                            }
                            RibbonKeyItem(
                                label = "shift+tab",
                                fontFamily = fontFamily,
                                isLatched = false,
                                keyFg = keyTint,
                                latchedBg = latchedBg,
                                latchedFg = latchedFg,
                                modifier = Modifier.testTag("key_shift_tab"),
                                onClick = { fireHaptic(); onSendSequence("\u001B[Z") }
                            )
                        }

                        // Subtle vertical divider separating pinned `fn` toggle from scrolling keys
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .width(1.dp)
                                .height(22.dp)
                                .background(subtleDivider)
                        )

                        RibbonKeyItem(
                            label = "fn",
                            fontFamily = fontFamily,
                            isLatched = showFunctionRow,
                            keyFg = if (showFunctionRow) latchedFg else keyTint.copy(alpha = 0.9f),
                            latchedBg = latchedBg,
                            latchedFg = latchedFg,
                            modifier = Modifier.testTag("btn_term_fn_row"),
                            onClick = { fireHaptic(); showFunctionRow = !showFunctionRow }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RibbonKeyItem(
    label: String,
    fontFamily: FontFamily,
    isLatched: Boolean,
    keyFg: Color,
    latchedBg: Color,
    latchedFg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(if (isLatched) latchedBg else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = latchedFg),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontSize = 13.sp,
            fontWeight = if (isLatched) FontWeight.Bold else FontWeight.Medium,
            color = if (isLatched) latchedFg else keyFg,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RibbonModifierKeyItem(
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
    val shape = RoundedCornerShape(10.dp)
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
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontFamily = fontFamily,
                fontSize = 13.sp,
                fontWeight = if (state.isActive) FontWeight.Bold else FontWeight.Medium,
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
private fun RibbonRepeatIconKey(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    rippleColor: Color,
    onClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = Modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .clip(shape)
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
                            delay(320)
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
            .padding(horizontal = 7.dp, vertical = 8.dp),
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

@Composable
private fun SpaceTrackpadRibbonKey(
    fontFamily: FontFamily,
    keyFg: Color,
    onArrow: (ArrowDirection) -> Unit,
    onTapSpace: () -> Unit
) {
    var accX by remember { mutableFloatStateOf(0f) }
    var accY by remember { mutableFloatStateOf(0f) }
    val stepThreshold = 24f
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = Modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(keyFg.copy(alpha = 0.08f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = keyFg),
                role = Role.Button,
                onClick = onTapSpace
            )
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        accX = 0f
                        accY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accX += dragAmount.x
                        accY += dragAmount.y
                        while (abs(accX) >= stepThreshold) {
                            if (accX > 0) {
                                onArrow(ArrowDirection.RIGHT)
                                accX -= stepThreshold
                            } else {
                                onArrow(ArrowDirection.LEFT)
                                accX += stepThreshold
                            }
                        }
                        while (abs(accY) >= stepThreshold) {
                            if (accY > 0) {
                                onArrow(ArrowDirection.DOWN)
                                accY -= stepThreshold
                            } else {
                                onArrow(ArrowDirection.UP)
                                accY += stepThreshold
                            }
                        }
                    }
                )
            }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "space",
            fontFamily = fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = keyFg.copy(alpha = 0.85f)
        )
    }
}
