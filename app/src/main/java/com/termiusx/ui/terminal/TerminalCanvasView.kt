package com.termiusx.ui.terminal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.terminal.TerminalEmulator
import com.termiusx.terminal.TerminalLineSnapshot
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TerminalColorScheme
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TerminalCanvasView(
    emulator: TerminalEmulator,
    colorScheme: TerminalColorScheme,
    fontFamily: FontFamily = JetBrainsMonoFamily,
    fontSizeSp: Float,
    cursorStyle: CursorStyle,
    cursorBlink: Boolean,
    doubleTapTabEnabled: Boolean,
    pinchZoomEnabled: Boolean,
    gestureTrackpadEnabled: Boolean,
    ctrlLatched: Boolean,
    altLatched: Boolean,
    onConsumeModifiers: () -> Unit,
    onSendInput: (String) -> Unit,
    onResizePty: (cols: Int, rows: Int) -> Unit,
    onScaleFontSize: (Float) -> Unit,
    focusRequester: FocusRequester,
    onRequestSoftKeyboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot by emulator.snapshot.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val charStyle = remember(fontSizeSp, fontFamily) {
        TextStyle(
            fontFamily = fontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.32f).sp
        )
    }

    val glyphSize = remember(fontSizeSp, fontFamily, density) {
        val sample = "MMMMMMMMMM"
        val measured = textMeasurer.measure(
            text = AnnotatedString(sample),
            style = charStyle
        )
        (measured.size.width.toFloat() / sample.length.toFloat()).coerceAtLeast(8f) to
            measured.size.height.toFloat().coerceAtLeast(16f)
    }

    val charWidthPx = glyphSize.first
    val lineHeightPx = glyphSize.second

    var trackpadActive by remember { mutableStateOf(false) }
    var trackpadGear by remember { mutableIntStateOf(1) }
    var currentZoomFont by remember(fontSizeSp) { mutableFloatStateOf(fontSizeSp) }

    // Hidden input proxy for IME soft keyboard & hardware keyboard
    val sentinel = "\u200B"
    var proxyField by remember {
        mutableStateOf(TextFieldValue(text = sentinel, selection = TextRange(sentinel.length)))
    }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val allLines = remember(snapshot.revision) {
        snapshot.scrollback + snapshot.screen
    }
    val isNearBottom by remember(allLines.size) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            allLines.isEmpty() || lastVisible >= (allLines.size - 5).coerceAtLeast(0)
        }
    }
    var stickToBottom by remember { mutableStateOf(true) }
    LaunchedEffect(isNearBottom, listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            stickToBottom = isNearBottom
        }
    }

    LaunchedEffect(snapshot.revision, allLines.size) {
        if (allLines.isNotEmpty() && stickToBottom) {
            listState.scrollToItem((allLines.size - 1).coerceAtLeast(0))
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "cursorBlink")
    val blinkAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (cursorBlink) 0.15f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .pointerInput(pinchZoomEnabled) {
                if (pinchZoomEnabled) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (abs(zoom - 1f) > 0.02f) {
                            currentZoomFont = (currentZoomFont * zoom).coerceIn(8f, 28f)
                            onScaleFontSize(currentZoomFont)
                        }
                    }
                }
            }
            .pointerInput(doubleTapTabEnabled) {
                detectTapGestures(
                    onTap = {
                        focusRequester.requestFocus()
                        onRequestSoftKeyboard()
                    },
                    onDoubleTap = {
                        if (doubleTapTabEnabled) {
                            onSendInput("\t")
                        }
                    }
                )
            }
            .pointerInput(gestureTrackpadEnabled) {
                if (gestureTrackpadEnabled) {
                    var accX = 0f
                    var accY = 0f
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            trackpadActive = true
                            trackpadGear = 1
                            accX = 0f
                            accY = 0f
                        },
                        onDragEnd = { trackpadActive = false },
                        onDragCancel = { trackpadActive = false },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val speed = maxOf(abs(dragAmount.x), abs(dragAmount.y))
                            trackpadGear = when {
                                speed > 28f -> 3
                                speed > 14f -> 2
                                else -> 1
                            }
                            val threshold = when (trackpadGear) {
                                3 -> 14f
                                2 -> 20f
                                else -> 28f
                            }
                            accX += dragAmount.x
                            accY += dragAmount.y
                            while (abs(accX) >= threshold) {
                                if (accX > 0) {
                                    onSendInput("\u001B[C")
                                    accX -= threshold
                                } else {
                                    onSendInput("\u001B[D")
                                    accX += threshold
                                }
                            }
                            while (abs(accY) >= threshold) {
                                if (accY > 0) {
                                    onSendInput("\u001B[B")
                                    accY -= threshold
                                } else {
                                    onSendInput("\u001B[A")
                                    accY += threshold
                                }
                            }
                        }
                    )
                }
            }
    ) {
        val availWidthPx = with(density) { (maxWidth.toPx() - 20.dp.toPx()).coerceAtLeast(charWidthPx * 24f) }
        val availHeightPx = with(density) { (maxHeight.toPx() - 10.dp.toPx()).coerceAtLeast(lineHeightPx * 8f) }
        val cols = (availWidthPx / charWidthPx).toInt().coerceIn(24, 220)
        val rows = (availHeightPx / lineHeightPx).toInt().coerceIn(8, 100)

        LaunchedEffect(cols, rows) {
            onResizePty(cols, rows)
            if (allLines.isNotEmpty() && stickToBottom) {
                listState.scrollToItem((allLines.size - 1).coerceAtLeast(0))
            }
        }

        // Hidden IME TextField to capture Android soft & Bluetooth keyboard input
        BasicTextField(
            value = proxyField,
            onValueChange = { updated ->
                val raw = updated.text
                when {
                    raw.length < sentinel.length -> {
                        onSendInput("\u007F") // Backspace
                    }
                    raw != sentinel -> {
                        val typed = raw.replace(sentinel, "").replace("\n", "\r")
                        if (typed.isNotEmpty()) {
                            val transformed = applyModifiers(typed, ctrlLatched, altLatched)
                            onSendInput(transformed)
                            if (ctrlLatched || altLatched) onConsumeModifiers()
                        }
                    }
                }
                proxyField = TextFieldValue(
                    text = sentinel,
                    selection = TextRange(sentinel.length),
                    composition = null
                )
            },
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                capitalization = KeyboardCapitalization.None,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Default
            ),
            cursorBrush = SolidColor(Color.Transparent),
            textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        val seq = mapHardwareKeyEvent(event)
                        if (seq != null) {
                            onSendInput(seq)
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                }
        )

        val scrollbackCount = snapshot.scrollback.size
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            items(
                count = allLines.size,
                key = { idx -> allLines[idx].id }
            ) { idx ->
                val line = allLines[idx]
                val screenRowIdx = idx - scrollbackCount
                val isCursorRow = snapshot.cursorVisible && screenRowIdx == snapshot.cursorRow
                TerminalRow(
                    line = line,
                    colorScheme = colorScheme,
                    charStyle = charStyle,
                    isCursorRow = isCursorRow,
                    cursorCol = snapshot.cursorCol,
                    cursorStyle = cursorStyle,
                    cursorAlpha = blinkAlpha,
                    charWidthPx = charWidthPx,
                    lineHeightPx = lineHeightPx
                )
            }
        }

        val hudSurface = lerp(colorScheme.background, colorScheme.foreground, 0.14f).copy(alpha = 0.94f)
        val hudAccent = colorScheme.cursor

        // Termius Gesture Trackpad HUD overlay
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

        AnimatedVisibility(
            visible = !isNearBottom && allLines.size > 12,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 14.dp)
        ) {
            Surface(
                onClick = {
                    stickToBottom = true
                    scope.launch {
                        if (allLines.isNotEmpty()) {
                            listState.animateScrollToItem(allLines.size - 1)
                        }
                    }
                },
                color = hudSurface,
                contentColor = colorScheme.foreground,
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, hudAccent.copy(alpha = 0.45f)),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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

@Composable
private fun TerminalRow(
    line: TerminalLineSnapshot,
    colorScheme: TerminalColorScheme,
    charStyle: TextStyle,
    isCursorRow: Boolean,
    cursorCol: Int,
    cursorStyle: CursorStyle,
    cursorAlpha: Float,
    charWidthPx: Float,
    lineHeightPx: Float
) {
    val density = LocalDensity.current
    val annotated = remember(line, colorScheme) {
        buildAnnotatedLine(line, colorScheme)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(with(density) { lineHeightPx.toDp() })
    ) {
        Text(
            text = annotated,
            style = charStyle,
            softWrap = false,
            maxLines = 1
        )
        if (isCursorRow) {
            val xPx = (cursorCol * charWidthPx).roundToInt()
            val wDp = with(density) { charWidthPx.toDp() }
            val hDp = with(density) { lineHeightPx.toDp() }
            when (cursorStyle) {
                CursorStyle.BLOCK -> {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(xPx, 0) }
                            .width(wDp)
                            .height(hDp)
                            .background(colorScheme.cursor.copy(alpha = 0.55f * cursorAlpha))
                    )
                }
                CursorStyle.UNDERLINE -> {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(xPx, (lineHeightPx - 4f).roundToInt().coerceAtLeast(0)) }
                            .width(wDp)
                            .height(2.dp)
                            .background(colorScheme.cursor.copy(alpha = cursorAlpha))
                    )
                }
                CursorStyle.BAR -> {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(xPx, 0) }
                            .width(2.dp)
                            .height(hDp)
                            .background(colorScheme.cursor.copy(alpha = cursorAlpha))
                    )
                }
            }
        }
    }
}

private fun buildAnnotatedLine(
    line: TerminalLineSnapshot,
    scheme: TerminalColorScheme
): AnnotatedString = buildAnnotatedString {
    val cells = line.cells
    var lastNonSpace = cells.size - 1
    while (lastNonSpace >= 0 && cells[lastNonSpace].char == ' ' &&
        cells[lastNonSpace].style.bg == com.termiusx.terminal.TerminalColor.DefaultBg &&
        !cells[lastNonSpace].style.inverse
    ) {
        lastNonSpace--
    }
    if (lastNonSpace < 0) return@buildAnnotatedString

    var runStart = 0
    var currentStyle = cells[0].style
    for (i in 0..lastNonSpace) {
        val cell = cells[i]
        if (cell.style != currentStyle) {
            appendStyledRun(cells, runStart, i, currentStyle, scheme)
            runStart = i
            currentStyle = cell.style
        }
    }
    appendStyledRun(cells, runStart, lastNonSpace + 1, currentStyle, scheme)
}

private fun AnnotatedString.Builder.appendStyledRun(
    cells: List<com.termiusx.terminal.TerminalCell>,
    start: Int,
    endExclusive: Int,
    style: com.termiusx.terminal.CellStyle,
    scheme: TerminalColorScheme
) {
    val rawFg = style.fg.resolve(scheme, isForeground = true, boldBright = style.bold)
    val rawBg = style.bg.resolve(scheme, isForeground = false)
    val fg = if (style.inverse) rawBg else if (style.dim) rawFg.copy(alpha = 0.65f) else rawFg
    val bg = if (style.inverse) rawFg else if (style.bg == com.termiusx.terminal.TerminalColor.DefaultBg) Color.Transparent else rawBg

    val dec = when {
        style.underline && style.strikethrough -> TextDecoration.Underline + TextDecoration.LineThrough
        style.underline -> TextDecoration.Underline
        style.strikethrough -> TextDecoration.LineThrough
        else -> TextDecoration.None
    }

    pushStyle(
        SpanStyle(
            color = fg,
            background = bg,
            fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = dec
        )
    )
    for (i in start until endExclusive) {
        append(cells[i].char)
    }
    pop()
}

private fun applyModifiers(input: String, ctrl: Boolean, alt: Boolean): String {
    if (!ctrl && !alt) return input
    return buildString {
        input.forEachIndexed { idx, ch ->
            if (idx == 0) {
                var codeChar = ch
                if (ctrl) {
                    val upper = ch.uppercaseChar()
                    if (upper in '@'..'_' || upper in 'A'..'Z') {
                        codeChar = (upper.code - 64).toChar()
                    }
                }
                if (alt) append('\u001B')
                append(codeChar)
            } else {
                append(ch)
            }
        }
    }
}

private fun mapHardwareKeyEvent(event: androidx.compose.ui.input.key.KeyEvent): String? {
    val ctrl = event.isCtrlPressed
    val alt = event.isAltPressed
    if (ctrl && event.key == Key.C) return "\u0003"
    if (ctrl && event.key == Key.D) return "\u0004"
    if (ctrl && event.key == Key.Z) return "\u001A"
    if (ctrl && event.key == Key.L) return "\u000C"
    val base = when (event.key) {
        Key.Enter, Key.NumPadEnter -> "\r"
        Key.Backspace -> "\u007F"
        Key.Tab -> "\t"
        Key.Escape -> "\u001B"
        Key.DirectionUp -> "\u001B[A"
        Key.DirectionDown -> "\u001B[B"
        Key.DirectionRight -> "\u001B[C"
        Key.DirectionLeft -> "\u001B[D"
        Key.MoveHome -> "\u001B[H"
        Key.MoveEnd -> "\u001B[F"
        Key.PageUp -> "\u001B[5~"
        Key.PageDown -> "\u001B[6~"
        Key.Delete -> "\u001B[3~"
        else -> null
    } ?: return null
    return if (alt && !base.startsWith("\u001B")) "\u001B$base" else base
}
