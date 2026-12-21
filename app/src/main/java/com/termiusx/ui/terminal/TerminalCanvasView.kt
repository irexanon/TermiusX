package com.termiusx.ui.terminal

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.terminal.ArrowDirection
import com.termiusx.terminal.TerminalEmulator
import com.termiusx.terminal.TerminalLineSnapshot
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TerminalColorScheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val URL_REGEX = Regex("""https?://[^\s<>"'\])]+""", RegexOption.IGNORE_CASE)

// 8-space sentinel prevents Gboard / Samsung Keyboard from exhausting the buffer on rapid or held Backspace.
private const val IME_SENTINEL = "        "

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
    ctrlActive: Boolean,
    altActive: Boolean,
    searchQuery: String = "",
    focusedMatchLine: Int? = null,
    selectionMode: Boolean = false,
    selectedLineIndices: Set<Int> = emptySet(),
    onToggleSelectLine: (Int) -> Unit = {},
    onConsumeOneShotModifiers: () -> Unit,
    onSendInput: (String) -> Unit,
    onSendArrow: (ArrowDirection) -> Unit,
    onResizePty: (cols: Int, rows: Int) -> Unit,
    onScaleFontSize: (Float) -> Unit,
    focusRequester: FocusRequester,
    onRequestSoftKeyboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot by emulator.snapshot.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val textMeasurer = rememberTextMeasurer()

    val charStyle = remember(fontSizeSp, fontFamily) {
        TextStyle(
            fontFamily = fontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.24f).sp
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
    var detectedUrl by remember { mutableStateOf<String?>(null) }
    var hasInitializedSize by remember { mutableStateOf(false) }

    var proxyField by remember {
        mutableStateOf(
            TextFieldValue(
                text = IME_SENTINEL,
                selection = TextRange(IME_SENTINEL.length)
            )
        )
    }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val allLines = remember(snapshot.revision, snapshot.isAlternateScreen) {
        if (snapshot.isAlternateScreen) snapshot.screen else snapshot.scrollback + snapshot.screen
    }
    val scrollbackOffset = if (snapshot.isAlternateScreen) 0 else snapshot.scrollback.size

    val isNearBottom by remember(allLines.size, snapshot.isAlternateScreen) {
        derivedStateOf {
            if (snapshot.isAlternateScreen) true
            else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                allLines.isEmpty() || lastVisible >= (allLines.size - 5).coerceAtLeast(0)
            }
        }
    }
    var stickToBottom by remember { mutableStateOf(true) }
    LaunchedEffect(isNearBottom, listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            stickToBottom = isNearBottom
        }
    }

    LaunchedEffect(focusedMatchLine) {
        if (focusedMatchLine != null && !snapshot.isAlternateScreen && focusedMatchLine in allLines.indices) {
            stickToBottom = false
            listState.animateScrollToItem(focusedMatchLine)
        }
    }

    LaunchedEffect(snapshot.revision, allLines.size, snapshot.isAlternateScreen) {
        if (allLines.isNotEmpty()) {
            if (snapshot.isAlternateScreen) {
                listState.scrollToItem(0)
            } else if (stickToBottom && focusedMatchLine == null) {
                listState.scrollToItem((allLines.size - 1).coerceAtLeast(0))
            }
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

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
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
                .pointerInput(
                    doubleTapTabEnabled,
                    selectionMode,
                    snapshot.mouseReportingEnabled,
                    snapshot.sgrMouseMode,
                    snapshot.isAlternateScreen
                ) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (selectionMode) return@detectTapGestures
                            if (snapshot.mouseReportingEnabled) {
                                val padX = with(density) { 8.dp.toPx() }
                                val padY = with(density) { 4.dp.toPx() }
                                val col = (((offset.x - padX) / charWidthPx).toInt() + 1).coerceIn(1, snapshot.cols)
                                val row = (((offset.y - padY) / lineHeightPx).toInt() + 1).coerceIn(1, snapshot.rows)
                                if (snapshot.sgrMouseMode) {
                                    onSendInput("\u001B[<0;$col;${row}M\u001B[<0;$col;${row}m")
                                } else if (col <= 223 && row <= 223) {
                                    val press = byteArrayOf(0x1B, '['.code.toByte(), 'M'.code.toByte(), 32, (col + 32).toByte(), (row + 32).toByte())
                                    val rel = byteArrayOf(0x1B, '['.code.toByte(), 'M'.code.toByte(), 35, (col + 32).toByte(), (row + 32).toByte())
                                    onSendInput(String(press, Charsets.ISO_8859_1) + String(rel, Charsets.ISO_8859_1))
                                }
                            } else {
                                val padY = with(density) { 4.dp.toPx() }
                                val approxRowOffset = ((offset.y - padY) / lineHeightPx).toInt().coerceAtLeast(0)
                                val lineIdx = listState.firstVisibleItemIndex + approxRowOffset
                                val tappedText = allLines.getOrNull(lineIdx)?.plainText().orEmpty()
                                detectedUrl = URL_REGEX.find(tappedText)?.value
                                runCatching { focusRequester.requestFocus() }
                                onRequestSoftKeyboard()
                            }
                        },
                        onDoubleTap = if (!selectionMode && doubleTapTabEnabled) {
                            { onSendInput("\t") }
                        } else {
                            null
                        }
                    )
                }
                .pointerInput(gestureTrackpadEnabled, selectionMode) {
                    if (gestureTrackpadEnabled && !selectionMode) {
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
                                        onSendArrow(ArrowDirection.RIGHT)
                                        accX -= threshold
                                    } else {
                                        onSendArrow(ArrowDirection.LEFT)
                                        accX += threshold
                                    }
                                }
                                while (abs(accY) >= threshold) {
                                    if (accY > 0) {
                                        onSendArrow(ArrowDirection.DOWN)
                                        accY -= threshold
                                    } else {
                                        onSendArrow(ArrowDirection.UP)
                                        accY += threshold
                                    }
                                }
                            }
                        )
                    }
                }
        ) {
            val availWidthPx = with(density) { (maxWidth.toPx() - 16.dp.toPx()).coerceAtLeast(charWidthPx * 24f) }
            val availHeightPx = with(density) { (maxHeight.toPx() - 8.dp.toPx()).coerceAtLeast(lineHeightPx * 6f) }
            val cols = (availWidthPx / charWidthPx).toInt().coerceIn(24, 220)
            val rows = (availHeightPx / lineHeightPx).toInt().coerceIn(6, 120)

            LaunchedEffect(cols, rows) {
                // Immediate sizing on first mount; debounce subsequent resizes during keyboard slide animation
                if (hasInitializedSize) {
                    delay(120)
                } else {
                    hasInitializedSize = true
                }
                onResizePty(cols, rows)
                if (allLines.isNotEmpty() && stickToBottom) {
                    if (snapshot.isAlternateScreen) {
                        listState.scrollToItem(0)
                    } else {
                        listState.scrollToItem((allLines.size - 1).coerceAtLeast(0))
                    }
                }
            }

            // Hidden IME & hardware keyboard proxy
            BasicTextField(
                value = proxyField,
                onValueChange = { updated ->
                    val raw = updated.text
                    if (raw != IME_SENTINEL) {
                        var common = 0
                        val limit = minOf(IME_SENTINEL.length, raw.length)
                        while (common < limit && raw[common] == IME_SENTINEL[common]) {
                            common++
                        }
                        val deletes = IME_SENTINEL.length - common
                        if (deletes > 0) {
                            onSendInput("\u007F".repeat(deletes))
                        }
                        val inserted = raw.substring(common)
                            .replace("\r\n", "\r")
                            .replace("\n", "\r")
                        if (inserted.isNotEmpty()) {
                            val transformed = applyModifiers(inserted, ctrlActive, altActive)
                            onSendInput(transformed)
                            if (ctrlActive || altActive) onConsumeOneShotModifiers()
                        }
                    }
                    proxyField = TextFieldValue(
                        text = IME_SENTINEL,
                        selection = TextRange(IME_SENTINEL.length),
                        composition = null
                    )
                },
                singleLine = false,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    capitalization = KeyboardCapitalization.None,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.None
                ),
                cursorBrush = SolidColor(Color.Transparent),
                textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                modifier = Modifier
                    .size(1.dp)
                    .alpha(0f)
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            val seq = mapHardwareKeyEvent(
                                event = event,
                                applicationCursorKeys = snapshot.applicationCursorKeys,
                                softCtrl = ctrlActive,
                                softAlt = altActive
                            )
                            if (seq != null) {
                                onSendInput(seq)
                                if (ctrlActive || altActive) onConsumeOneShotModifiers()
                                return@onPreviewKeyEvent true
                            }
                        }
                        false
                    }
            )

            LazyColumn(
                state = listState,
                userScrollEnabled = !snapshot.isAlternateScreen,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                items(
                    count = allLines.size,
                    key = { idx -> allLines[idx].id }
                ) { idx ->
                    val line = allLines[idx]
                    val screenRowIdx = idx - scrollbackOffset
                    val isCursorRow = !selectionMode && snapshot.cursorVisible && screenRowIdx == snapshot.cursorRow
                    val isSelected = selectionMode && idx in selectedLineIndices
                    val isFocusedMatch = focusedMatchLine == idx
                    TerminalRow(
                        line = line,
                        colorScheme = colorScheme,
                        charStyle = charStyle,
                        searchQuery = searchQuery,
                        isFocusedMatch = isFocusedMatch,
                        isSelected = isSelected,
                        selectionMode = selectionMode,
                        onToggleSelect = { onToggleSelectLine(idx) },
                        isCursorRow = isCursorRow,
                        cursorCol = snapshot.cursorCol,
                        cursorStyle = cursorStyle,
                        cursorAlpha = blinkAlpha,
                        charWidthPx = charWidthPx,
                        lineHeightPx = lineHeightPx
                    )
                }
            }

            val hudSurface = lerp(colorScheme.background, colorScheme.foreground, 0.14f).copy(alpha = 0.95f)
            val hudAccent = colorScheme.cursor

            // Detected URL floating action chip
            AnimatedVisibility(
                visible = detectedUrl != null && !selectionMode,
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
                visible = !snapshot.isAlternateScreen && !isNearBottom && allLines.size > 12,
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
                    border = BorderStroke(1.dp, hudAccent.copy(alpha = 0.45f)),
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
}

@Composable
private fun TerminalRow(
    line: TerminalLineSnapshot,
    colorScheme: TerminalColorScheme,
    charStyle: TextStyle,
    searchQuery: String,
    isFocusedMatch: Boolean,
    isSelected: Boolean,
    selectionMode: Boolean,
    onToggleSelect: () -> Unit,
    isCursorRow: Boolean,
    cursorCol: Int,
    cursorStyle: CursorStyle,
    cursorAlpha: Float,
    charWidthPx: Float,
    lineHeightPx: Float
) {
    val density = LocalDensity.current
    val annotated = remember(line, colorScheme, searchQuery, isFocusedMatch) {
        buildAnnotatedLine(line, colorScheme, searchQuery, isFocusedMatch)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(with(density) { lineHeightPx.toDp() })
            .then(
                if (isSelected) Modifier.background(colorScheme.cursor.copy(alpha = 0.25f))
                else Modifier
            )
            .then(
                if (selectionMode) Modifier.clickable(onClick = onToggleSelect)
                else Modifier
            )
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
    scheme: TerminalColorScheme,
    searchQuery: String,
    isFocusedMatch: Boolean
): AnnotatedString = buildAnnotatedString {
    val cells = line.cells
    var lastNonSpace = cells.size - 1
    while (lastNonSpace >= 0 &&
        cells[lastNonSpace].width > 0 &&
        cells[lastNonSpace].text == " " &&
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
        if (cell.width == 0) continue
        if (cell.style != currentStyle) {
            appendStyledRun(cells, runStart, i, currentStyle, scheme)
            runStart = i
            currentStyle = cell.style
        }
    }
    appendStyledRun(cells, runStart, lastNonSpace + 1, currentStyle, scheme)

    if (searchQuery.isNotBlank()) {
        val rawStr = toAnnotatedString().text
        val needle = searchQuery.lowercase()
        val hay = rawStr.lowercase()
        var startIdx = 0
        while (startIdx < hay.length) {
            val found = hay.indexOf(needle, startIdx)
            if (found < 0) break
            addStyle(
                style = SpanStyle(
                    background = if (isFocusedMatch) Color(0xFFFFB300) else Color(0x88FFB300),
                    color = Color(0xFF0A0F14),
                    fontWeight = FontWeight.Bold
                ),
                start = found,
                end = (found + needle.length).coerceAtMost(rawStr.length)
            )
            startIdx = found + needle.length
        }
    }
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
        val c = cells[i]
        if (c.width > 0) append(c.text)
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

private fun mapHardwareKeyEvent(
    event: androidx.compose.ui.input.key.KeyEvent,
    applicationCursorKeys: Boolean,
    softCtrl: Boolean = false,
    softAlt: Boolean = false
): String? {
    val ctrl = event.isCtrlPressed || softCtrl
    val alt = event.isAltPressed || softAlt

    // Ctrl / Alt modified arrows (word jump in bash/zsh/vim/tmux)
    if (ctrl || alt) {
        val arrowCode = when (event.key) {
            Key.DirectionUp -> "A"
            Key.DirectionDown -> "B"
            Key.DirectionRight -> "C"
            Key.DirectionLeft -> "D"
            else -> null
        }
        if (arrowCode != null) {
            val mod = 1 + (if (alt) 2 else 0) + (if (ctrl) 4 else 0)
            return "\u001B[1;$mod$arrowCode"
        }
    }

    if (ctrl) {
        val letterCode = hardwareKeyToLetter(event.key)
        if (letterCode != null) {
            val ctrlChar = (letterCode.code - 'A'.code + 1).toChar().toString()
            return if (alt) "\u001B$ctrlChar" else ctrlChar
        }
        when (event.key) {
            Key.LeftBracket -> return "\u001B"
            Key.Backslash -> return "\u001C"
            Key.RightBracket -> return "\u001D"
            Key.Spacebar -> return "\u0000"
        }
    }

    if (alt) {
        val letter = hardwareKeyToLetter(event.key)
        if (letter != null) {
            return "\u001B${letter.lowercaseChar()}"
        }
    }

    val arrowPrefix = if (applicationCursorKeys) "\u001BO" else "\u001B["
    val base = when (event.key) {
        Key.Enter, Key.NumPadEnter -> "\r"
        Key.Backspace -> "\u007F"
        Key.Tab -> "\t"
        Key.Escape -> "\u001B"
        Key.DirectionUp -> "${arrowPrefix}A"
        Key.DirectionDown -> "${arrowPrefix}B"
        Key.DirectionRight -> "${arrowPrefix}C"
        Key.DirectionLeft -> "${arrowPrefix}D"
        Key.MoveHome -> "\u001B[H"
        Key.MoveEnd -> "\u001B[F"
        Key.PageUp -> "\u001B[5~"
        Key.PageDown -> "\u001B[6~"
        Key.Delete -> "\u001B[3~"
        Key.Insert -> "\u001B[2~"
        Key.F1 -> "\u001BOP"
        Key.F2 -> "\u001BOQ"
        Key.F3 -> "\u001BOR"
        Key.F4 -> "\u001BOS"
        Key.F5 -> "\u001B[15~"
        Key.F6 -> "\u001B[17~"
        Key.F7 -> "\u001B[18~"
        Key.F8 -> "\u001B[19~"
        Key.F9 -> "\u001B[20~"
        Key.F10 -> "\u001B[21~"
        Key.F11 -> "\u001B[23~"
        Key.F12 -> "\u001B[24~"
        else -> null
    } ?: return null
    return if (alt && !base.startsWith("\u001B")) "\u001B$base" else base
}

private fun hardwareKeyToLetter(key: Key): Char? = when (key) {
    Key.A -> 'A'; Key.B -> 'B'; Key.C -> 'C'; Key.D -> 'D'; Key.E -> 'E'
    Key.F -> 'F'; Key.G -> 'G'; Key.H -> 'H'; Key.I -> 'I'; Key.J -> 'J'
    Key.K -> 'K'; Key.L -> 'L'; Key.M -> 'M'; Key.N -> 'N'; Key.O -> 'O'
    Key.P -> 'P'; Key.Q -> 'Q'; Key.R -> 'R'; Key.S -> 'S'; Key.T -> 'T'
    Key.U -> 'U'; Key.V -> 'V'; Key.W -> 'W'; Key.X -> 'X'; Key.Y -> 'Y'
    Key.Z -> 'Z'
    else -> null
}
