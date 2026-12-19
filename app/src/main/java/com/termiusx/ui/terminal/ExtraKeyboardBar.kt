package com.termiusx.ui.terminal

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.rememberReducedMotion
import kotlin.math.abs

@Composable
fun ExtraKeyboardBar(
    ctrlLatched: Boolean,
    altLatched: Boolean,
    hapticEnabled: Boolean,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onSendSequence: (String) -> Unit,
    onOpenSnippets: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onPasteClipboard: () -> Unit,
    onToggleKeyboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    var showFunctionRow by remember { mutableStateOf(false) }

    fun fireHaptic() {
        if (hapticEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

        // Expandable F1-F12 & Signal Row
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
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val extraKeys = listOf(
                        "^C" to "\u0003",
                        "^D" to "\u0004",
                        "^Z" to "\u001A",
                        "^L" to "\u000C",
                        "Home" to "\u001B[H",
                        "End" to "\u001B[F",
                        "PgUp" to "\u001B[5~",
                        "PgDn" to "\u001B[6~",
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
                        KeycapChip(
                            label = label,
                            isLatched = false,
                            onClick = {
                                fireHaptic()
                                onSendSequence(seq)
                            }
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }

        // Primary Extra Keyboard Strip + Utility Triggers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KeycapChip(
                    label = "Esc",
                    isLatched = false,
                    modifier = Modifier.testTag("key_esc"),
                    onClick = { fireHaptic(); onSendSequence("\u001B") }
                )
                KeycapChip(
                    label = "Tab",
                    isLatched = false,
                    modifier = Modifier.testTag("key_tab"),
                    onClick = { fireHaptic(); onSendSequence("\t") }
                )
                KeycapChip(
                    label = "Ctrl",
                    isLatched = ctrlLatched,
                    modifier = Modifier.testTag("key_ctrl"),
                    onClick = { fireHaptic(); onToggleCtrl() }
                )
                KeycapChip(
                    label = "Alt",
                    isLatched = altLatched,
                    modifier = Modifier.testTag("key_alt"),
                    onClick = { fireHaptic(); onToggleAlt() }
                )

                SpaceTrackpadKeycap(
                    onArrow = { seq ->
                        fireHaptic()
                        onSendSequence(seq)
                    },
                    onTapSpace = {
                        fireHaptic()
                        onSendSequence(" ")
                    }
                )

                KeycapIconChip(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Left arrow",
                    onClick = { fireHaptic(); onSendSequence("\u001B[D") }
                )
                KeycapIconChip(
                    icon = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Down arrow",
                    onClick = { fireHaptic(); onSendSequence("\u001B[B") }
                )
                KeycapIconChip(
                    icon = Icons.Filled.KeyboardArrowUp,
                    contentDescription = "Up arrow",
                    onClick = { fireHaptic(); onSendSequence("\u001B[A") }
                )
                KeycapIconChip(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Right arrow",
                    onClick = { fireHaptic(); onSendSequence("\u001B[C") }
                )

                listOf("|", "~", "/", "-", "_", ":").forEach { sym ->
                    KeycapChip(
                        label = sym,
                        isLatched = false,
                        onClick = { fireHaptic(); onSendSequence(sym) }
                    )
                }
            }

            Spacer(Modifier.width(2.dp))

            IconButton(
                onClick = { fireHaptic(); onOpenSnippets() },
                modifier = Modifier.testTag("btn_term_snippets")
            ) {
                Icon(
                    imageVector = Icons.Filled.Code,
                    contentDescription = "Snippets",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = { fireHaptic(); onOpenHistory() },
                modifier = Modifier.testTag("btn_term_history")
            ) {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = "Command history",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = { fireHaptic(); onPasteClipboard() },
                modifier = Modifier.testTag("btn_term_paste")
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentPaste,
                    contentDescription = "Paste",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = { fireHaptic(); showFunctionRow = !showFunctionRow },
                modifier = Modifier.testTag("btn_term_fn_row")
            ) {
                Icon(
                    imageVector = if (showFunctionRow) Icons.Filled.UnfoldLess else Icons.Filled.UnfoldMore,
                    contentDescription = "Toggle function keys",
                    tint = if (showFunctionRow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = { fireHaptic(); onOpenThemePicker() },
                modifier = Modifier.testTag("btn_term_theme")
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = "Terminal theme",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = { fireHaptic(); onToggleKeyboard() },
                modifier = Modifier.testTag("btn_term_keyboard")
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardHide,
                    contentDescription = "Show keyboard",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun KeycapChip(
    label: String,
    isLatched: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = TermiVaultThemeExtras
    Surface(
        onClick = onClick,
        color = if (isLatched) extras.keycapLatched else extras.keycapSurface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isLatched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                fontWeight = if (isLatched) FontWeight.Bold else FontWeight.Medium,
                color = if (isLatched) extras.onKeycapLatched else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun KeycapIconChip(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    val scope = rememberCoroutineScope()
    Surface(
        color = extras.keycapSurface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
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
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SpaceTrackpadKeycap(
    onArrow: (String) -> Unit,
    onTapSpace: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    var accX by remember { mutableStateOf(0f) }
    var accY by remember { mutableStateOf(0f) }
    val stepThreshold = 26f

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(extras.keycapSurface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .clickable { onTapSpace() }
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
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.OpenWith,
                contentDescription = "Slide for arrow keys, tap for space",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Space",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
