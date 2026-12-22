package com.termiusx.ui.terminal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.terminal.ArrowDirection
import com.termiusx.terminal.TerminalEmulator
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TerminalColorScheme
import com.termiusx.ui.theme.TerminalFontOption
import kotlin.math.roundToInt

@Stable
class TerminalSurfaceController {
    internal var surfaceView: TerminalSurfaceView? = null

    fun requestKeyboard() {
        surfaceView?.requestTerminalFocusAndKeyboard()
    }

    fun hideKeyboard() {
        surfaceView?.hideSoftKeyboard()
    }

    fun startSelection() {
        surfaceView?.startSelectionOnVisibleScreen()
    }

    fun selectAll() {
        surfaceView?.selectAllVisibleAndScrollback()
    }

    fun clearSelection() {
        surfaceView?.clearSelection()
    }

    fun scrollToBottom() {
        surfaceView?.scrollToBottom()
    }
}

@Composable
fun rememberTerminalSurfaceController(): TerminalSurfaceController =
    remember { TerminalSurfaceController() }

@Composable
fun TerminalCanvasView(
    emulator: TerminalEmulator,
    colorScheme: TerminalColorScheme,
    fontOption: TerminalFontOption = TerminalFontOption.JETBRAINS_MONO,
    fontSizeSp: Float,
    cursorStyle: CursorStyle,
    cursorBlink: Boolean,
    doubleTapTabEnabled: Boolean,
    pinchZoomEnabled: Boolean,
    gestureTrackpadEnabled: Boolean,
    cursorSpeed: String = "Normal",
    legacyBackspace: Boolean = false,
    ctrlActive: Boolean,
    altActive: Boolean,
    searchQuery: String = "",
    focusedMatchLine: Int? = null,
    controller: TerminalSurfaceController = rememberTerminalSurfaceController(),
    onConsumeOneShotModifiers: () -> Unit,
    onSendInput: (String) -> Unit,
    onSendArrow: (ArrowDirection) -> Unit,
    onMouseEvent: (button: Int, col1Based: Int, row1Based: Int, pressed: Boolean) -> Unit = { _, _, _, _ -> },
    onMouseWheel: (up: Boolean, col1Based: Int, row1Based: Int) -> Unit = { _, _, _ -> },
    onFocusReporting: (focused: Boolean) -> Unit = {},
    onResizePty: (cols: Int, rows: Int) -> Unit,
    onScaleFontSize: (Float) -> Unit,
    onCopySelection: (String) -> Unit = {},
    onPasteClipboard: () -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var trackpadActive by remember { mutableStateOf(false) }
    var trackpadGear by remember { mutableIntStateOf(1) }
    var isAtBottom by remember { mutableStateOf(true) }
    var scrollbackDepth by remember { mutableIntStateOf(0) }
    var selectedText by remember { mutableStateOf<String?>(null) }
    var detectedUrl by remember { mutableStateOf<String?>(null) }
    var zoomHudVisible by remember { mutableStateOf(false) }
    var zoomHudFont by remember { mutableFloatStateOf(fontSizeSp) }
    var zoomHudCols by remember { mutableIntStateOf(80) }
    var zoomHudRows by remember { mutableIntStateOf(24) }

    val hudSurface = lerp(colorScheme.background, colorScheme.foreground, 0.14f).copy(alpha = 0.95f)
    val hudAccent = colorScheme.cursor

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colorScheme.background)
        ) {
            AndroidView(
                factory = { ctx ->
                    TerminalSurfaceView(ctx).also { view ->
                        controller.surfaceView = view
                        view.bindEmulator(emulator)
                    }
                },
                update = { view ->
                    controller.surfaceView = view
                    view.bindEmulator(emulator)
                    view.updateStyle(
                        scheme = colorScheme,
                        font = fontOption,
                        sizeSp = fontSizeSp,
                        cursorStyle = cursorStyle,
                        cursorBlink = cursorBlink
                    )
                    view.doubleTapTabEnabled = doubleTapTabEnabled
                    view.pinchZoomEnabled = pinchZoomEnabled
                    view.gestureTrackpadEnabled = gestureTrackpadEnabled
                    view.cursorSpeed = cursorSpeed
                    view.legacyBackspace = legacyBackspace
                    view.ctrlActive = ctrlActive
                    view.altActive = altActive
                    view.searchQuery = searchQuery
                    view.focusedMatchLine = focusedMatchLine
                    view.onSendInput = onSendInput
                    view.onSendArrow = onSendArrow
                    view.onMouseEvent = onMouseEvent
                    view.onMouseWheel = onMouseWheel
                    view.onFocusReportingChanged = onFocusReporting
                    view.onResizePty = onResizePty
                    view.onScaleFontSize = onScaleFontSize
                    view.onConsumeOneShotModifiers = onConsumeOneShotModifiers
                    view.onTrackpadStateChanged = { active, gear ->
                        trackpadActive = active
                        trackpadGear = gear
                    }
                    view.onScrollStateChanged = { atBottom, depth ->
                        isAtBottom = atBottom
                        scrollbackDepth = depth
                    }
                    view.onSelectionChanged = { selTxt, url ->
                        selectedText = selTxt
                        detectedUrl = url
                    }
                    view.onZoomHudChanged = { visible, sp, c, r ->
                        zoomHudVisible = visible
                        zoomHudFont = sp
                        zoomHudCols = c
                        zoomHudRows = r
                    }
                },
                onRelease = { view ->
                    if (controller.surfaceView === view) {
                        controller.surfaceView = null
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("terminal_surface_view")
            )

            // Floating Termius Selection Action Pill (Copy / Open URL / Paste / All / Close)
            AnimatedVisibility(
                visible = !selectedText.isNullOrEmpty(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp, start = 12.dp, end = 12.dp)
            ) {
                Surface(
                    color = hudSurface,
                    contentColor = colorScheme.foreground,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, hudAccent.copy(alpha = 0.55f)),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        SelectionPillAction(
                            icon = Icons.Filled.ContentCopy,
                            label = "Copy",
                            tint = hudAccent,
                            textColor = colorScheme.foreground,
                            testTag = "btn_sel_copy"
                        ) {
                            selectedText?.let { onCopySelection(it) }
                            controller.clearSelection()
                        }
                        if (!detectedUrl.isNullOrBlank()) {
                            SelectionPillAction(
                                icon = Icons.Filled.OpenInBrowser,
                                label = "Open",
                                tint = hudAccent,
                                textColor = colorScheme.foreground,
                                testTag = "btn_sel_open_url"
                            ) {
                                detectedUrl?.let { onOpenUrl(it) }
                                controller.clearSelection()
                            }
                        }
                        SelectionPillAction(
                            icon = Icons.Filled.ContentPaste,
                            label = "Paste",
                            tint = colorScheme.foreground,
                            textColor = colorScheme.foreground,
                            testTag = "btn_sel_paste"
                        ) {
                            onPasteClipboard()
                            controller.clearSelection()
                        }
                        SelectionPillAction(
                            icon = Icons.Filled.SelectAll,
                            label = "All",
                            tint = colorScheme.foreground,
                            textColor = colorScheme.foreground,
                            testTag = "btn_sel_all"
                        ) {
                            controller.selectAll()
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { controller.clearSelection() }
                                .padding(8.dp)
                                .testTag("btn_sel_clear"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear selection",
                                tint = colorScheme.foreground.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Live 3-Gear Cursor Trackpad HUD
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

            // Live Pinch-to-Zoom Dimension HUD
            AnimatedVisibility(
                visible = zoomHudVisible && !trackpadActive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .background(hudSurface, RoundedCornerShape(20.dp))
                        .border(1.dp, hudAccent.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${zoomHudFont.roundToInt()}sp • ${zoomHudCols}×${zoomHudRows}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.foreground
                    )
                }
            }

            // Jump-to-Latest Scrollback Pill
            AnimatedVisibility(
                visible = !isAtBottom && scrollbackDepth > 0,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 14.dp)
            ) {
                Surface(
                    onClick = { controller.scrollToBottom() },
                    color = hudSurface,
                    contentColor = colorScheme.foreground,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, hudAccent.copy(alpha = 0.45f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier.testTag("btn_terminal_jump_latest")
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

@Composable
private fun SelectionPillAction(
    icon: ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}
