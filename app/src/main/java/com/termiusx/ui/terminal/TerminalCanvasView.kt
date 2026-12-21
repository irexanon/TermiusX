package com.termiusx.ui.terminal

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.terminal.ArrowDirection
import com.termiusx.terminal.TerminalEmulator
import com.termiusx.ui.theme.TerminalColorScheme
import com.termiusx.ui.theme.TerminalFontOption

class TerminalViewController {
    internal var view: NativeTerminalView? = null

    fun showKeyboard() {
        view?.requestTerminalFocusAndKeyboard()
    }

    fun hideKeyboard() {
        view?.hideSoftKeyboard()
    }

    fun focus() {
        view?.requestFocus()
    }

    fun clearSelection() {
        view?.clearSelection()
    }

    fun selectAll() {
        view?.selectAllText()
    }

    fun jumpToBottom() {
        view?.jumpToBottom()
    }
}

@Composable
fun TerminalCanvasView(
    emulator: TerminalEmulator,
    colorScheme: TerminalColorScheme,
    fontOption: TerminalFontOption = TerminalFontOption.JETBRAINS_MONO,
    fontSizeSp: Float,
    cursorStyle: CursorStyle,
    cursorBlink: Boolean,
    hapticEnabled: Boolean,
    doubleTapTabEnabled: Boolean,
    pinchZoomEnabled: Boolean,
    gestureTrackpadEnabled: Boolean,
    ctrlActive: Boolean,
    altActive: Boolean,
    searchQuery: String = "",
    focusedMatchLine: Int? = null,
    selectionMode: Boolean = false,
    onExitSelectionMode: () -> Unit = {},
    onCopySelectionToast: (String) -> Unit = {},
    onConsumeOneShotModifiers: () -> Unit,
    onSendInput: (String) -> Unit,
    onSendArrow: (ArrowDirection) -> Unit,
    onResizePty: (cols: Int, rows: Int) -> Unit,
    onScaleFontSize: (Float) -> Unit,
    controller: TerminalViewController,
    modifier: Modifier = Modifier
) {
    val snapshot by emulator.snapshot.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var detectedUrl by remember { mutableStateOf<String?>(null) }
    var trackpadActive by remember { mutableStateOf(false) }
    var trackpadGear by remember { mutableIntStateOf(1) }
    var hasSelection by remember { mutableStateOf(false) }
    var selectedText by remember { mutableStateOf("") }
    var isNearBottom by remember { mutableStateOf(true) }

    LaunchedEffect(emulator) {
        detectedUrl = null
        hasSelection = false
        selectedText = ""
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colorScheme.background)
        ) {
            AndroidView(
                factory = { ctx ->
                    NativeTerminalView(ctx).also { nativeView ->
                        controller.view = nativeView
                    }
                },
                update = { nativeView ->
                    controller.view = nativeView
                    nativeView.colorScheme = colorScheme
                    nativeView.fontOption = fontOption
                    nativeView.fontSizeSp = fontSizeSp
                    nativeView.cursorStyle = cursorStyle
                    nativeView.cursorBlink = cursorBlink
                    nativeView.hapticEnabled = hapticEnabled
                    nativeView.doubleTapTabEnabled = doubleTapTabEnabled
                    nativeView.pinchZoomEnabled = pinchZoomEnabled
                    nativeView.gestureTrackpadEnabled = gestureTrackpadEnabled
                    nativeView.ctrlActive = ctrlActive
                    nativeView.altActive = altActive
                    nativeView.searchQuery = searchQuery
                    nativeView.focusedMatchLine = focusedMatchLine
                    nativeView.selectionModeRequested = selectionMode
                    nativeView.onSendInput = onSendInput
                    nativeView.onSendArrow = onSendArrow
                    nativeView.onResizePty = onResizePty
                    nativeView.onScaleFontSize = onScaleFontSize
                    nativeView.onConsumeOneShotModifiers = onConsumeOneShotModifiers
                    nativeView.onDetectedUrl = { detectedUrl = it }
                    nativeView.onTrackpadChanged = { active, gear ->
                        trackpadActive = active
                        trackpadGear = gear
                    }
                    nativeView.onSelectionChanged = { active, text ->
                        hasSelection = active
                        selectedText = text
                        if (!active && selectionMode) {
                            onExitSelectionMode()
                        }
                    }
                    nativeView.onNearBottomChanged = { isNearBottom = it }
                    nativeView.updateSnapshot(snapshot)
                },
                onRelease = { nativeView ->
                    if (controller.view === nativeView) {
                        controller.view = null
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            val hudSurface = lerp(colorScheme.background, colorScheme.foreground, 0.14f).copy(alpha = 0.96f)
            val hudAccent = colorScheme.cursor

            // Floating character-selection toolbar (Copy / Select All / Close)
            AnimatedVisibility(
                visible = hasSelection,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp, start = 12.dp, end = 12.dp)
            ) {
                Surface(
                    color = hudSurface,
                    contentColor = colorScheme.foreground,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, hudAccent.copy(alpha = 0.55f)),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TextButton(
                            onClick = {
                                if (selectedText.isNotEmpty()) {
                                    clipboard.setText(AnnotatedString(selectedText))
                                    onCopySelectionToast("Copied to clipboard")
                                }
                                controller.clearSelection()
                                onExitSelectionMode()
                            }
                        ) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = null,
                                tint = hudAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Copy", color = colorScheme.foreground, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = { controller.selectAll() }) {
                            Icon(
                                Icons.Filled.SelectAll,
                                contentDescription = null,
                                tint = colorScheme.foreground,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("All", color = colorScheme.foreground)
                        }
                        IconButton(onClick = {
                            controller.clearSelection()
                            onExitSelectionMode()
                        }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Clear selection",
                                tint = colorScheme.foreground.copy(alpha = 0.78f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Detected URL floating action chip
            AnimatedVisibility(
                visible = detectedUrl != null && !hasSelection,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp, start = 12.dp, end = 12.dp)
            ) {
                val url = detectedUrl.orEmpty()
                Surface(
                    color = hudSurface,
                    contentColor = colorScheme.foreground,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, hudAccent.copy(alpha = 0.55f)),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            tint = hudAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = url,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 175.dp)
                        )
                        IconButton(onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                            detectedUrl = null
                        }) {
                            Icon(
                                imageVector = Icons.Filled.OpenInBrowser,
                                contentDescription = "Open link",
                                tint = hudAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(url))
                            onCopySelectionToast("Link copied")
                            detectedUrl = null
                        }) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy link",
                                tint = colorScheme.foreground,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = { detectedUrl = null }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss link",
                                tint = colorScheme.foreground.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Gesture Trackpad HUD overlay
            AnimatedVisibility(
                visible = trackpadActive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .background(hudSurface, RoundedCornerShape(20.dp))
                        .border(1.dp, hudAccent.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenWith,
                        contentDescription = null,
                        tint = hudAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Cursor Trackpad • ${trackpadGear}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.foreground
                    )
                }
            }

            // Jump to Latest floating pill
            AnimatedVisibility(
                visible = !snapshot.isAlternateScreen && !isNearBottom && (snapshot.scrollback.size + snapshot.screen.size) > 12,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 14.dp)
            ) {
                Surface(
                    onClick = { controller.jumpToBottom() },
                    color = hudSurface,
                    contentColor = colorScheme.foreground,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, hudAccent.copy(alpha = 0.45f)),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Jump to bottom",
                            tint = hudAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Latest",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.foreground
                        )
                    }
                }
            }
        }
    }
}
