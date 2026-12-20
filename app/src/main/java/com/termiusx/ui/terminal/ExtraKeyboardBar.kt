package com.termiusx.ui.terminal

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TerminalColorScheme
import com.termiusx.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun ExtraKeyboardBar(
    colorScheme: TerminalColorScheme,
    ctrlLatched: Boolean,
    altLatched: Boolean,
    hapticEnabled: Boolean,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onSendSequence: (String) -> Unit,
    onOpenSnippets: () -> Unit,
    onPasteClipboard: () -> Unit,
    onToggleKeyboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    var showFunctionRow by remember { mutableStateOf(false) }

    val isLightScheme = colorScheme.background.luminance() > 0.5f
    val ribbonBg = lerp(
        colorScheme.background,
        colorScheme.foreground,
        if (isLightScheme) 0.08f else 0.11f
    )
    val keyTint = colorScheme.foreground
    val latchedBg = colorScheme.cursor.copy(alpha = 0.22f)
    val latchedFg = colorScheme.cursor
    val subtleDivider = colorScheme.foreground.copy(alpha = 0.12f)

    fun fireHaptic() {
        if (hapticEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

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
                // Optional expandable F1-F12 & signal ribbon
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
                                "|" to "|",
                                ">" to ">",
                                "{}" to "{}"
                            )
                            extraKeys.forEach { (label, seq) ->
                                RibbonKeyItem(
                                    label = label,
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

                // Cohesive Termius-style borderless keycap ribbon
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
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
                            label = "shift+tab",
                            isLatched = false,
                            keyFg = keyTint,
                            latchedBg = latchedBg,
                            latchedFg = latchedFg,
                            modifier = Modifier.testTag("key_shift_tab"),
                            onClick = { fireHaptic(); onSendSequence("\u001B[Z") }
                        )
                        RibbonKeyItem(
                            label = "ctrl",
                            isLatched = ctrlLatched,
                            keyFg = keyTint,
                            latchedBg = latchedBg,
                            latchedFg = latchedFg,
                            modifier = Modifier.testTag("key_ctrl"),
                            onClick = { fireHaptic(); onToggleCtrl() }
                        )
                        RibbonKeyItem(
                            label = "esc",
                            isLatched = false,
                            keyFg = keyTint,
                            latchedBg = latchedBg,
                            latchedFg = latchedFg,
                            modifier = Modifier.testTag("key_esc"),
                            onClick = { fireHaptic(); onSendSequence("\u001B") }
                        )
                        RibbonKeyItem(
                            label = "tab",
                            isLatched = false,
                            keyFg = keyTint,
                            latchedBg = latchedBg,
                            latchedFg = latchedFg,
                            modifier = Modifier.testTag("key_tab"),
                            onClick = { fireHaptic(); onSendSequence("\t") }
                        )
                        RibbonKeyItem(
                            label = "alt",
                            isLatched = altLatched,
                            keyFg = keyTint,
                            latchedBg = latchedBg,
                            latchedFg = latchedFg,
                            modifier = Modifier.testTag("key_alt"),
                            onClick = { fireHaptic(); onToggleAlt() }
                        )

                        RibbonRepeatIconKey(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Left arrow",
                            tint = keyTint,
                            onClick = { fireHaptic(); onSendSequence("\u001B[D") }
                        )
                        RibbonRepeatIconKey(
                            icon = Icons.Filled.KeyboardArrowUp,
                            contentDescription = "Up arrow",
                            tint = keyTint,
                            onClick = { fireHaptic(); onSendSequence("\u001B[A") }
                        )
                        RibbonRepeatIconKey(
                            icon = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Down arrow",
                            tint = keyTint,
                            onClick = { fireHaptic(); onSendSequence("\u001B[B") }
                        )
                        RibbonRepeatIconKey(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Right arrow",
                            tint = keyTint,
                            onClick = { fireHaptic(); onSendSequence("\u001B[C") }
                        )

                        SpaceTrackpadRibbonKey(
                            keyFg = keyTint,
                            onArrow = { seq ->
                                fireHaptic()
                                onSendSequence(seq)
                            },
                            onTapSpace = {
                                fireHaptic()
                                onSendSequence(" ")
                            }
                        )

                        listOf("|", "~", "/", "-", "_", ":").forEach { sym ->
                            RibbonKeyItem(
                                label = sym,
                                isLatched = false,
                                keyFg = keyTint,
                                latchedBg = latchedBg,
                                latchedFg = latchedFg,
                                onClick = { fireHaptic(); onSendSequence(sym) }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(22.dp)
                            .background(subtleDivider)
                    )

                    IconButton(
                        onClick = { fireHaptic(); onOpenSnippets() },
                        modifier = Modifier
                            .focusProperties { canFocus = false }
                            .testTag("btn_term_snippets")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = "Snippets",
                            tint = colorScheme.cursor,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = { fireHaptic(); onPasteClipboard() },
                        modifier = Modifier
                            .focusProperties { canFocus = false }
                            .testTag("btn_term_paste")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentPaste,
                            contentDescription = "Paste",
                            tint = keyTint.copy(alpha = 0.85f),
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = { fireHaptic(); showFunctionRow = !showFunctionRow },
                        modifier = Modifier
                            .focusProperties { canFocus = false }
                            .testTag("btn_term_fn_row")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = "Toggle function keys",
                            tint = if (showFunctionRow) colorScheme.cursor else keyTint.copy(alpha = 0.85f),
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = { fireHaptic(); onToggleKeyboard() },
                        modifier = Modifier
                            .focusProperties { canFocus = false }
                            .testTag("btn_term_keyboard")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Keyboard,
                            contentDescription = "Toggle keyboard",
                            tint = keyTint.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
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
            fontFamily = JetBrainsMonoFamily,
            fontSize = 13.sp,
            fontWeight = if (isLatched) FontWeight.Bold else FontWeight.Medium,
            color = if (isLatched) latchedFg else keyFg,
            maxLines = 1
        )
    }
}

@Composable
private fun RibbonRepeatIconKey(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .focusProperties { canFocus = false }
            .minimumInteractiveComponentSize()
            .clip(shape)
            .pointerInput(onClick) {
                detectTapGestures(
                    onPress = {
                        onClick()
                        val repeatJob = scope.launch {
                            delay(320)
                            while (true) {
                                onClick()
                                delay(65)
                            }
                        }
                        tryAwaitRelease()
                        repeatJob.cancel()
                    }
                )
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun SpaceTrackpadRibbonKey(
    keyFg: Color,
    onArrow: (String) -> Unit,
    onTapSpace: () -> Unit
) {
    var accX by remember { mutableFloatStateOf(0f) }
    var accY by remember { mutableFloatStateOf(0f) }
    val stepThreshold = 26f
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
                detectDragGestures(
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
                                onArrow("\u001B[C")
                                accX -= stepThreshold
                            } else {
                                onArrow("\u001B[D")
                                accX += stepThreshold
                            }
                        }
                        while (abs(accY) >= stepThreshold) {
                            if (accY > 0) {
                                onArrow("\u001B[B")
                                accY -= stepThreshold
                            } else {
                                onArrow("\u001B[A")
                                accY += stepThreshold
                            }
                        }
                    }
                )
            }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "space",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = keyFg.copy(alpha = 0.8f)
        )
    }
}
