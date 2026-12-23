package com.termiusx.ui.terminal

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.text.InputType
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.OverScroller
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.terminal.ArrowDirection
import com.termiusx.terminal.CellStyle
import com.termiusx.terminal.TerminalColor
import com.termiusx.terminal.TerminalCursorShape
import com.termiusx.terminal.TerminalEmulator
import com.termiusx.terminal.TerminalLineSnapshot
import com.termiusx.terminal.TerminalPoint
import com.termiusx.terminal.TerminalScreenSnapshot
import com.termiusx.terminal.TerminalSelection
import com.termiusx.terminal.UnderlineStyle
import com.termiusx.ui.theme.TerminalColorScheme
import com.termiusx.ui.theme.TerminalFontOption
import com.termiusx.ui.theme.TerminalThemes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Native hardware-accelerated Android View for 60-120fps Termius/Ghostty-grade terminal rendering.
 * Eliminates Compose LazyColumn recomposition overhead and uses a genuine BaseInputConnection
 * for rock-solid IME, hardware keyboard, mouse reporting, selection handles, and OverScroller fling.
 */
class TerminalSurfaceView(context: Context) : View(context) {

    // --- Callbacks wired by TerminalCanvasView ---
    var onSendInput: (String) -> Unit = {}
    var onSendArrow: (ArrowDirection) -> Unit = {}
    var onMouseEvent: (button: Int, col1Based: Int, row1Based: Int, pressed: Boolean) -> Unit = { _, _, _, _ -> }
    var onMouseWheel: (up: Boolean, col1Based: Int, row1Based: Int) -> Unit = { _, _, _ -> }
    var onResizePty: (cols: Int, rows: Int) -> Unit = { _, _ -> }
    var onScaleFontSize: (Float) -> Unit = {}
    var onConsumeOneShotModifiers: () -> Unit = {}
    var onTrackpadStateChanged: (active: Boolean, gear: Int) -> Unit = { _, _ -> }
    var onScrollStateChanged: (isAtBottom: Boolean, scrollbackDepth: Int) -> Unit = { _, _ -> }
    var onSelectionChanged: (selectedText: String?, detectedUrl: String?) -> Unit = { _, _ -> }
    var onZoomHudChanged: (visible: Boolean, fontSp: Float, cols: Int, rows: Int) -> Unit = { _, _, _, _ -> }
    var onFocusReportingChanged: (focused: Boolean) -> Unit = {}

    // --- Configuration ---
    private var emulator: TerminalEmulator? = null
    private var emulatorCollectJob: Job? = null
    private var viewScope: CoroutineScope? = null

    private var colorScheme: TerminalColorScheme = TerminalThemes.TermiusDark
    private var fontOption: TerminalFontOption = TerminalFontOption.JETBRAINS_MONO
    private var fontSizeSp: Float = 12f
    private var userCursorStyle: CursorStyle = CursorStyle.BLOCK
    private var userCursorBlink: Boolean = true
    var doubleTapTabEnabled: Boolean = false
    var pinchZoomEnabled: Boolean = true
    var gestureTrackpadEnabled: Boolean = true
    var cursorSpeed: String = "Normal"
    var legacyBackspace: Boolean = false
    var ctrlActive: Boolean = false
    var altActive: Boolean = false
    var searchQuery: String = ""
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }
    var focusedMatchLine: Int? = null
        set(value) {
            if (field != value) {
                field = value
                if (value != null) scrollToAbsoluteLine(value)
                invalidate()
            }
        }

    // --- Snapshot & Rendering Metrics ---
    private var snapshot: TerminalScreenSnapshot? = null
    private var lastRenderedRevision: Long = -1L
    private var lastScrollbackCount: Int = 0

    private val density: Float = resources.displayMetrics.density
    private val scaledDensity: Float = resources.displayMetrics.scaledDensity
    private val padH: Float = 10f * density
    private val padV: Float = 6f * density

    private var baseTypeface: Typeface = Typeface.MONOSPACE
    private var boldTypeface: Typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    private var italicTypeface: Typeface = Typeface.create(Typeface.MONOSPACE, Typeface.ITALIC)
    private var boldItalicTypeface: Typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD_ITALIC)

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.LEFT
    }
    private val bgPaint = Paint().apply { style = Paint.Style.FILL }
    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val scrollbarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strikePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val drawRunBuilder = StringBuilder(256)

    private var cellWidth: Float = 20f
    private var cellHeight: Float = 40f
    private var baselineOffset: Float = 30f
    private var measuredCols: Int = 80
    private var measuredRows: Int = 24

    // --- Scroll Physics ---
    // scrollOffsetPx == 0f means pinned at the very bottom (live screen).
    // Positive values scroll UP into scrollback history.
    private var scrollOffsetPx: Float = 0f
    private val scroller = OverScroller(context)
    private var lastReportedAtBottom: Boolean = true

    // --- Cursor Blink ---
    private var cursorBlinkOn: Boolean = true
    private var lastBlinkToggleMs: Long = 0L
    private val blinkRunnable = object : Runnable {
        override fun run() {
            val shouldBlink = effectiveCursorBlink()
            if (shouldBlink && isAttachedToWindow) {
                cursorBlinkOn = !cursorBlinkOn
                lastBlinkToggleMs = SystemClock.uptimeMillis()
                invalidate()
                postDelayed(this, 530L)
            } else {
                cursorBlinkOn = true
            }
        }
    }

    // --- Selection & Trackpad & IME Composing ---
    private var activeSelection: TerminalSelection? = null
    private var draggingHandle: Int = 0 // 0=none, 1=start, 2=end
    private var trackpadActive: Boolean = false
    private var trackpadMoved: Boolean = false
    private var trackpadAccX: Float = 0f
    private var trackpadAccY: Float = 0f
    private var trackpadLastX: Float = 0f
    private var trackpadLastY: Float = 0f
    private var altScrollAccY: Float = 0f
    private var mouseDragActive: Boolean = false
    private var lastMouseCol: Int = -1
    private var lastMouseRow: Int = -1
    private var isPinchZooming: Boolean = false
    private var pinchFontSp: Float = 12f
    private var composingText: String = ""

    private val handleRadiusPx: Float = 10f * density
    private val handleHitRadiusPx: Float = 28f * density

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                if (!pinchZoomEnabled) return false
                isPinchZooming = true
                pinchFontSp = fontSizeSp
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (!pinchZoomEnabled) return false
                val next = (pinchFontSp * detector.scaleFactor).coerceIn(8f, 28f)
                if (abs(next - pinchFontSp) >= 0.15f) {
                    pinchFontSp = next
                    applyFontSizeInternal(pinchFontSp)
                    onZoomHudChanged(true, pinchFontSp, measuredCols, measuredRows)
                }
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                if (isPinchZooming) {
                    isPinchZooming = false
                    onScaleFontSize(pinchFontSp)
                    postDelayed({ onZoomHudChanged(false, pinchFontSp, measuredCols, measuredRows) }, 650L)
                }
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                if (!scroller.isFinished) scroller.abortAnimation()
                altScrollAccY = 0f
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (activeSelection != null) {
                    clearSelection()
                    return true
                }
                val snap = snapshot
                if (snap != null && snap.mouseReportingEnabled) {
                    val (col, row) = screenCellAt(e.x, e.y, snap)
                    onMouseEvent(0, col, row, true)
                    onMouseEvent(0, col, row, false)
                }
                // Check if user tapped an explicit OSC 8 hyperlink
                if (snap != null) {
                    val pt = absolutePointAt(e.x, e.y, snap)
                    val line = allLinesFor(snap).getOrNull(pt.absoluteLine)
                    val osc8Url = line?.cells?.getOrNull(pt.col)?.style?.hyperlink
                    if (!osc8Url.isNullOrBlank()) {
                        selectWordAt(e.x, e.y, explicitUrl = osc8Url)
                        return true
                    }
                }
                requestTerminalFocusAndKeyboard()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (doubleTapTabEnabled) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onSendInput("\t")
                    return true
                }
                selectWordAt(e.x, e.y)
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                if (isPinchZooming || draggingHandle != 0) return
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                if (gestureTrackpadEnabled) {
                    trackpadActive = true
                    trackpadMoved = false
                    trackpadAccX = 0f
                    trackpadAccY = 0f
                    trackpadLastX = e.x
                    trackpadLastY = e.y
                    onTrackpadStateChanged(true, 1)
                } else {
                    selectWordAt(e.x, e.y)
                }
            }

            override fun onScroll(
                e1: MotionEvent?,
                e2: MotionEvent,
                distanceX: Float,
                distanceY: Float
            ): Boolean {
                if (isPinchZooming || trackpadActive || draggingHandle != 0) return false
                val snap = snapshot ?: return false

                // Mouse wheel or button-drag reporting in TUIs (tmux, vim, htop, mc)
                if (snap.mouseReportingEnabled) {
                    if (snap.mouseReportingMode == 1002 || snap.mouseReportingMode == 1003) {
                        val (col, row) = screenCellAt(e2.x, e2.y, snap)
                        if (!mouseDragActive) {
                            mouseDragActive = true
                            onMouseEvent(0, col, row, true)
                            lastMouseCol = col
                            lastMouseRow = row
                        } else if (col != lastMouseCol || row != lastMouseRow) {
                            onMouseEvent(32, col, row, true)
                            lastMouseCol = col
                            lastMouseRow = row
                        }
                        return true
                    }
                    altScrollAccY += distanceY
                    val step = max(cellHeight * 1.15f, 24f)
                    val (col, row) = screenCellAt(e2.x, e2.y, snap)
                    while (abs(altScrollAccY) >= step) {
                        if (altScrollAccY > 0) {
                            onMouseWheel(false, col, row)
                            altScrollAccY -= step
                        } else {
                            onMouseWheel(true, col, row)
                            altScrollAccY += step
                        }
                    }
                    return true
                }

                // Alternate screen vertical swipe -> Up/Down arrow keys (less, man, git log)
                if (snap.isAlternateScreen && snap.alternateScrollMode) {
                    altScrollAccY += distanceY
                    val step = max(cellHeight * 1.15f, 24f)
                    while (abs(altScrollAccY) >= step) {
                        if (altScrollAccY > 0) {
                            onSendArrow(ArrowDirection.DOWN)
                            altScrollAccY -= step
                        } else {
                            onSendArrow(ArrowDirection.UP)
                            altScrollAccY += step
                        }
                    }
                    return true
                }

                // Normal scrollback scrolling
                val maxScroll = maxScrollOffsetPx(snap)
                if (maxScroll <= 0f) return false
                // Dragging finger DOWN (distanceY < 0) increases scrollOffsetPx (shows older lines above)
                scrollOffsetPx = (scrollOffsetPx - distanceY).coerceIn(0f, maxScroll)
                notifyScrollStateIfChanged(snap)
                invalidate()
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                val snap = snapshot ?: return false
                if (snap.isAlternateScreen || snap.mouseReportingEnabled || isPinchZooming || trackpadActive) {
                    return false
                }
                val maxScroll = maxScrollOffsetPx(snap).roundToInt()
                if (maxScroll <= 0) return false
                scroller.fling(
                    0,
                    scrollOffsetPx.roundToInt(),
                    0,
                    velocityY.roundToInt(),
                    0,
                    0,
                    0,
                    maxScroll
                )
                postInvalidateOnAnimation()
                return true
            }
        }
    )

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        isClickable = true
        isLongClickable = true
        updateTypeface(TerminalFontOption.JETBRAINS_MONO)
        applyFontSizeInternal(12f)
    }

    // --- Public API ---

    fun bindEmulator(emu: TerminalEmulator) {
        if (emulator === emu && emulatorCollectJob?.isActive == true) return
        val switchingTab = emulator !== emu
        emulator = emu
        emulatorCollectJob?.cancel()
        if (switchingTab) {
            clearSelection()
            scroller.abortAnimation()
            scrollOffsetPx = 0f
            lastScrollbackCount = 0
        }
        snapshot = emu.snapshot.value
        emu.updateDisplayMetrics(colorScheme, cellWidth.roundToInt(), cellHeight.roundToInt())
        if (isAttachedToWindow) {
            startCollectingEmulator()
        }
        recomputeGridSizeAndNotify()
        invalidate()
    }

    fun updateStyle(
        scheme: TerminalColorScheme,
        font: TerminalFontOption,
        sizeSp: Float,
        cursorStyle: CursorStyle,
        cursorBlink: Boolean
    ) {
        var changed = false
        if (colorScheme != scheme) {
            colorScheme = scheme
            changed = true
        }
        if (fontOption != font) {
            updateTypeface(font)
            changed = true
        }
        if (!isPinchZooming && abs(fontSizeSp - sizeSp) > 0.05f) {
            applyFontSizeInternal(sizeSp)
            changed = true
        }
        if (userCursorStyle != cursorStyle) {
            userCursorStyle = cursorStyle
            changed = true
        }
        if (userCursorBlink != cursorBlink) {
            userCursorBlink = cursorBlink
            restartBlinkTimer()
            changed = true
        }
        emulator?.updateDisplayMetrics(colorScheme, cellWidth.roundToInt(), cellHeight.roundToInt())
        if (changed) invalidate()
    }

    fun requestTerminalFocusAndKeyboard() {
        requestFocus()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
    }

    fun hideSoftKeyboard() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(windowToken, 0)
    }

    fun scrollToBottom() {
        scroller.abortAnimation()
        scrollOffsetPx = 0f
        snapshot?.let { notifyScrollStateIfChanged(it) }
        invalidate()
    }

    fun scrollToAbsoluteLine(absLine: Int) {
        val snap = snapshot ?: return
        val total = allLinesFor(snap).size
        val visibleRows = max(1, ((height - padV * 2f) / cellHeight).toInt())
        val targetTopLine = (absLine - visibleRows / 3).coerceIn(0, max(0, total - visibleRows))
        val bottomTopLine = max(0, total - visibleRows)
        val linesAboveBottom = (bottomTopLine - targetTopLine).coerceAtLeast(0)
        scroller.abortAnimation()
        scrollOffsetPx = (linesAboveBottom * cellHeight).coerceIn(0f, maxScrollOffsetPx(snap))
        notifyScrollStateIfChanged(snap)
        invalidate()
    }

    fun startSelectionOnVisibleScreen() {
        val snap = snapshot ?: return
        val total = allLinesFor(snap).size
        if (total == 0) return
        val centerRow = (firstVisibleLineIndex(snap) + measuredRows / 2).coerceIn(0, total - 1)
        val col = (measuredCols / 2).coerceIn(0, (snap.cols - 1).coerceAtLeast(0))
        val emu = emulator ?: return
        val sel = emu.findWordSelectionAt(centerRow, col, snap)
            ?: TerminalSelection(TerminalPoint(centerRow, 0), TerminalPoint(centerRow, (snap.cols - 1).coerceAtLeast(0)))
        setSelection(sel)
    }

    fun selectAllVisibleAndScrollback() {
        val snap = snapshot ?: return
        val lines = allLinesFor(snap)
        if (lines.isEmpty()) return
        val lastLineIdx = lines.lastIndex
        val lastCol = (lines[lastLineIdx].cells.lastIndex).coerceAtLeast(0)
        setSelection(TerminalSelection(TerminalPoint(0, 0), TerminalPoint(lastLineIdx, lastCol)))
    }

    fun clearSelection() {
        if (activeSelection != null) {
            activeSelection = null
            draggingHandle = 0
            onSelectionChanged(null, null)
            invalidate()
        }
    }

    fun getSelectedText(): String? {
        val sel = activeSelection ?: return null
        val snap = snapshot ?: return null
        return emulator?.extractSelectedText(sel, snap)?.takeIf { it.isNotEmpty() }
    }

    // --- Lifecycle ---

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        startCollectingEmulator()
        restartBlinkTimer()
        post { if (isAttachedToWindow) requestFocus() }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(blinkRunnable)
        emulatorCollectJob?.cancel()
        emulatorCollectJob = null
        viewScope?.cancel()
        viewScope = null
        super.onDetachedFromWindow()
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: android.graphics.Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        if (snapshot?.focusReportingEnabled == true) {
            onFocusReportingChanged(gainFocus)
        }
        invalidate()
    }

    private fun startCollectingEmulator() {
        val emu = emulator ?: return
        val scope = viewScope ?: return
        emulatorCollectJob?.cancel()
        emulatorCollectJob = scope.launch {
            emu.snapshot.collect { nextSnap ->
                val prevScrollback = lastScrollbackCount
                val newScrollback = if (nextSnap.isAlternateScreen) 0 else nextSnap.scrollback.size
                // If user is scrolled up reading logs, keep their viewport anchored on the same lines
                if (scrollOffsetPx > 0.5f && !nextSnap.isAlternateScreen && newScrollback > prevScrollback) {
                    scrollOffsetPx = (scrollOffsetPx + (newScrollback - prevScrollback) * cellHeight)
                        .coerceAtMost(maxScrollOffsetPx(nextSnap))
                } else if (nextSnap.isAlternateScreen) {
                    scrollOffsetPx = 0f
                }
                lastScrollbackCount = newScrollback
                val prevBlinkOverride = snapshot?.cursorBlinkOverride
                snapshot = nextSnap
                lastRenderedRevision = nextSnap.revision
                if (prevBlinkOverride != nextSnap.cursorBlinkOverride) {
                    restartBlinkTimer()
                }
                notifyScrollStateIfChanged(nextSnap)
                invalidate()
            }
        }
    }

    private fun effectiveCursorBlink(): Boolean =
        snapshot?.cursorBlinkOverride ?: userCursorBlink

    private fun restartBlinkTimer() {
        removeCallbacks(blinkRunnable)
        cursorBlinkOn = true
        if (effectiveCursorBlink() && isAttachedToWindow) {
            postDelayed(blinkRunnable, 530L)
        }
    }

    private fun updateTypeface(option: TerminalFontOption) {
        fontOption = option
        val loaded = runCatching { ResourcesCompat.getFont(context, option.fontResId) }.getOrNull()
            ?: Typeface.MONOSPACE
        baseTypeface = loaded
        boldTypeface = Typeface.create(loaded, Typeface.BOLD)
        italicTypeface = Typeface.create(loaded, Typeface.ITALIC)
        boldItalicTypeface = Typeface.create(loaded, Typeface.BOLD_ITALIC)
        textPaint.typeface = baseTypeface
        recalculateFontMetrics()
    }

    private fun applyFontSizeInternal(sizeSp: Float) {
        fontSizeSp = sizeSp.coerceIn(8f, 28f)
        textPaint.textSize = fontSizeSp * scaledDensity
        recalculateFontMetrics()
        recomputeGridSizeAndNotify()
        invalidate()
    }

    private fun recalculateFontMetrics() {
        textPaint.typeface = baseTypeface
        textPaint.textSize = fontSizeSp * scaledDensity
        cellWidth = max(6f, textPaint.measureText("M"))
        val fm = textPaint.fontMetrics
        val rawHeight = fm.descent - fm.ascent + fm.leading
        cellHeight = max(14f, rawHeight * 1.12f)
        baselineOffset = -fm.ascent + (cellHeight - rawHeight) * 0.45f
        emulator?.updateDisplayMetrics(colorScheme, cellWidth.roundToInt(), cellHeight.roundToInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        recomputeGridSizeAndNotify()
    }

    private fun recomputeGridSizeAndNotify() {
        if (width <= 0 || height <= 0) return
        val availW = (width - padH * 2f).coerceAtLeast(cellWidth * 24f)
        val availH = (height - padV * 2f).coerceAtLeast(cellHeight * 8f)
        val nextCols = (availW / cellWidth).toInt().coerceIn(24, 220)
        val nextRows = (availH / cellHeight).toInt().coerceIn(8, 100)
        if (nextCols != measuredCols || nextRows != measuredRows) {
            measuredCols = nextCols
            measuredRows = nextRows
            onResizePty(nextCols, nextRows)
        }
    }

    // --- Scrolling Helpers ---

    private fun allLinesFor(snap: TerminalScreenSnapshot): List<TerminalLineSnapshot> =
        if (snap.isAlternateScreen) snap.screen else (snap.scrollback + snap.screen)

    private fun maxScrollOffsetPx(snap: TerminalScreenSnapshot): Float {
        if (snap.isAlternateScreen) return 0f
        return (snap.scrollback.size * cellHeight).coerceAtLeast(0f)
    }

    private fun firstVisibleLineIndex(snap: TerminalScreenSnapshot): Int {
        val sbCount = if (snap.isAlternateScreen) 0 else snap.scrollback.size
        val scrollLines = (scrollOffsetPx / cellHeight).toInt().coerceIn(0, sbCount)
        return (sbCount - scrollLines).coerceAtLeast(0)
    }

    private fun notifyScrollStateIfChanged(snap: TerminalScreenSnapshot) {
        val atBottom = scrollOffsetPx <= cellHeight * 0.5f || snap.isAlternateScreen
        if (atBottom != lastReportedAtBottom) {
            lastReportedAtBottom = atBottom
            onScrollStateChanged(atBottom, if (snap.isAlternateScreen) 0 else snap.scrollback.size)
        }
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            val snap = snapshot
            if (snap != null) {
                scrollOffsetPx = scroller.currY.toFloat().coerceIn(0f, maxScrollOffsetPx(snap))
                notifyScrollStateIfChanged(snap)
            }
            postInvalidateOnAnimation()
        }
    }

    // --- Coordinate Mapping ---

    private fun screenCellAt(x: Float, y: Float, snap: TerminalScreenSnapshot): Pair<Int, Int> {
        val col = (((x - padH) / cellWidth).toInt() + 1).coerceIn(1, snap.cols)
        val row = (((y - padV) / cellHeight).toInt() + 1).coerceIn(1, snap.rows)
        return col to row
    }

    private fun absolutePointAt(x: Float, y: Float, snap: TerminalScreenSnapshot): TerminalPoint {
        val sbCount = if (snap.isAlternateScreen) 0 else snap.scrollback.size
        val subPixelRem = scrollOffsetPx - (scrollOffsetPx / cellHeight).toInt() * cellHeight
        val firstLine = firstVisibleLineIndex(snap)
        val rowInViewport = ((y - padV - subPixelRem) / cellHeight).toInt()
        val totalLines = sbCount + snap.screen.size
        val absLine = (firstLine + rowInViewport).coerceIn(0, (totalLines - 1).coerceAtLeast(0))
        val col = ((x - padH) / cellWidth).toInt().coerceIn(0, (snap.cols - 1).coerceAtLeast(0))
        return TerminalPoint(absLine, col)
    }

    private fun handleScreenPosition(point: TerminalPoint, isEnd: Boolean, snap: TerminalScreenSnapshot): Pair<Float, Float>? {
        val firstLine = firstVisibleLineIndex(snap)
        val subPixelRem = scrollOffsetPx - (scrollOffsetPx / cellHeight).toInt() * cellHeight
        val relRow = point.absoluteLine - firstLine
        if (relRow < -1 || relRow > measuredRows + 1) return null
        val x = padH + (point.col + (if (isEnd) 1 else 0)) * cellWidth
        val y = padV + subPixelRem + (relRow + 1) * cellHeight + handleRadiusPx * 0.9f
        return x to y
    }

    private fun selectWordAt(x: Float, y: Float, explicitUrl: String? = null) {
        val snap = snapshot ?: return
        val emu = emulator ?: return
        val pt = absolutePointAt(x, y, snap)
        val sel = emu.findWordSelectionAt(pt.absoluteLine, pt.col, snap) ?: return
        setSelection(sel, explicitUrl ?: emu.findUrlAt(pt.absoluteLine, pt.col, snap))
    }

    private fun setSelection(sel: TerminalSelection, precomputedUrl: String? = null) {
        val snap = snapshot ?: return
        val emu = emulator ?: return
        activeSelection = sel
        val text = emu.extractSelectedText(sel, snap)
        val url = precomputedUrl
            ?: emu.findUrlAt(sel.normalizedStart.absoluteLine, sel.normalizedStart.col, snap)
            ?: text.trim().takeIf { it.startsWith("http://") || it.startsWith("https://") }
        onSelectionChanged(text.takeIf { it.isNotEmpty() }, url)
        invalidate()
    }

    // --- Touch Dispatch ---

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val snap = snapshot

        // 1. Check pinch zoom first
        scaleDetector.onTouchEvent(event)
        if (isPinchZooming) {
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                isPinchZooming = false
            }
            return true
        }

        // 2. Check active selection teardrop handle drag
        if (snap != null && activeSelection != null) {
            val sel = activeSelection!!
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val startPos = handleScreenPosition(sel.normalizedStart, false, snap)
                    val endPos = handleScreenPosition(sel.normalizedEnd, true, snap)
                    val dStart = startPos?.let { hypot(event.x - it.first, event.y - it.second) } ?: Float.MAX_VALUE
                    val dEnd = endPos?.let { hypot(event.x - it.first, event.y - it.second) } ?: Float.MAX_VALUE
                    if (dStart <= handleHitRadiusPx && dStart <= dEnd) {
                        draggingHandle = 1
                        parent?.requestDisallowInterceptTouchEvent(true)
                        return true
                    } else if (dEnd <= handleHitRadiusPx) {
                        draggingHandle = 2
                        parent?.requestDisallowInterceptTouchEvent(true)
                        return true
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (draggingHandle != 0) {
                        val pt = absolutePointAt(event.x, event.y - handleRadiusPx * 1.4f, snap)
                        val updated = if (draggingHandle == 1) {
                            TerminalSelection(pt, sel.normalizedEnd)
                        } else {
                            TerminalSelection(sel.normalizedStart, pt)
                        }
                        // Edge auto-scroll while dragging handle
                        if (event.y < cellHeight * 2f) {
                            scrollOffsetPx = (scrollOffsetPx + cellHeight * 0.45f).coerceAtMost(maxScrollOffsetPx(snap))
                        } else if (event.y > height - cellHeight * 2f) {
                            scrollOffsetPx = (scrollOffsetPx - cellHeight * 0.45f).coerceAtLeast(0f)
                        }
                        setSelection(updated)
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (draggingHandle != 0) {
                        draggingHandle = 0
                        return true
                    }
                }
            }
        }

        // 3. Handle Termius 3-gear long-press Cursor Trackpad
        if (trackpadActive) {
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - trackpadLastX
                    val dy = event.y - trackpadLastY
                    trackpadLastX = event.x
                    trackpadLastY = event.y
                    val speedScale = when (cursorSpeed) {
                        "Slow" -> 1.45f
                        "Fast" -> 0.68f
                        else -> 1.0f
                    }
                    val speed = max(abs(dx), abs(dy))
                    val gear = when {
                        speed > 26f -> 3
                        speed > 13f -> 2
                        else -> 1
                    }
                    onTrackpadStateChanged(true, gear)
                    val threshold = when (gear) {
                        3 -> 13f * speedScale
                        2 -> 19f * speedScale
                        else -> 26f * speedScale
                    }
                    trackpadAccX += dx
                    trackpadAccY += dy
                    while (abs(trackpadAccX) >= threshold) {
                        trackpadMoved = true
                        if (trackpadAccX > 0) {
                            onSendArrow(ArrowDirection.RIGHT)
                            trackpadAccX -= threshold
                        } else {
                            onSendArrow(ArrowDirection.LEFT)
                            trackpadAccX += threshold
                        }
                    }
                    while (abs(trackpadAccY) >= threshold) {
                        trackpadMoved = true
                        if (trackpadAccY > 0) {
                            onSendArrow(ArrowDirection.DOWN)
                            trackpadAccY -= threshold
                        } else {
                            onSendArrow(ArrowDirection.UP)
                            trackpadAccY += threshold
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val moved = trackpadMoved
                    trackpadActive = false
                    trackpadMoved = false
                    onTrackpadStateChanged(false, 1)
                    // Stationary long-press without dragging opens smart word selection + Copy/Paste/URL bar!
                    if (!moved && event.actionMasked == MotionEvent.ACTION_UP) {
                        selectWordAt(event.x, event.y)
                    }
                    return true
                }
            }
        }

        // 4. Release mouse drag if active
        if (mouseDragActive && (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL)) {
            mouseDragActive = false
            if (snap != null) {
                val (col, row) = screenCellAt(event.x, event.y, snap)
                onMouseEvent(0, col, row, false)
            }
        }

        if (event.actionMasked == MotionEvent.ACTION_UP) {
            performClick()
        }
        gestureDetector.onTouchEvent(event)
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    // --- Real Android IME & Hardware Keyboard InputConnection ---

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_ACTION_NONE
        return TerminalInputConnection(this)
    }

    private fun handleCommittedInput(raw: String) {
        if (raw.isEmpty()) return
        composingText = ""
        clearSelection()
        scrollToBottom()
        val normalized = raw.replace("\r\n", "\r").replace("\n", "\r")
        val transformed = applyModifiersToInput(normalized, ctrlActive, altActive)
        onSendInput(transformed)
        if (ctrlActive || altActive) onConsumeOneShotModifiers()
        restartBlinkTimer()
        invalidate()
    }

    private fun handleBackspaceCount(count: Int) {
        if (count <= 0) return
        clearSelection()
        scrollToBottom()
        val bs = if (legacyBackspace) "\u0008" else "\u007F"
        onSendInput(bs.repeat(count))
        restartBlinkTimer()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val seq = mapAndroidKeyEvent(event)
        if (seq != null) {
            composingText = ""
            clearSelection()
            scrollToBottom()
            onSendInput(seq)
            if (ctrlActive || altActive) onConsumeOneShotModifiers()
            restartBlinkTimer()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun mapAndroidKeyEvent(event: KeyEvent): String? {
        if (event.action != KeyEvent.ACTION_DOWN) return null
        val ctrl = event.isCtrlPressed || ctrlActive
        val alt = event.isAltPressed || altActive
        val shift = event.isShiftPressed
        val appCursor = snapshot?.applicationCursorKeys == true

        if (event.keyCode == KeyEvent.KEYCODE_TAB && shift) return "\u001B[Z"

        if (ctrl) {
            val ctrlChar: Char? = when (event.keyCode) {
                KeyEvent.KEYCODE_SPACE -> '\u0000'
                in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> (event.keyCode - KeyEvent.KEYCODE_A + 1).toChar()
                KeyEvent.KEYCODE_LEFT_BRACKET -> '\u001B'
                KeyEvent.KEYCODE_BACKSLASH -> '\u001C'
                KeyEvent.KEYCODE_RIGHT_BRACKET -> '\u001D'
                KeyEvent.KEYCODE_MINUS -> '\u001F'
                KeyEvent.KEYCODE_6 -> '\u001E'
                KeyEvent.KEYCODE_2 -> '\u0000'
                else -> null
            }
            if (ctrlChar != null) {
                return if (alt) "\u001B$ctrlChar" else ctrlChar.toString()
            }
        }

        if (ctrl || alt) {
            val code = when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> "A"
                KeyEvent.KEYCODE_DPAD_DOWN -> "B"
                KeyEvent.KEYCODE_DPAD_RIGHT -> "C"
                KeyEvent.KEYCODE_DPAD_LEFT -> "D"
                KeyEvent.KEYCODE_MOVE_HOME -> "H"
                KeyEvent.KEYCODE_MOVE_END -> "F"
                else -> null
            }
            if (code != null) {
                val mod = 1 + (if (shift) 1 else 0) + (if (alt) 2 else 0) + (if (ctrl) 4 else 0)
                return "\u001B[1;$mod$code"
            }
        }

        val arrowPrefix = if (appCursor) "\u001BO" else "\u001B["
        val special: String? = when (event.keyCode) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "\r"
            KeyEvent.KEYCODE_DEL -> if (legacyBackspace) "\u0008" else "\u007F"
            KeyEvent.KEYCODE_FORWARD_DEL -> "\u001B[3~"
            KeyEvent.KEYCODE_TAB -> "\t"
            KeyEvent.KEYCODE_ESCAPE -> "\u001B"
            KeyEvent.KEYCODE_DPAD_UP -> "${arrowPrefix}A"
            KeyEvent.KEYCODE_DPAD_DOWN -> "${arrowPrefix}B"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "${arrowPrefix}C"
            KeyEvent.KEYCODE_DPAD_LEFT -> "${arrowPrefix}D"
            KeyEvent.KEYCODE_MOVE_HOME -> "${arrowPrefix}H"
            KeyEvent.KEYCODE_MOVE_END -> "${arrowPrefix}F"
            KeyEvent.KEYCODE_INSERT -> "\u001B[2~"
            KeyEvent.KEYCODE_PAGE_UP -> "\u001B[5~"
            KeyEvent.KEYCODE_PAGE_DOWN -> "\u001B[6~"
            KeyEvent.KEYCODE_F1 -> "\u001BOP"
            KeyEvent.KEYCODE_F2 -> "\u001BOQ"
            KeyEvent.KEYCODE_F3 -> "\u001BOR"
            KeyEvent.KEYCODE_F4 -> "\u001BOS"
            KeyEvent.KEYCODE_F5 -> "\u001B[15~"
            KeyEvent.KEYCODE_F6 -> "\u001B[17~"
            KeyEvent.KEYCODE_F7 -> "\u001B[18~"
            KeyEvent.KEYCODE_F8 -> "\u001B[19~"
            KeyEvent.KEYCODE_F9 -> "\u001B[20~"
            KeyEvent.KEYCODE_F10 -> "\u001B[21~"
            KeyEvent.KEYCODE_F11 -> "\u001B[23~"
            KeyEvent.KEYCODE_F12 -> "\u001B[24~"
            else -> null
        }
        if (special != null) {
            return if (alt && !special.startsWith("\u001B")) "\u001B$special" else special
        }

        val unicode = event.getUnicodeChar(event.metaState and (KeyEvent.META_CTRL_MASK or KeyEvent.META_ALT_MASK).inv())
        if (unicode > 0 && !event.isSystem) {
            val ch = String(Character.toChars(unicode))
            return applyModifiersToInput(ch, ctrl, alt)
        }
        return null
    }

    private inner class TerminalInputConnection(targetView: View) : BaseInputConnection(targetView, false) {
        override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
            val str = text?.toString().orEmpty()
            if (str.isNotEmpty()) {
                handleCommittedInput(str)
            } else if (composingText.isNotEmpty()) {
                composingText = ""
                invalidate()
            }
            return true
        }

        override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
            composingText = text?.toString().orEmpty()
            invalidate()
            return true
        }

        override fun finishComposingText(): Boolean {
            if (composingText.isNotEmpty()) {
                val pending = composingText
                composingText = ""
                handleCommittedInput(pending)
            }
            return true
        }

        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            if (composingText.isNotEmpty()) {
                composingText = composingText.dropLast(beforeLength.coerceAtMost(composingText.length))
                invalidate()
                return true
            }
            if (beforeLength > 0) {
                handleBackspaceCount(beforeLength)
            }
            if (afterLength > 0) {
                onSendInput("\u001B[3~".repeat(afterLength))
            }
            return true
        }

        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (composingText.isNotEmpty() && event.keyCode == KeyEvent.KEYCODE_DEL) {
                    composingText = composingText.dropLast(1)
                    invalidate()
                    return true
                }
                if (onKeyDown(event.keyCode, event)) return true
            }
            return super.sendKeyEvent(event)
        }

        override fun performEditorAction(actionCode: Int): Boolean {
            handleCommittedInput("\r")
            return true
        }
    }

    // --- 60-120fps Hardware Canvas Drawing ---

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val snap = snapshot
        val defaultBgArgb = (if (snap?.reverseVideo == true) colorScheme.foreground else colorScheme.background).toArgb()
        val defaultFgArgb = (if (snap?.reverseVideo == true) colorScheme.background else colorScheme.foreground).toArgb()
        val cursorArgb = colorScheme.cursor.toArgb()
        val selectionArgb = colorScheme.selection.toArgb()

        canvas.drawColor(defaultBgArgb)
        if (snap == null) return

        val allLines = allLinesFor(snap)
        val sbCount = if (snap.isAlternateScreen) 0 else snap.scrollback.size
        val firstLine = firstVisibleLineIndex(snap)
        val subPixelRem = scrollOffsetPx - (scrollOffsetPx / cellHeight).toInt() * cellHeight
        val maxRowsToDraw = ((height - padV) / cellHeight).toInt() + 2
        val needle = searchQuery.trim().lowercase()
        val sel = activeSelection

        val firstRowToDraw = if (subPixelRem > 0.5f && firstLine > 0) -1 else 0
        canvas.save()
        canvas.clipRect(0f, padV, width.toFloat(), (height - padV).coerceAtLeast(padV))

        for (vRow in firstRowToDraw until maxRowsToDraw) {
            val absIdx = firstLine + vRow
            if (absIdx !in allLines.indices) continue
            val line = allLines[absIdx]
            val topY = padV + subPixelRem + vRow * cellHeight
            if (topY > height) break
            val bottomY = topY + cellHeight
            val baseY = topY + baselineOffset
            val cells = line.cells

            // 1. Batched cell backgrounds
            var c = 0
            while (c < cells.size) {
                val cell = cells[c]
                val style = cell.style
                val bgColor = resolveCellBgArgb(style, snap, defaultBgArgb, defaultFgArgb)
                if (bgColor != null) {
                    var runEnd = c + 1
                    while (runEnd < cells.size && resolveCellBgArgb(cells[runEnd].style, snap, defaultBgArgb, defaultFgArgb) == bgColor) {
                        runEnd++
                    }
                    bgPaint.color = bgColor
                    canvas.drawRect(
                        padH + c * cellWidth,
                        topY,
                        padH + runEnd * cellWidth,
                        bottomY,
                        bgPaint
                    )
                    c = runEnd
                } else {
                    c++
                }
            }

            // 2. Search highlight spans (column-accurate even with wide CJK/emoji cells)
            if (needle.isNotEmpty()) {
                val plain = line.plainText().lowercase()
                var matchPos = plain.indexOf(needle)
                if (matchPos >= 0) {
                    val hlColor = if (focusedMatchLine == absIdx) 0xFFFFB300.toInt() else 0x88FFB300.toInt()
                    bgPaint.color = hlColor
                    val charToCol = IntArray(plain.length + 1)
                    var chIdx = 0
                    for (ci in cells.indices) {
                        if (cells[ci].width > 0) {
                            val tLen = cells[ci].text.length
                            repeat(tLen) {
                                if (chIdx < plain.length) charToCol[chIdx++] = ci
                            }
                        }
                    }
                    charToCol[plain.length] = cells.size
                    while (matchPos >= 0) {
                        val endPos = (matchPos + needle.length).coerceAtMost(plain.length)
                        val startCol = charToCol[matchPos]
                        val endCol = charToCol[endPos].coerceAtLeast(startCol + 1)
                        canvas.drawRect(
                            padH + startCol * cellWidth,
                            topY,
                            padH + endCol * cellWidth,
                            bottomY,
                            bgPaint
                        )
                        matchPos = plain.indexOf(needle, matchPos + needle.length)
                    }
                }
            }

            // 3. Selection highlight
            if (sel != null && absIdx in sel.normalizedStart.absoluteLine..sel.normalizedEnd.absoluteLine) {
                val sCol = if (absIdx == sel.normalizedStart.absoluteLine) sel.normalizedStart.col else 0
                val eCol = if (absIdx == sel.normalizedEnd.absoluteLine) sel.normalizedEnd.col else (cells.lastIndex.coerceAtLeast(0))
                bgPaint.color = selectionArgb
                canvas.drawRect(
                    padH + sCol * cellWidth,
                    topY,
                    padH + (eCol + 1) * cellWidth,
                    bottomY,
                    bgPaint
                )
            }

            // 4. Cursor background (underneath glyph for BLOCK cursor)
            val screenRowIdx = absIdx - sbCount
            val isCursorHere = snap.cursorVisible && screenRowIdx == snap.cursorRow && cursorBlinkOn
            val effCursorShape = snap.cursorShapeOverride ?: when (userCursorStyle) {
                CursorStyle.BLOCK -> TerminalCursorShape.BLOCK
                CursorStyle.UNDERLINE -> TerminalCursorShape.UNDERLINE
                CursorStyle.BAR -> TerminalCursorShape.BAR
            }
            if (isCursorHere && effCursorShape == TerminalCursorShape.BLOCK) {
                val cx = padH + snap.cursorCol * cellWidth
                val cursorCellW = cells.getOrNull(snap.cursorCol)?.width?.coerceIn(1, 2) ?: 1
                cursorPaint.color = cursorArgb
                cursorPaint.style = Paint.Style.FILL
                canvas.drawRect(cx, topY, cx + cursorCellW * cellWidth, bottomY, cursorPaint)
            }

            // 5. Glyphs + Decorations
            var col = 0
            while (col < cells.size) {
                val cell = cells[col]
                if (cell.width == 0) {
                    col++
                    continue
                }
                val style = cell.style
                val cellX = padH + col * cellWidth
                val spanW = cell.width * cellWidth
                val onBlockCursor = isCursorHere && effCursorShape == TerminalCursorShape.BLOCK && col == snap.cursorCol
                val fgArgb = if (onBlockCursor) {
                    defaultBgArgb
                } else {
                    resolveCellFgArgb(style, snap, defaultBgArgb, defaultFgArgb)
                }

                // Draw text or custom vector glyph
                val text = cell.text
                if (!style.hidden && text != " " && text.isNotEmpty()) {
                    val drawnVector = text.length == 1 &&
                        TerminalGlyphPainter.drawCustomGlyph(canvas, text[0], cellX, topY, cellWidth, cellHeight, fgArgb)

                    if (!drawnVector) {
                        applyPaintStyle(style, fgArgb)
                        // Fast-path: batch contiguous printable ASCII cells with identical style
                        if (cell.width == 1 && text.length == 1 && text[0].code in 0x21..0x7E && !onBlockCursor) {
                            val runStart = col
                            drawRunBuilder.setLength(0)
                            while (col < cells.size) {
                                val nextCell = cells[col]
                                val nextCursorBlock = isCursorHere && effCursorShape == TerminalCursorShape.BLOCK && col == snap.cursorCol
                                if (nextCursorBlock || nextCell.width != 1 || nextCell.style != style ||
                                    nextCell.text.length != 1 || nextCell.text[0].code !in 0x20..0x7E
                                ) break
                                drawRunBuilder.append(nextCell.text[0])
                                col++
                            }
                            canvas.drawText(drawRunBuilder, 0, drawRunBuilder.length, padH + runStart * cellWidth, baseY, textPaint)
                            // Draw decorations across the batched run
                            drawCellDecorations(
                                canvas,
                                style,
                                padH + runStart * cellWidth,
                                padH + col * cellWidth,
                                topY,
                                baseY,
                                fgArgb,
                                snap
                            )
                            continue
                        } else {
                            canvas.drawText(text, cellX, baseY, textPaint)
                        }
                    }
                }

                drawCellDecorations(canvas, style, cellX, cellX + spanW, topY, baseY, fgArgb, snap)
                col += cell.width.coerceAtLeast(1)
            }

            // 6. Underline / Bar Cursor + live IME composing preview
            if (isCursorHere) {
                val cx = padH + snap.cursorCol * cellWidth
                cursorPaint.color = cursorArgb
                cursorPaint.style = Paint.Style.FILL
                when (effCursorShape) {
                    TerminalCursorShape.UNDERLINE -> {
                        val h = max(2f * density, cellHeight * 0.10f)
                        canvas.drawRect(cx, bottomY - h, cx + cellWidth, bottomY, cursorPaint)
                    }
                    TerminalCursorShape.BAR -> {
                        val w = max(2f * density, cellWidth * 0.16f)
                        canvas.drawRect(cx, topY, cx + w, bottomY, cursorPaint)
                    }
                    TerminalCursorShape.BLOCK -> Unit
                }

                // Render live IME composing text preview cleanly at cursor
                if (composingText.isNotEmpty()) {
                    val compW = textPaint.measureText(composingText)
                    bgPaint.color = defaultBgArgb
                    canvas.drawRect(cx, topY, cx + compW, bottomY, bgPaint)
                    textPaint.typeface = baseTypeface
                    textPaint.color = cursorArgb
                    canvas.drawText(composingText, cx, baseY, textPaint)
                    TerminalGlyphPainter.drawUnderline(canvas, UnderlineStyle.DOTTED, cx, cx + compW, baseY, cellHeight, cursorArgb)
                }
            }
        }
        canvas.restore()

        // 7. Draggable Selection Teardrop Handles
        if (sel != null) {
            handlePaint.color = cursorArgb
            handleScreenPosition(sel.normalizedStart, false, snap)?.let { (hx, hy) ->
                canvas.drawCircle(hx, hy, handleRadiusPx, handlePaint)
                canvas.drawRect(hx, hy - handleRadiusPx, hx + handleRadiusPx, hy, handlePaint)
            }
            handleScreenPosition(sel.normalizedEnd, true, snap)?.let { (hx, hy) ->
                canvas.drawCircle(hx, hy, handleRadiusPx, handlePaint)
                canvas.drawRect(hx - handleRadiusPx, hy - handleRadiusPx, hx, hy, handlePaint)
            }
        }

        // 8. Subtle Scrollback Indicator Thumb
        if (!snap.isAlternateScreen && snap.scrollback.isNotEmpty() && scrollOffsetPx > 1f) {
            val totalLines = (snap.scrollback.size + snap.screen.size).toFloat()
            val viewportH = (height - padV * 2f).coerceAtLeast(1f)
            val thumbH = max(28f * density, viewportH * (snap.screen.size / totalLines))
            val maxScroll = maxScrollOffsetPx(snap).coerceAtLeast(1f)
            val fractionFromTop = 1f - (scrollOffsetPx / maxScroll).coerceIn(0f, 1f)
            val thumbTop = padV + fractionFromTop * (viewportH - thumbH)
            scrollbarPaint.color = (cursorArgb and 0x00FFFFFF) or 0x88000000.toInt()
            val barW = 3.5f * density
            canvas.drawRoundRect(
                width - barW - 3f * density,
                thumbTop,
                width - 3f * density,
                thumbTop + thumbH,
                barW,
                barW,
                scrollbarPaint
            )
        }
    }

    private fun applyPaintStyle(style: CellStyle, fgArgb: Int) {
        textPaint.color = fgArgb
        textPaint.typeface = when {
            style.bold && style.italic -> boldItalicTypeface
            style.bold -> boldTypeface
            style.italic -> italicTypeface
            else -> baseTypeface
        }
    }

    private fun resolveCellFgArgb(
        style: CellStyle,
        snap: TerminalScreenSnapshot,
        defaultBgArgb: Int,
        defaultFgArgb: Int
    ): Int {
        val rawFg = if (style.fg == TerminalColor.DefaultFg) {
            Color(defaultFgArgb)
        } else {
            style.fg.resolve(colorScheme, isForeground = true, boldBright = style.bold, paletteOverrides = snap.paletteOverrides)
        }
        val rawBg = if (style.bg == TerminalColor.DefaultBg) {
            Color(defaultBgArgb)
        } else {
            style.bg.resolve(colorScheme, isForeground = false, paletteOverrides = snap.paletteOverrides)
        }
        val chosen = if (style.inverse) rawBg else rawFg
        val dimmed = if (style.dim) chosen.copy(alpha = 0.62f) else chosen
        return dimmed.toArgb()
    }

    private fun resolveCellBgArgb(
        style: CellStyle,
        snap: TerminalScreenSnapshot,
        defaultBgArgb: Int,
        defaultFgArgb: Int
    ): Int? {
        if (!style.inverse && style.bg == TerminalColor.DefaultBg) return null
        val chosen = if (style.inverse) {
            if (style.fg == TerminalColor.DefaultFg) {
                Color(defaultFgArgb)
            } else {
                style.fg.resolve(colorScheme, isForeground = true, boldBright = style.bold, paletteOverrides = snap.paletteOverrides)
            }
        } else {
            style.bg.resolve(colorScheme, isForeground = false, paletteOverrides = snap.paletteOverrides)
        }
        return chosen.toArgb()
    }

    private fun drawCellDecorations(
        canvas: Canvas,
        style: CellStyle,
        left: Float,
        right: Float,
        topY: Float,
        baseY: Float,
        fgArgb: Int,
        snap: TerminalScreenSnapshot
    ) {
        val uStyle = when {
            style.underlineStyle != UnderlineStyle.NONE -> style.underlineStyle
            style.underline -> UnderlineStyle.SINGLE
            !style.hyperlink.isNullOrBlank() -> UnderlineStyle.DOTTED
            else -> UnderlineStyle.NONE
        }
        if (uStyle != UnderlineStyle.NONE) {
            val uColor = style.underlineColor
                ?.resolve(colorScheme, isForeground = true, paletteOverrides = snap.paletteOverrides)
                ?.toArgb()
                ?: fgArgb
            TerminalGlyphPainter.drawUnderline(canvas, uStyle, left, right, baseY, cellHeight, uColor)
        }
        if (style.strikethrough) {
            strikePaint.color = fgArgb
            strikePaint.strokeWidth = max(1.3f, cellHeight * 0.06f)
            val midY = topY + cellHeight * 0.52f
            canvas.drawLine(left, midY, right, midY, strikePaint)
        }
        if (style.overline) {
            strikePaint.color = fgArgb
            strikePaint.strokeWidth = max(1.3f, cellHeight * 0.06f)
            canvas.drawLine(left, topY + 1.5f, right, topY + 1.5f, strikePaint)
        }
    }

    companion object {
        fun applyModifiersToInput(input: String, ctrl: Boolean, alt: Boolean): String {
            if (!ctrl && !alt) return input
            return buildString {
                input.forEachIndexed { idx, ch ->
                    if (idx == 0) {
                        var codeChar = ch
                        if (ctrl) {
                            val upper = ch.uppercaseChar()
                            codeChar = when {
                                ch == ' ' || ch == '@' || ch == '2' -> '\u0000'
                                upper in 'A'..'Z' -> (upper.code - 64).toChar()
                                ch == '[' || ch == '3' -> '\u001B'
                                ch == '\\' || ch == '4' -> '\u001C'
                                ch == ']' || ch == '5' -> '\u001D'
                                ch == '^' || ch == '6' -> '\u001E'
                                ch == '_' || ch == '-' || ch == '7' -> '\u001F'
                                ch == '?' || ch == '8' -> '\u007F'
                                else -> ch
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
    }
}
