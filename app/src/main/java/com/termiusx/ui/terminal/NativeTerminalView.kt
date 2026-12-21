package com.termiusx.ui.terminal

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextPaint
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
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import android.widget.OverScroller
import com.termiusx.R
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.terminal.ArrowDirection
import com.termiusx.terminal.TerminalColor
import com.termiusx.terminal.TerminalLineSnapshot
import com.termiusx.terminal.TerminalScreenSnapshot
import com.termiusx.ui.theme.TerminalColorScheme
import com.termiusx.ui.theme.TerminalFontOption
import com.termiusx.ui.theme.TerminalThemes
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Native Android Canvas + BaseInputConnection terminal view.
 *
 * Replaces Compose BasicTextField/LazyColumn workarounds with direct IME handling
 * (`BaseInputConnection(this, false)`), 60fps cell-grid Canvas rendering, native OverScroller
 * inertia, pinch-to-zoom, long-press cursor trackpad, and character-level draggable text selection.
 */
class NativeTerminalView(context: Context) : View(context) {

    data class CellPos(val row: Int, val col: Int) : Comparable<CellPos> {
        override fun compareTo(other: CellPos): Int =
            if (row != other.row) row.compareTo(other.row) else col.compareTo(other.col)
    }

    private enum class DragHandle { NONE, START, END }

    private val urlRegex = Regex("""https?://[^\s<>"'\])]+""", RegexOption.IGNORE_CASE)
    private val uiHandler = Handler(Looper.getMainLooper())

    // Callbacks wired from Compose host
    var onSendInput: (String) -> Unit = {}
    var onSendArrow: (ArrowDirection) -> Unit = {}
    var onResizePty: (cols: Int, rows: Int) -> Unit = { _, _ -> }
    var onScaleFontSize: (Float) -> Unit = {}
    var onConsumeOneShotModifiers: () -> Unit = {}
    var onDetectedUrl: (String?) -> Unit = {}
    var onTrackpadChanged: (active: Boolean, gear: Int) -> Unit = { _, _ -> }
    var onSelectionChanged: (hasSelection: Boolean, selectedText: String) -> Unit = { _, _ -> }
    var onNearBottomChanged: (Boolean) -> Unit = {}

    // Configuration state
    var colorScheme: TerminalColorScheme = TerminalThemes.byId("termius_dark")
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var fontOption: TerminalFontOption = TerminalFontOption.JETBRAINS_MONO
        set(value) {
            if (field != value) {
                field = value
                loadTypeface(value)
                recomputeMetricsAndScheduleResize()
                invalidate()
            }
        }

    var fontSizeSp: Float = 13f
        set(value) {
            val clamped = value.coerceIn(8f, 28f)
            if (abs(field - clamped) > 0.05f) {
                field = clamped
                textPaint.textSize = clamped * resources.displayMetrics.scaledDensity
                recomputeMetricsAndScheduleResize()
                invalidate()
            }
        }

    var cursorStyle: CursorStyle = CursorStyle.BLOCK
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var cursorBlink: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                cursorPhaseOn = true
                restartCursorBlink()
                invalidate()
            }
        }

    var doubleTapTabEnabled: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateDoubleTapListener()
            }
        }

    var pinchZoomEnabled: Boolean = true
    var gestureTrackpadEnabled: Boolean = true
    var ctrlActive: Boolean = false
    var altActive: Boolean = false
    var hapticEnabled: Boolean = true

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
                if (value != null) {
                    scrollToLine(value)
                }
                invalidate()
            }
        }

    var selectionModeRequested: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (value && selStart == null) {
                    selectCenterLine()
                } else if (!value) {
                    clearSelectionInternal(notify = true)
                }
            }
        }

    // Snapshot & visible lines
    private var snapshot: TerminalScreenSnapshot? = null
    private var lines: List<TerminalLineSnapshot> = emptyList()
    private var scrollbackOffset: Int = 0

    // Paints & metrics
    private var baseTypeface: Typeface = Typeface.MONOSPACE
    private var boldTypeface: Typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    private var italicTypeface: Typeface = Typeface.create(Typeface.MONOSPACE, Typeface.ITALIC)
    private var boldItalicTypeface: Typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD_ITALIC)

    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textSize = 13f * resources.displayMetrics.scaledDensity
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val scrollbarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val tempRect = RectF()

    private val padX = (7f * resources.displayMetrics.density)
    private val padY = (4f * resources.displayMetrics.density)
    private var charWidthPx: Float = 18f
    private var lineHeightPx: Float = 36f
    private var baselineOffsetPx: Float = 26f

    // Scroll state
    private val scroller = OverScroller(context)
    private var scrollYPx: Float = 0f
    private var stickToBottom: Boolean = true
    private var lastReportedNearBottom: Boolean = true
    private var lastScrollTimeMs: Long = 0L

    // Grid resize debounce
    private var lastCols: Int = 0
    private var lastRows: Int = 0
    private var hasInitializedGrid: Boolean = false
    private val resizeRunnable = Runnable {
        if (lastCols >= 24 && lastRows >= 6) {
            onResizePty(lastCols, lastRows)
        }
    }

    // Cursor blink timer
    private var cursorPhaseOn: Boolean = true
    private val blinkRunnable = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow || !cursorBlink) return
            cursorPhaseOn = !cursorPhaseOn
            invalidate()
            uiHandler.postDelayed(this, 530L)
        }
    }

    // Character selection state
    private var selStart: CellPos? = null
    private var selEnd: CellPos? = null
    private var activeHandle: DragHandle = DragHandle.NONE
    private val handleRadiusPx = 11f * resources.displayMetrics.density
    private val handleTouchRadiusPx = 28f * resources.displayMetrics.density

    // Trackpad drag state
    private var trackpadActive: Boolean = false
    private var trackpadLastX: Float = 0f
    private var trackpadLastY: Float = 0f
    private var trackpadAccX: Float = 0f
    private var trackpadAccY: Float = 0f

    // IME composing tracker for CJK / swipe / voice compatibility
    private var composingText: String = ""

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (!pinchZoomEnabled) return false
                val factor = detector.scaleFactor
                if (abs(factor - 1f) > 0.015f) {
                    val next = (fontSizeSp * factor).coerceIn(8f, 28f)
                    if (abs(next - fontSizeSp) > 0.1f) {
                        fontSizeSp = next
                        onScaleFontSize(next)
                    }
                }
                return true
            }
        }
    )

    private val gestureListener = object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean {
            if (!scroller.isFinished) {
                scroller.abortAnimation()
            }
            return true
        }

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            if (doubleTapTabEnabled) return false
            handlePrimaryTap(e.x, e.y)
            return true
        }

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            if (!doubleTapTabEnabled) return false
            handlePrimaryTap(e.x, e.y)
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (doubleTapTabEnabled && selStart == null) {
                onSendInput("\t")
                return true
            }
            return false
        }

        override fun onLongPress(e: MotionEvent) {
            if (hapticEnabled) {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            if (gestureTrackpadEnabled && !selectionModeRequested && selStart == null) {
                trackpadActive = true
                trackpadLastX = e.x
                trackpadLastY = e.y
                trackpadAccX = 0f
                trackpadAccY = 0f
                onTrackpadChanged(true, 1)
                parent?.requestDisallowInterceptTouchEvent(true)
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
            val snap = snapshot ?: return false
            if (snap.isAlternateScreen) {
                // In alternate screen (vim/less/htop/tmux), translate vertical drag into wheel or arrow scroll if mouse reporting is on
                if (snap.mouseReportingEnabled && abs(distanceY) >= lineHeightPx) {
                    val col = xToCol(e2.x) + 1
                    val row = yToScreenRow(e2.y) + 1
                    val btn = if (distanceY > 0) 65 else 64
                    if (snap.sgrMouseMode) {
                        onSendInput("\u001B[<$btn;$col;${row}M")
                    }
                }
                return true
            }
            val maxScroll = maxScrollY()
            if (maxScroll <= 0f) return false
            scrollYPx = (scrollYPx + distanceY).coerceIn(0f, maxScroll)
            stickToBottom = (maxScroll - scrollYPx) <= lineHeightPx * 2f
            lastScrollTimeMs = System.currentTimeMillis()
            reportNearBottomIfChanged()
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
            if (snap.isAlternateScreen) return false
            val maxScroll = maxScrollY().toInt()
            if (maxScroll <= 0) return false
            scroller.fling(
                0,
                scrollYPx.toInt(),
                0,
                (-velocityY).toInt(),
                0,
                0,
                0,
                maxScroll
            )
            lastScrollTimeMs = System.currentTimeMillis()
            postInvalidateOnAnimation()
            return true
        }
    }

    private val gestureDetector = GestureDetector(context, gestureListener)

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        isClickable = true
        overScrollMode = OVER_SCROLL_NEVER
        loadTypeface(fontOption)
        recomputeMetrics()
        updateDoubleTapListener()
    }

    private fun updateDoubleTapListener() {
        gestureDetector.setOnDoubleTapListener(if (doubleTapTabEnabled) gestureListener else null)
    }

    private fun loadTypeface(option: TerminalFontOption) {
        val resId = when (option) {
            TerminalFontOption.JETBRAINS_MONO -> R.font.jetbrains_mono
            TerminalFontOption.FIRA_CODE -> R.font.fira_code
            TerminalFontOption.ROBOTO_MONO -> R.font.roboto_mono
            TerminalFontOption.SOURCE_CODE_PRO -> R.font.source_code_pro
        }
        val loaded = runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.MONOSPACE
        baseTypeface = loaded
        boldTypeface = Typeface.create(loaded, Typeface.BOLD)
        italicTypeface = Typeface.create(loaded, Typeface.ITALIC)
        boldItalicTypeface = Typeface.create(loaded, Typeface.BOLD_ITALIC)
        textPaint.typeface = baseTypeface
    }

    fun updateSnapshot(newSnapshot: TerminalScreenSnapshot) {
        val prevAlt = snapshot?.isAlternateScreen
        val prevCount = lines.size
        snapshot = newSnapshot
        if (newSnapshot.isAlternateScreen) {
            lines = newSnapshot.screen
            scrollbackOffset = 0
            scrollYPx = 0f
            stickToBottom = true
        } else {
            lines = newSnapshot.scrollback + newSnapshot.screen
            scrollbackOffset = newSnapshot.scrollback.size
            val maxScroll = maxScrollY()
            if (stickToBottom || prevAlt == true) {
                scrollYPx = maxScroll
            } else {
                // Keep viewport anchored if scrollback capped
                val deltaLines = lines.size - prevCount
                if (deltaLines < 0) {
                    scrollYPx = scrollYPx.coerceIn(0f, maxScroll)
                }
            }
        }
        reportNearBottomIfChanged()
        invalidate()
    }

    fun jumpToBottom() {
        stickToBottom = true
        scrollYPx = maxScrollY()
        reportNearBottomIfChanged()
        invalidate()
    }

    fun scrollToLine(lineIndex: Int) {
        if (lines.isEmpty()) return
        val clamped = lineIndex.coerceIn(0, lines.lastIndex)
        val targetY = (clamped * lineHeightPx - height * 0.35f).coerceIn(0f, maxScrollY())
        stickToBottom = (maxScrollY() - targetY) <= lineHeightPx * 2f
        scrollYPx = targetY
        reportNearBottomIfChanged()
        invalidate()
    }

    fun selectAllText() {
        if (lines.isEmpty()) return
        val lastRow = lines.lastIndex
        val lastCol = (lines[lastRow].cells.size - 1).coerceAtLeast(0)
        selStart = CellPos(0, 0)
        selEnd = CellPos(lastRow, lastCol)
        notifySelectionChanged()
        invalidate()
    }

    fun clearSelection() {
        clearSelectionInternal(notify = true)
    }

    fun requestTerminalFocusAndKeyboard() {
        requestFocus()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(this, 0)
    }

    fun hideSoftKeyboard() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(windowToken, 0)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        restartCursorBlink()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        uiHandler.removeCallbacks(blinkRunnable)
        uiHandler.removeCallbacks(resizeRunnable)
    }

    private fun restartCursorBlink() {
        uiHandler.removeCallbacks(blinkRunnable)
        cursorPhaseOn = true
        if (cursorBlink && isAttachedToWindow) {
            uiHandler.postDelayed(blinkRunnable, 530L)
        }
    }

    private fun recomputeMetrics() {
        textPaint.typeface = baseTypeface
        charWidthPx = textPaint.measureText("M").coerceAtLeast(6f)
        val fm = textPaint.fontMetrics
        val rawHeight = fm.descent - fm.ascent + fm.leading
        lineHeightPx = ceil(rawHeight * 1.16f).coerceAtLeast(16f)
        baselineOffsetPx = -fm.ascent + (lineHeightPx - (fm.descent - fm.ascent)) * 0.5f
    }

    private fun recomputeMetricsAndScheduleResize() {
        recomputeMetrics()
        schedulePtyResizeIfChanged()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        schedulePtyResizeIfChanged()
        if (stickToBottom) {
            scrollYPx = maxScrollY()
        } else {
            scrollYPx = scrollYPx.coerceIn(0f, maxScrollY())
        }
        reportNearBottomIfChanged()
    }

    private fun schedulePtyResizeIfChanged() {
        if (width <= 0 || height <= 0) return
        val availW = (width - padX * 2f).coerceAtLeast(charWidthPx * 24f)
        val availH = (height - padY * 2f).coerceAtLeast(lineHeightPx * 6f)
        val cols = floor(availW / charWidthPx).toInt().coerceIn(24, 220)
        val rows = floor(availH / lineHeightPx).toInt().coerceIn(6, 120)
        if (cols != lastCols || rows != lastRows) {
            lastCols = cols
            lastRows = rows
            uiHandler.removeCallbacks(resizeRunnable)
            if (!hasInitializedGrid) {
                hasInitializedGrid = true
                onResizePty(cols, rows)
            } else {
                uiHandler.postDelayed(resizeRunnable, 120L)
            }
        }
    }

    private fun maxScrollY(): Float {
        if (snapshot?.isAlternateScreen == true) return 0f
        val contentHeight = lines.size * lineHeightPx + padY * 2f
        return (contentHeight - height).coerceAtLeast(0f)
    }

    private fun reportNearBottomIfChanged() {
        val near = if (snapshot?.isAlternateScreen == true) {
            true
        } else {
            (maxScrollY() - scrollYPx) <= lineHeightPx * 3f
        }
        if (near != lastReportedNearBottom) {
            lastReportedNearBottom = near
            onNearBottomChanged(near)
        }
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            val maxScroll = maxScrollY()
            scrollYPx = scroller.currY.toFloat().coerceIn(0f, maxScroll)
            stickToBottom = (maxScroll - scrollYPx) <= lineHeightPx * 2f
            lastScrollTimeMs = System.currentTimeMillis()
            reportNearBottomIfChanged()
            postInvalidateOnAnimation()
        }
    }

    // ---- Native Android InputConnection (Zero BasicTextField Hacks) ----

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_ACTION_NONE
        composingText = ""

        return object : BaseInputConnection(this, false) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val incoming = text?.toString().orEmpty()
                if (composingText.isNotEmpty()) {
                    // Replace active composing text cleanly with committed string
                    sendComposingDiff(composingText, incoming)
                    composingText = ""
                } else if (incoming.isNotEmpty()) {
                    sendImeText(incoming)
                }
                return true
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val next = text?.toString().orEmpty()
                sendComposingDiff(composingText, next)
                composingText = next
                return true
            }

            override fun finishComposingText(): Boolean {
                composingText = ""
                return true
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                composingText = ""
                val count = beforeLength.coerceIn(0, 64)
                if (count > 0) {
                    onSendInput("\u007F".repeat(count))
                } else if (beforeLength == 0 && afterLength == 0) {
                    onSendInput("\u007F")
                }
                return true
            }

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                return deleteSurroundingText(beforeLength, afterLength)
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    composingText = ""
                    return handleKeyDown(event.keyCode, event)
                }
                return super.sendKeyEvent(event)
            }

            override fun performEditorAction(editorAction: Int): Boolean {
                composingText = ""
                onSendInput("\r")
                return true
            }
        }
    }

    private fun sendComposingDiff(previous: String, next: String) {
        var common = 0
        val limit = min(previous.length, next.length)
        while (common < limit && previous[common] == next[common]) {
            common++
        }
        val deletes = previous.length - common
        if (deletes > 0) {
            onSendInput("\u007F".repeat(deletes))
        }
        val added = next.substring(common)
        if (added.isNotEmpty()) {
            sendImeText(added)
        }
    }

    private fun sendImeText(raw: String) {
        val normalized = raw.replace("\r\n", "\r").replace("\n", "\r")
        if (normalized.isEmpty()) return
        val transformed = applyModifiers(normalized, ctrlActive, altActive)
        onSendInput(transformed)
        if (ctrlActive || altActive) {
            onConsumeOneShotModifiers()
        }
        resetCursorSolid()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (handleKeyDown(keyCode, event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyMultiple(keyCode: Int, repeatCount: Int, event: KeyEvent): Boolean {
        val chars = event.characters
        if (!chars.isNullOrEmpty()) {
            sendImeText(chars)
            return true
        }
        return super.onKeyMultiple(keyCode, repeatCount, event)
    }

    private fun handleKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // Ignore pure modifier presses & volume keys (volume handled by Activity)
        when (keyCode) {
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT,
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT,
            KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT,
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_BACK -> return false
        }

        val ctrl = event.isCtrlPressed || ctrlActive
        val alt = event.isAltPressed || altActive
        val appCursor = snapshot?.applicationCursorKeys == true

        // Modified arrows
        if (ctrl || alt) {
            val arrowCode = when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> "A"
                KeyEvent.KEYCODE_DPAD_DOWN -> "B"
                KeyEvent.KEYCODE_DPAD_RIGHT -> "C"
                KeyEvent.KEYCODE_DPAD_LEFT -> "D"
                else -> null
            }
            if (arrowCode != null) {
                val mod = 1 + (if (alt) 2 else 0) + (if (ctrl) 4 else 0)
                onSendInput("\u001B[1;$mod$arrowCode")
                if (ctrlActive || altActive) onConsumeOneShotModifiers()
                resetCursorSolid()
                return true
            }
        }

        val arrowPrefix = if (appCursor) "\u001BO" else "\u001B["
        val special = when (keyCode) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "\r"
            KeyEvent.KEYCODE_DEL -> "\u007F"
            KeyEvent.KEYCODE_FORWARD_DEL -> "\u001B[3~"
            KeyEvent.KEYCODE_TAB -> if (event.isShiftPressed) "\u001B[Z" else "\t"
            KeyEvent.KEYCODE_ESCAPE -> "\u001B"
            KeyEvent.KEYCODE_DPAD_UP -> "${arrowPrefix}A"
            KeyEvent.KEYCODE_DPAD_DOWN -> "${arrowPrefix}B"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "${arrowPrefix}C"
            KeyEvent.KEYCODE_DPAD_LEFT -> "${arrowPrefix}D"
            KeyEvent.KEYCODE_MOVE_HOME -> "\u001B[H"
            KeyEvent.KEYCODE_MOVE_END -> "\u001B[F"
            KeyEvent.KEYCODE_PAGE_UP -> "\u001B[5~"
            KeyEvent.KEYCODE_PAGE_DOWN -> "\u001B[6~"
            KeyEvent.KEYCODE_INSERT -> "\u001B[2~"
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
            val out = if (alt && !special.startsWith("\u001B")) "\u001B$special" else special
            onSendInput(out)
            if (ctrlActive || altActive) onConsumeOneShotModifiers()
            resetCursorSolid()
            return true
        }

        // Ctrl+Space -> NUL
        if (ctrl && keyCode == KeyEvent.KEYCODE_SPACE) {
            onSendInput("\u0000")
            if (ctrlActive || altActive) onConsumeOneShotModifiers()
            resetCursorSolid()
            return true
        }

        val unicode = event.getUnicodeChar(event.metaState and (KeyEvent.META_CTRL_MASK or KeyEvent.META_ALT_MASK).inv())
        if (unicode != 0 && (unicode and KeyEvent.KEYCODE_UNKNOWN) == 0) {
            val ch = unicode.toChar().toString()
            val transformed = applyModifiers(ch, ctrl, alt)
            onSendInput(transformed)
            if (ctrlActive || altActive) onConsumeOneShotModifiers()
            resetCursorSolid()
            return true
        }
        return false
    }

    private fun resetCursorSolid() {
        cursorPhaseOn = true
        if (cursorBlink && isAttachedToWindow) {
            uiHandler.removeCallbacks(blinkRunnable)
            uiHandler.postDelayed(blinkRunnable, 530L)
        }
        invalidate()
    }

    // ---- Touch Handling (Scroll, Pinch, Trackpad, Selection Handles) ----

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // 1. Active Trackpad drag after long press
        if (trackpadActive) {
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - trackpadLastX
                    val dy = event.y - trackpadLastY
                    trackpadLastX = event.x
                    trackpadLastY = event.y
                    val speed = max(abs(dx), abs(dy))
                    val gear = when {
                        speed > 26f -> 3
                        speed > 12f -> 2
                        else -> 1
                    }
                    onTrackpadChanged(true, gear)
                    val threshold = when (gear) {
                        3 -> 14f
                        2 -> 20f
                        else -> 28f
                    }
                    trackpadAccX += dx
                    trackpadAccY += dy
                    while (abs(trackpadAccX) >= threshold) {
                        if (trackpadAccX > 0) {
                            onSendArrow(ArrowDirection.RIGHT)
                            trackpadAccX -= threshold
                        } else {
                            onSendArrow(ArrowDirection.LEFT)
                            trackpadAccX += threshold
                        }
                    }
                    while (abs(trackpadAccY) >= threshold) {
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
                    trackpadActive = false
                    onTrackpadChanged(false, 1)
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return true
                }
            }
        }

        // 2. Active Selection Handle drag
        if (selStart != null && selEnd != null) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val hit = hitTestHandle(event.x, event.y)
                    if (hit != DragHandle.NONE) {
                        activeHandle = hit
                        parent?.requestDisallowInterceptTouchEvent(true)
                        return true
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (activeHandle != DragHandle.NONE) {
                        val pos = pointToCell(event.x, event.y - handleRadiusPx * 1.4f)
                        if (pos != null) {
                            if (activeHandle == DragHandle.START) {
                                selStart = pos
                            } else {
                                selEnd = pos
                            }
                            normalizeSelectionHandles()
                            notifySelectionChanged()
                            invalidate()
                        }
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (activeHandle != DragHandle.NONE) {
                        activeHandle = DragHandle.NONE
                        parent?.requestDisallowInterceptTouchEvent(false)
                        return true
                    }
                }
            }
        }

        // 3. Pinch-zoom & GestureDetector
        scaleDetector.onTouchEvent(event)
        if (!scaleDetector.isInProgress) {
            gestureDetector.onTouchEvent(event)
        }
        return true
    }

    private fun handlePrimaryTap(x: Float, y: Float) {
        if (selStart != null) {
            if (selectionModeRequested) {
                selectWordAt(x, y)
            } else {
                clearSelectionInternal(notify = true)
            }
            return
        }

        val snap = snapshot
        if (snap != null && snap.mouseReportingEnabled) {
            val col = (xToCol(x) + 1).coerceIn(1, snap.cols)
            val row = (yToScreenRow(y) + 1).coerceIn(1, snap.rows)
            if (snap.sgrMouseMode) {
                onSendInput("\u001B[<0;$col;${row}M\u001B[<0;$col;${row}m")
            } else if (col <= 223 && row <= 223) {
                val press = byteArrayOf(0x1B, '['.code.toByte(), 'M'.code.toByte(), 32, (col + 32).toByte(), (row + 32).toByte())
                val rel = byteArrayOf(0x1B, '['.code.toByte(), 'M'.code.toByte(), 35, (col + 32).toByte(), (row + 32).toByte())
                onSendInput(String(press, Charsets.ISO_8859_1) + String(rel, Charsets.ISO_8859_1))
            }
            return
        }

        // URL detection on tapped row
        val tappedRow = yToAbsoluteRow(y)
        val rowText = lines.getOrNull(tappedRow)?.plainText().orEmpty()
        onDetectedUrl(urlRegex.find(rowText)?.value)

        requestTerminalFocusAndKeyboard()
    }

    // ---- Character-Level Text Selection Helpers ----

    private fun selectCenterLine() {
        if (lines.isEmpty()) return
        val firstVis = floor((scrollYPx - padY).coerceAtLeast(0f) / lineHeightPx).toInt().coerceIn(0, lines.lastIndex)
        val mid = (firstVis + (lastRows / 3)).coerceIn(0, lines.lastIndex)
        val nonBlankRow = (mid downTo firstVis).firstOrNull { lines[it].plainText().isNotBlank() } ?: mid
        val text = lines[nonBlankRow].plainText().trimEnd()
        val endCol = (text.length - 1).coerceAtLeast(0)
        selStart = CellPos(nonBlankRow, 0)
        selEnd = CellPos(nonBlankRow, endCol)
        notifySelectionChanged()
        invalidate()
    }

    private fun selectWordAt(x: Float, y: Float) {
        val pos = pointToCell(x, y) ?: return
        val line = lines.getOrNull(pos.row) ?: return
        val cells = line.cells
        if (cells.isEmpty()) return
        val cIdx = pos.col.coerceIn(0, cells.lastIndex)
        fun isWordChar(idx: Int): Boolean {
            val ch = cells[idx].text.firstOrNull() ?: return false
            return !ch.isWhitespace()
        }
        var startCol = cIdx
        var endCol = cIdx
        if (isWordChar(cIdx)) {
            while (startCol > 0 && isWordChar(startCol - 1)) startCol--
            while (endCol < cells.lastIndex && isWordChar(endCol + 1)) endCol++
        } else {
            val trimmedLen = line.plainText().trimEnd().length
            startCol = 0
            endCol = (trimmedLen - 1).coerceAtLeast(0)
        }
        selStart = CellPos(pos.row, startCol)
        selEnd = CellPos(pos.row, endCol)
        notifySelectionChanged()
        invalidate()
    }

    private fun normalizeSelectionHandles() {
        val s = selStart ?: return
        val e = selEnd ?: return
        if (s > e) {
            selStart = e
            selEnd = s
            activeHandle = if (activeHandle == DragHandle.START) DragHandle.END else DragHandle.START
        }
    }

    private fun clearSelectionInternal(notify: Boolean) {
        if (selStart != null || selEnd != null) {
            selStart = null
            selEnd = null
            activeHandle = DragHandle.NONE
            if (notify) onSelectionChanged(false, "")
            invalidate()
        }
    }

    private fun notifySelectionChanged() {
        val txt = extractSelectedText()
        onSelectionChanged(selStart != null && selEnd != null, txt)
    }

    fun extractSelectedText(): String {
        val s = selStart ?: return ""
        val e = selEnd ?: return ""
        val start = minOf(s, e)
        val end = maxOf(s, e)
        if (lines.isEmpty()) return ""
        val r0 = start.row.coerceIn(0, lines.lastIndex)
        val r1 = end.row.coerceIn(0, lines.lastIndex)
        return buildString {
            for (r in r0..r1) {
                val cells = lines[r].cells
                if (cells.isEmpty()) {
                    if (r < r1) append('\n')
                    continue
                }
                val cStart = if (r == r0) start.col.coerceIn(0, cells.lastIndex) else 0
                val cEnd = if (r == r1) end.col.coerceIn(0, cells.lastIndex) else cells.lastIndex
                val rowStr = buildString {
                    for (c in cStart..cEnd) {
                        val cell = cells[c]
                        if (cell.width > 0) append(cell.text)
                    }
                }
                append(if (r < r1) rowStr.trimEnd() else rowStr.trimEnd())
                if (r < r1) append('\n')
            }
        }
    }

    private fun handleCenter(pos: CellPos, isStart: Boolean): Pair<Float, Float> {
        val x = padX + (if (isStart) pos.col else pos.col + 1) * charWidthPx
        val y = padY + (pos.row + 1) * lineHeightPx - scrollYPx + handleRadiusPx * 0.9f
        return x to y
    }

    private fun hitTestHandle(x: Float, y: Float): DragHandle {
        val s = selStart ?: return DragHandle.NONE
        val e = selEnd ?: return DragHandle.NONE
        val (sx, sy) = handleCenter(s, isStart = true)
        val (ex, ey) = handleCenter(e, isStart = false)
        val ds = hypot((x - sx).toDouble(), (y - sy).toDouble()).toFloat()
        val de = hypot((x - ex).toDouble(), (y - ey).toDouble()).toFloat()
        return when {
            ds <= handleTouchRadiusPx && ds <= de -> DragHandle.START
            de <= handleTouchRadiusPx -> DragHandle.END
            else -> DragHandle.NONE
        }
    }

    private fun xToCol(x: Float): Int =
        floor((x - padX) / charWidthPx).toInt().coerceAtLeast(0)

    private fun yToScreenRow(y: Float): Int =
        floor((y - padY) / lineHeightPx).toInt().coerceAtLeast(0)

    private fun yToAbsoluteRow(y: Float): Int =
        floor((y + scrollYPx - padY) / lineHeightPx).toInt().coerceAtLeast(0)

    private fun pointToCell(x: Float, y: Float): CellPos? {
        if (lines.isEmpty()) return null
        val row = yToAbsoluteRow(y).coerceIn(0, lines.lastIndex)
        val maxCol = (lines[row].cells.size - 1).coerceAtLeast(0)
        val col = xToCol(x).coerceIn(0, maxCol)
        return CellPos(row, col)
    }

    // ---- 60fps Direct Canvas Rendering ----

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scheme = colorScheme
        val bgArgb = scheme.background.toArgb()
        canvas.drawColor(bgArgb)

        val snap = snapshot ?: return
        if (lines.isEmpty()) return

        val firstRow = floor((scrollYPx - padY) / lineHeightPx).toInt().coerceIn(0, lines.lastIndex)
        val lastRow = ceil((scrollYPx + height - padY) / lineHeightPx).toInt().coerceIn(firstRow, lines.lastIndex)

        val cursorArgb = scheme.cursor.toArgb()
        val selBgArgb = scheme.cursor.copy(alpha = 0.30f).toArgb()
        val queryLower = searchQuery.lowercase()
        val hasQuery = queryLower.isNotBlank()

        val normStart = if (selStart != null && selEnd != null) minOf(selStart!!, selEnd!!) else null
        val normEnd = if (selStart != null && selEnd != null) maxOf(selStart!!, selEnd!!) else null

        for (rowIdx in firstRow..lastRow) {
            val line = lines[rowIdx]
            val topY = padY + rowIdx * lineHeightPx - scrollYPx
            val bottomY = topY + lineHeightPx
            val baselineY = topY + baselineOffsetPx
            val cells = line.cells

            // 1. Cell backgrounds & batched styled text runs
            var col = 0
            while (col < cells.size) {
                val cell = cells[col]
                if (cell.width == 0) {
                    col++
                    continue
                }
                val style = cell.style
                val runStart = col
                val sb = StringBuilder()
                var runCellCount = 0
                while (col < cells.size) {
                    val c = cells[col]
                    if (c.width == 0) {
                        col++
                        continue
                    }
                    if (c.style != style) break
                    sb.append(c.text)
                    runCellCount += c.width
                    col++
                }

                val rawFg = style.fg.resolve(scheme, isForeground = true, boldBright = style.bold)
                val rawBg = style.bg.resolve(scheme, isForeground = false)
                val fgColor = if (style.inverse) rawBg else if (style.dim) rawFg.copy(alpha = 0.65f) else rawFg
                val hasBg = style.inverse || style.bg != TerminalColor.DefaultBg
                val bgColor = if (style.inverse) rawFg else rawBg

                val xStart = padX + runStart * charWidthPx
                val xEnd = padX + (runStart + runCellCount) * charWidthPx

                if (hasBg) {
                    bgPaint.color = bgColor.toArgb()
                    canvas.drawRect(xStart, topY, xEnd, bottomY, bgPaint)
                }

                val text = sb.toString()
                if (text.any { it != ' ' } || style.underline || style.strikethrough) {
                    textPaint.color = fgColor.toArgb()
                    textPaint.typeface = when {
                        style.bold && style.italic -> boldItalicTypeface
                        style.bold -> boldTypeface
                        style.italic -> italicTypeface
                        else -> baseTypeface
                    }
                    textPaint.isUnderlineText = style.underline
                    textPaint.isStrikeThruText = style.strikethrough
                    canvas.drawText(text, xStart, baselineY, textPaint)
                }
            }

            // 2. Search highlight overlay
            if (hasQuery) {
                val plain = line.plainText()
                val hay = plain.lowercase()
                var idx = 0
                val isFocused = focusedMatchLine == rowIdx
                while (idx < hay.length) {
                    val found = hay.indexOf(queryLower, idx)
                    if (found < 0) break
                    val x0 = padX + found * charWidthPx
                    val x1 = padX + (found + queryLower.length) * charWidthPx
                    bgPaint.color = if (isFocused) 0xFFFFB300.toInt() else 0x88FFB300.toInt()
                    canvas.drawRect(x0, topY, x1, bottomY, bgPaint)
                    textPaint.color = 0xFF0A0F14.toInt()
                    textPaint.typeface = boldTypeface
                    textPaint.isUnderlineText = false
                    textPaint.isStrikeThruText = false
                    canvas.drawText(
                        plain.substring(found, min(found + queryLower.length, plain.length)),
                        x0,
                        baselineY,
                        textPaint
                    )
                    idx = found + queryLower.length
                }
            }

            // 3. Character selection overlay
            if (normStart != null && normEnd != null && rowIdx in normStart.row..normEnd.row) {
                val c0 = if (rowIdx == normStart.row) normStart.col else 0
                val c1 = if (rowIdx == normEnd.row) normEnd.col else (cells.size - 1).coerceAtLeast(0)
                val x0 = padX + c0 * charWidthPx
                val x1 = padX + (c1 + 1) * charWidthPx
                bgPaint.color = selBgArgb
                canvas.drawRect(x0, topY, x1, bottomY, bgPaint)
            }

            // 4. Cursor
            val screenRowIdx = rowIdx - scrollbackOffset
            if (normStart == null && snap.cursorVisible && screenRowIdx == snap.cursorRow) {
                val cx = padX + snap.cursorCol * charWidthPx
                val alphaFactor = if (!cursorBlink || cursorPhaseOn) 1f else 0.15f
                when (cursorStyle) {
                    CursorStyle.BLOCK -> {
                        cursorPaint.color = scheme.cursor.copy(alpha = 0.58f * alphaFactor).toArgb()
                        canvas.drawRect(cx, topY, cx + charWidthPx, bottomY, cursorPaint)
                    }
                    CursorStyle.UNDERLINE -> {
                        cursorPaint.color = scheme.cursor.copy(alpha = alphaFactor).toArgb()
                        val h = 2.5f * resources.displayMetrics.density
                        canvas.drawRect(cx, bottomY - h, cx + charWidthPx, bottomY, cursorPaint)
                    }
                    CursorStyle.BAR -> {
                        cursorPaint.color = scheme.cursor.copy(alpha = alphaFactor).toArgb()
                        val w = 2.2f * resources.displayMetrics.density
                        canvas.drawRect(cx, topY, cx + w, bottomY, cursorPaint)
                    }
                }
            }
        }

        // 5. Draggable teardrop selection handles
        if (normStart != null && normEnd != null) {
            handlePaint.color = cursorArgb
            val (sx, sy) = handleCenter(normStart, isStart = true)
            val (ex, ey) = handleCenter(normEnd, isStart = false)
            canvas.drawCircle(sx, sy, handleRadiusPx, handlePaint)
            canvas.drawRect(sx - 1.5f, sy - handleRadiusPx - lineHeightPx, sx + 1.5f, sy, handlePaint)
            canvas.drawCircle(ex, ey, handleRadiusPx, handlePaint)
            canvas.drawRect(ex - 1.5f, ey - handleRadiusPx - lineHeightPx, ex + 1.5f, ey, handlePaint)
        }

        // 6. Subtle native scrollbar thumb when scrolling through scrollback
        val maxScroll = maxScrollY()
        if (maxScroll > lineHeightPx && (System.currentTimeMillis() - lastScrollTimeMs) < 1200L) {
            val contentH = lines.size * lineHeightPx + padY * 2f
            val thumbH = max((height * (height / contentH)), 32f * resources.displayMetrics.density)
            val ratio = (scrollYPx / maxScroll).coerceIn(0f, 1f)
            val thumbTop = ratio * (height - thumbH)
            val thumbW = 3.5f * resources.displayMetrics.density
            val margin = 3f * resources.displayMetrics.density
            scrollbarPaint.color = scheme.foreground.copy(alpha = 0.35f).toArgb()
            tempRect.set(width - thumbW - margin, thumbTop, width - margin, thumbTop + thumbH)
            canvas.drawRoundRect(tempRect, thumbW, thumbW, scrollbarPaint)
            postInvalidateDelayed(120L)
        }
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
}
