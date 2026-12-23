package com.termiusx.terminal

import android.util.Base64
import androidx.compose.ui.graphics.Color
import com.termiusx.ui.theme.TerminalColorScheme
import com.termiusx.ui.theme.TerminalThemes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction

private data class SavedCursorState(
    val row: Int = 0,
    val col: Int = 0,
    val style: CellStyle = CellStyle(),
    val originMode: Boolean = false,
    val autoWrapMode: Boolean = true,
    val charsetG0: Char = 'B',
    val charsetG1: Char = 'B',
    val useG1: Boolean = false
)

class TerminalEmulator(
    initialCols: Int = 80,
    initialRows: Int = 24,
    private val maxScrollback: Int = 4000,
    private val onBell: () -> Unit = {},
    private val onTitleChange: (String) -> Unit = {},
    private val onCwdChange: (String) -> Unit = {},
    private val onTranscriptLine: (String) -> Unit = {},
    private val onDeviceResponse: (ByteArray) -> Unit = {},
    private val onClipboardCopy: (String) -> Unit = {}
) {
    private var cols = initialCols.coerceIn(20, 240)
    private var rows = initialRows.coerceIn(8, 120)
    private var mainBuffer = createGrid(rows, cols)
    private var altBuffer = createGrid(rows, cols)
    private var mainWrapped = BooleanArray(rows)
    private var altWrapped = BooleanArray(rows)
    private var useAltBuffer = false

    private val scrollbackLines = ArrayDeque<TerminalLineSnapshot>()
    private var cachedScrollbackList: List<TerminalLineSnapshot> = emptyList()
    private var scrollbackDirty = false
    private var nextLineId = 1L

    private var cursorRow = 0
    private var cursorCol = 0
    private var savedMainCursor = SavedCursorState()
    private var savedAltCursor = SavedCursorState()
    private var altBufferEntryCursor = SavedCursorState()
    private var cursorVisible = true
    private var cursorShapeOverride: TerminalCursorShape? = null
    private var cursorBlinkOverride: Boolean? = null
    private var pendingWrap = false

    // Vertical & optional horizontal (DECLRMM ?69) scroll margins
    private var scrollTop = 0
    private var scrollBottom = rows - 1
    private var leftRightMarginMode = false
    private var scrollLeft = 0
    private var scrollRight = cols - 1

    private var currentStyle = CellStyle()
    private var title = ""
    private val titleStack = ArrayDeque<String>()
    private var currentWorkingDir: String? = null
    private var revision = 0L

    // Active color scheme reference & dynamic OSC 4 palette overrides
    @Volatile
    private var activeScheme: TerminalColorScheme = TerminalThemes.TermiusDark
    private val paletteOverrides = HashMap<Int, Color>()
    private var cellWidthPxHint: Int = 16
    private var cellHeightPxHint: Int = 32

    // Last printed glyph for CSI b (REP) and ZWJ emoji continuation
    private var lastPrintedGlyph: String = " "
    private var lastPrintedWidth: Int = 1
    private var pendingZwj = false
    private var pendingRegionalIndicator = false

    // Character sets (G0/G1 for DEC Special Graphics box drawing)
    private var charsetG0: Char = 'B'
    private var charsetG1: Char = 'B'
    private var useG1: Boolean = false
    private var pendingCharsetTarget: Int = 0

    // Tab stops
    private var tabStops = defaultTabStops(cols)

    // ANSI / DEC modes
    private var insertMode = false              // CSI 4 h/l (IRM)
    private var newLineMode = false             // CSI 20 h/l (LNM)
    private var reverseVideo = false            // DEC ?5 (DECSCNM)
    private var originMode = false              // DEC ?6 (DECOM)
    private var autoWrapMode = true             // DEC ?7 (DECAWM)
    private var reverseWrapMode = false         // DEC ?45
    private var bracketedPasteMode = false      // DEC ?2004
    private var applicationCursorKeys = false   // DEC ?1 (DECCKM)
    private var applicationKeypadMode = false   // ESC = / ESC >
    private var mouseReportingMode = 0          // DEC ?1000 / ?1002 / ?1003
    private var sgrMouseMode = false            // DEC ?1006
    private var focusReportingEnabled = false   // DEC ?1004
    private var alternateScrollMode = true      // DEC ?1007 (Ghostty/Termius default ON)
    private var synchronizedOutputMode = false  // DEC ?2026
    private var syncOutputStartedNanos = 0L

    // Burst output frame coalescing (~60-120fps)
    private var lastEmitNanos = 0L
    @Volatile
    private var hasPendingChanges = false

    private enum class ParserState {
        GROUND, ESCAPE, CSI, OSC, OSC_ESC, CHARSET, DEC_HASH, DCS_OR_STR, DCS_ESC
    }

    private var parserState = ParserState.GROUND
    private val csiBuffer = StringBuilder()
    private val oscBuffer = StringBuilder()

    private val utf8Decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE)
        .onUnmappableCharacter(CodingErrorAction.REPLACE)
    private var leftoverBytes = ByteArray(0)
    private var pendingHighSurrogate: Char? = null

    private val _snapshot = MutableStateFlow(buildSnapshot())
    val snapshot: StateFlow<TerminalScreenSnapshot> = _snapshot.asStateFlow()

    fun isBracketedPasteEnabled(): Boolean = bracketedPasteMode
    fun isApplicationCursorKeys(): Boolean = applicationCursorKeys
    fun isApplicationKeypadMode(): Boolean = applicationKeypadMode
    fun isMouseReportingEnabled(): Boolean = mouseReportingMode != 0
    fun getMouseReportingMode(): Int = mouseReportingMode
    fun isSgrMouseMode(): Boolean = sgrMouseMode
    fun isFocusReportingEnabled(): Boolean = focusReportingEnabled
    fun isAlternateScrollEnabled(): Boolean = alternateScrollMode

    fun updateDisplayMetrics(scheme: TerminalColorScheme, cellW: Int = cellWidthPxHint, cellH: Int = cellHeightPxHint) {
        activeScheme = scheme
        if (cellW > 0) cellWidthPxHint = cellW
        if (cellH > 0) cellHeightPxHint = cellH
    }

    private fun activeGrid(): Array<Array<TerminalCell>> = if (useAltBuffer) altBuffer else mainBuffer
    private fun activeWrapped(): BooleanArray = if (useAltBuffer) altWrapped else mainWrapped
    private fun effectiveLeft(): Int = if (leftRightMarginMode) scrollLeft else 0
    private fun effectiveRight(): Int = if (leftRightMarginMode) scrollRight else (cols - 1)

    private fun createGrid(r: Int, c: Int): Array<Array<TerminalCell>> =
        Array(r) { Array(c) { TerminalCell() } }

    private fun defaultTabStops(width: Int): BooleanArray =
        BooleanArray(width) { idx -> idx > 0 && idx % 8 == 0 }

    private fun bceBlankCell(): TerminalCell = TerminalCell(
        text = " ",
        style = currentStyle.copy(
            inverse = false,
            underline = false,
            underlineStyle = UnderlineStyle.NONE,
            strikethrough = false,
            overline = false,
            hyperlink = null
        )
    )

    @Synchronized
    fun resize(newCols: Int, newRows: Int) {
        val targetCols = newCols.coerceIn(20, 240)
        val targetRows = newRows.coerceIn(8, 120)
        if (targetCols == cols && targetRows == rows) return

        if (targetCols != cols && !useAltBuffer) {
            reflowMainBufferAndScrollback(targetCols, targetRows)
        } else {
            resizeHeightOnly(targetCols, targetRows)
        }

        altBuffer = resizeGridSimple(altBuffer, targetRows, targetCols, 0)
        altWrapped = BooleanArray(targetRows)

        val newTabs = defaultTabStops(targetCols)
        for (i in 0 until minOf(tabStops.size, targetCols)) {
            newTabs[i] = tabStops[i]
        }
        tabStops = newTabs

        cols = targetCols
        rows = targetRows
        scrollTop = 0
        scrollBottom = rows - 1
        scrollLeft = 0
        scrollRight = cols - 1
        leftRightMarginMode = false
        cursorRow = cursorRow.coerceIn(0, rows - 1)
        cursorCol = cursorCol.coerceIn(0, cols - 1)
        pendingWrap = false
        emitSnapshot(force = true)
    }

    /**
     * Ghostty / Termius-style logical-line soft-wrap reflow when viewport width changes.
     * Unwraps soft-wrapped rows, re-wraps them to `targetCols`, and tracks the exact cursor offset.
     */
    private fun reflowMainBufferAndScrollback(targetCols: Int, targetRows: Int) {
        data class RawRow(val cells: List<TerminalCell>, val wrapped: Boolean, val hasCursor: Boolean, val cCol: Int)

        val combined = ArrayList<RawRow>(scrollbackLines.size + rows)
        scrollbackLines.forEach { line ->
            combined.add(RawRow(line.cells, line.isWrapped, hasCursor = false, cCol = -1))
        }
        // Include screen rows up to the last non-empty row or cursorRow (whichever is lower)
        var lastUsedRow = cursorRow
        for (r in (rows - 1) downTo (cursorRow + 1)) {
            val nonBlank = mainBuffer[r].any { it.text != " " || it.style.bg != TerminalColor.DefaultBg }
            if (nonBlank) {
                lastUsedRow = r
                break
            }
        }
        for (r in 0..lastUsedRow) {
            combined.add(
                RawRow(
                    cells = mainBuffer[r].toList(),
                    wrapped = mainWrapped.getOrElse(r) { false },
                    hasCursor = (r == cursorRow),
                    cCol = if (r == cursorRow) cursorCol else -1
                )
            )
        }

        val reflowed = ArrayList<Pair<Array<TerminalCell>, Boolean>>(combined.size)
        var newCursorAbsRow = 0
        var newCursorCol = cursorCol.coerceIn(0, targetCols - 1)

        var idx = 0
        while (idx < combined.size) {
            // Collect one full logical line spanning consecutive soft-wrapped rows
            val logicalCells = ArrayList<TerminalCell>()
            var cursorCellOffset = -1

            while (true) {
                val r = combined[idx]
                val rowLen = if (r.wrapped) {
                    r.cells.size
                } else {
                    trimTrailingDefaultSpaces(r.cells, if (r.hasCursor) r.cCol else -1)
                }
                if (r.hasCursor) {
                    cursorCellOffset = logicalCells.size + r.cCol.coerceAtLeast(0)
                }
                for (c in 0 until rowLen) {
                    logicalCells.add(r.cells[c])
                }
                val cont = r.wrapped && (idx + 1 < combined.size)
                idx++
                if (!cont) break
            }

            if (logicalCells.isEmpty()) {
                if (cursorCellOffset >= 0) {
                    newCursorAbsRow = reflowed.size
                    newCursorCol = cursorCellOffset.coerceIn(0, targetCols - 1)
                }
                reflowed.add(Array(targetCols) { TerminalCell() } to false)
                continue
            }

            // Re-wrap logicalCells into rows of width `targetCols`
            var rowCells = Array(targetCols) { TerminalCell() }
            var colOut = 0
            var cellIdx = 0
            while (cellIdx < logicalCells.size) {
                val cell = logicalCells[cellIdx]
                if (cell.width == 0) {
                    // Trailing continuation cell of wide char handled with its lead cell
                    cellIdx++
                    continue
                }
                val w = cell.width.coerceIn(1, 2)
                if (colOut + w > targetCols && colOut > 0) {
                    reflowed.add(rowCells to true)
                    rowCells = Array(targetCols) { TerminalCell() }
                    colOut = 0
                }
                if (cellIdx == cursorCellOffset) {
                    newCursorAbsRow = reflowed.size
                    newCursorCol = colOut.coerceIn(0, targetCols - 1)
                }
                if (colOut < targetCols) {
                    rowCells[colOut] = cell
                    if (w == 2 && colOut + 1 < targetCols) {
                        rowCells[colOut + 1] = TerminalCell("", cell.style, width = 0)
                    }
                }
                colOut += w
                cellIdx += if (w == 2 && cellIdx + 1 < logicalCells.size && logicalCells[cellIdx + 1].width == 0) 2 else 1
            }

            if (cursorCellOffset >= logicalCells.size) {
                if (colOut >= targetCols) {
                    reflowed.add(rowCells to true)
                    rowCells = Array(targetCols) { TerminalCell() }
                    colOut = 0
                }
                newCursorAbsRow = reflowed.size
                newCursorCol = colOut.coerceIn(0, targetCols - 1)
            }
            reflowed.add(rowCells to false)
        }

        // Split reflowed lines back into scrollback + targetRows visible screen
        scrollbackLines.clear()
        val nextMain = createGrid(targetRows, targetCols)
        val nextWrapped = BooleanArray(targetRows)

        val screenStart = (reflowed.size - targetRows).coerceAtLeast(0)
        for (i in 0 until screenStart) {
            val (cells, wrap) = reflowed[i]
            pushScrollback(TerminalLineSnapshot(nextLineId++, cells.toList(), isWrapped = wrap))
        }
        val screenCount = (reflowed.size - screenStart).coerceAtMost(targetRows)
        for (r in 0 until screenCount) {
            val (cells, wrap) = reflowed[screenStart + r]
            nextMain[r] = cells
            nextWrapped[r] = wrap
        }

        mainBuffer = nextMain
        mainWrapped = nextWrapped
        scrollbackDirty = true
        cursorRow = (newCursorAbsRow - screenStart).coerceIn(0, targetRows - 1)
        cursorCol = newCursorCol.coerceIn(0, targetCols - 1)
    }

    private fun trimTrailingDefaultSpaces(cells: List<TerminalCell>, keepUpToCol: Int): Int {
        var last = cells.size - 1
        while (last >= 0 && last > keepUpToCol) {
            val c = cells[last]
            if (c.text == " " && c.width == 1 && c.style.bg == TerminalColor.DefaultBg && !c.style.inverse) {
                last--
            } else {
                break
            }
        }
        return last + 1
    }

    private fun resizeHeightOnly(targetCols: Int, targetRows: Int) {
        var shiftUp = 0
        var pulledDown = 0

        if (!useAltBuffer) {
            if (targetRows < rows && cursorRow >= targetRows) {
                shiftUp = cursorRow - targetRows + 1
                for (r in 0 until shiftUp) {
                    pushScrollback(
                        TerminalLineSnapshot(nextLineId++, mainBuffer[r].toList(), isWrapped = mainWrapped.getOrElse(r) { false })
                    )
                }
            } else if (targetRows > rows && scrollbackLines.isNotEmpty()) {
                val pullCount = minOf(targetRows - rows, scrollbackLines.size)
                if (pullCount > 0) {
                    val pulled = ArrayList<TerminalLineSnapshot>(pullCount)
                    repeat(pullCount) { pulled.add(scrollbackLines.removeLast()) }
                    scrollbackDirty = true
                    pulled.reverse()

                    val nextMain = createGrid(targetRows, targetCols)
                    val nextWrap = BooleanArray(targetRows)
                    for (i in 0 until pullCount) {
                        copyRowInto(pulled[i].cells, nextMain[i], targetCols)
                        nextWrap[i] = pulled[i].isWrapped
                    }
                    val copyOldRows = minOf(rows, targetRows - pullCount)
                    for (r in 0 until copyOldRows) {
                        copyRowArrayInto(mainBuffer[r], nextMain[pullCount + r], targetCols)
                        nextWrap[pullCount + r] = mainWrapped.getOrElse(r) { false }
                    }
                    mainBuffer = nextMain
                    mainWrapped = nextWrap
                    pulledDown = pullCount
                }
            }
        }

        if (pulledDown == 0) {
            val oldWrap = mainWrapped
            mainBuffer = resizeGridSimple(mainBuffer, targetRows, targetCols, shiftUp)
            val nextWrap = BooleanArray(targetRows)
            val avail = (oldWrap.size - shiftUp).coerceAtLeast(0)
            for (r in 0 until minOf(avail, targetRows)) {
                nextWrap[r] = oldWrap[r + shiftUp]
            }
            mainWrapped = nextWrap
        }

        cursorRow = (cursorRow - shiftUp + pulledDown).coerceIn(0, targetRows - 1)
    }

    private fun copyRowInto(src: List<TerminalCell>, dst: Array<TerminalCell>, newCols: Int) {
        val limit = minOf(src.size, newCols)
        for (c in 0 until limit) dst[c] = src[c]
        if (limit > 0 && dst[limit - 1].width == 2) {
            dst[limit - 1] = TerminalCell(" ", dst[limit - 1].style)
        }
    }

    private fun copyRowArrayInto(src: Array<TerminalCell>, dst: Array<TerminalCell>, newCols: Int) {
        val limit = minOf(src.size, newCols)
        for (c in 0 until limit) dst[c] = src[c]
        if (limit > 0 && dst[limit - 1].width == 2) {
            dst[limit - 1] = TerminalCell(" ", dst[limit - 1].style)
        }
    }

    private fun pushScrollback(line: TerminalLineSnapshot) {
        scrollbackLines.addLast(line)
        while (scrollbackLines.size > maxScrollback) {
            scrollbackLines.removeFirst()
        }
        scrollbackDirty = true
    }

    private fun resizeGridSimple(
        old: Array<Array<TerminalCell>>,
        newRows: Int,
        newCols: Int,
        rowOffset: Int = 0
    ): Array<Array<TerminalCell>> {
        val next = createGrid(newRows, newCols)
        val availableRows = (old.size - rowOffset).coerceAtLeast(0)
        val copyRows = minOf(availableRows, newRows)
        for (r in 0 until copyRows) {
            copyRowArrayInto(old[r + rowOffset], next[r], newCols)
        }
        return next
    }

    @Synchronized
    fun feedBytes(bytes: ByteArray, length: Int = bytes.size, flushImmediately: Boolean = false) {
        if (length <= 0) return
        val combined = if (leftoverBytes.isEmpty()) {
            bytes.copyOf(length)
        } else {
            ByteArray(leftoverBytes.size + length).also {
                System.arraycopy(leftoverBytes, 0, it, 0, leftoverBytes.size)
                System.arraycopy(bytes, 0, it, leftoverBytes.size, length)
            }
        }
        val inBuf = ByteBuffer.wrap(combined)
        val outBuf = CharBuffer.allocate(combined.size + 4)
        utf8Decoder.decode(inBuf, outBuf, false)
        outBuf.flip()
        leftoverBytes = if (inBuf.hasRemaining()) {
            ByteArray(inBuf.remaining()).also { inBuf.get(it) }
        } else {
            ByteArray(0)
        }
        while (outBuf.hasRemaining()) {
            processUtf16Char(outBuf.get())
        }
        emitSnapshot(force = flushImmediately || length < 512)
    }

    @Synchronized
    fun flushIfDirty() {
        if (synchronizedOutputMode) {
            // Safety valve: release stalled synchronized frame after 120ms
            if ((System.nanoTime() - syncOutputStartedNanos) > 120_000_000L) {
                synchronizedOutputMode = false
            } else {
                return
            }
        }
        if (hasPendingChanges) {
            emitSnapshot(force = true)
        }
    }

    @Synchronized
    fun feedLocalText(text: String) {
        var prevWasCr = false
        text.forEach { ch ->
            if (ch == '\n' && !prevWasCr) {
                processUtf16Char('\r')
                processUtf16Char('\n')
            } else {
                processUtf16Char(ch)
            }
            prevWasCr = (ch == '\r')
        }
        emitSnapshot(force = true)
    }

    @Synchronized
    fun clearScrollbackAndScreen() {
        scrollbackLines.clear()
        scrollbackDirty = true
        mainBuffer = createGrid(rows, cols)
        altBuffer = createGrid(rows, cols)
        mainWrapped = BooleanArray(rows)
        altWrapped = BooleanArray(rows)
        cursorRow = 0
        cursorCol = 0
        pendingWrap = false
        emitSnapshot(force = true)
    }

    @Synchronized
    fun activeScreenPlainText(): String = buildString {
        activeGrid().forEach { row ->
            val txt = buildString {
                row.forEach { if (it.width > 0) append(it.text) }
            }.trimEnd()
            if (txt.isNotEmpty()) appendLine(txt)
        }
    }

    @Synchronized
    fun fullTranscriptText(): String = buildString {
        val sb = scrollbackLines.toList()
        sb.forEach { line ->
            append(line.plainText())
            if (!line.isWrapped) append('\n')
        }
        val grid = activeGrid()
        val wrapped = activeWrapped()
        grid.forEachIndexed { idx, row ->
            val txt = buildString {
                row.forEach { if (it.width > 0) append(it.text) }
            }.trimEnd()
            if (txt.isNotEmpty()) {
                append(txt)
                if (!wrapped.getOrElse(idx) { false }) append('\n')
            }
        }
    }

    @Synchronized
    fun searchLines(query: String): List<TerminalSearchMatch> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        val snap = _snapshot.value
        val combined = if (snap.isAlternateScreen) snap.screen else (snap.scrollback + snap.screen)
        val results = mutableListOf<TerminalSearchMatch>()
        combined.forEachIndexed { lineIdx, line ->
            val plain = line.plainText()
            var start = plain.indexOf(needle, 0, ignoreCase = true)
            while (start >= 0 && results.size < 300) {
                results.add(
                    TerminalSearchMatch(
                        absoluteLineIndex = lineIdx,
                        startCharIndex = start,
                        length = needle.length,
                        preview = plain.trim()
                    )
                )
                start = plain.indexOf(needle, start + needle.length, ignoreCase = true)
            }
        }
        return results
    }

    /**
     * Extracts selected text from a snapshot, cleanly joining soft-wrapped lines without artificial newlines.
     */
    fun extractSelectedText(selection: TerminalSelection, snap: TerminalScreenSnapshot = _snapshot.value): String {
        val lines = if (snap.isAlternateScreen) snap.screen else (snap.scrollback + snap.screen)
        if (lines.isEmpty()) return ""
        val s = selection.normalizedStart
        val e = selection.normalizedEnd
        val firstLine = s.absoluteLine.coerceIn(0, lines.lastIndex)
        val lastLine = e.absoluteLine.coerceIn(0, lines.lastIndex)

        return buildString {
            for (lineIdx in firstLine..lastLine) {
                val line = lines[lineIdx]
                val cells = line.cells
                val fromCol = if (lineIdx == firstLine) s.col.coerceIn(0, cells.lastIndex.coerceAtLeast(0)) else 0
                val toCol = if (lineIdx == lastLine) e.col.coerceIn(0, cells.lastIndex.coerceAtLeast(0)) else cells.lastIndex
                val rowText = buildString {
                    for (c in fromCol..toCol) {
                        if (c in cells.indices && cells[c].width > 0) {
                            append(cells[c].text)
                        }
                    }
                }
                val cleaned = if (lineIdx == lastLine || !line.isWrapped) rowText.trimEnd() else rowText
                append(cleaned)
                if (lineIdx < lastLine && !line.isWrapped) {
                    append('\n')
                }
            }
        }
    }

    /**
     * Termius-style smart word selection on double-tap (selects URLs, paths, IPs, flags, identifiers).
     */
    fun findWordSelectionAt(absoluteLine: Int, col: Int, snap: TerminalScreenSnapshot = _snapshot.value): TerminalSelection? {
        val lines = if (snap.isAlternateScreen) snap.screen else (snap.scrollback + snap.screen)
        if (absoluteLine !in lines.indices) return null
        val cells = lines[absoluteLine].cells
        if (cells.isEmpty()) return null
        val clampedCol = col.coerceIn(0, cells.lastIndex)
        val isWordChar: (String) -> Boolean = { t ->
            t.isNotBlank() && t.firstOrNull()?.let { ch ->
                ch.isLetterOrDigit() || ch in "_-./:@~%?=&+#$"
            } == true
        }
        val anchor = if (cells[clampedCol].width == 0 && clampedCol > 0) clampedCol - 1 else clampedCol
        if (!isWordChar(cells[anchor].text)) {
            return TerminalSelection(TerminalPoint(absoluteLine, anchor), TerminalPoint(absoluteLine, anchor))
        }
        var startCol = anchor
        while (startCol > 0 && (cells[startCol - 1].width == 0 || isWordChar(cells[startCol - 1].text))) {
            startCol--
        }
        var endCol = anchor
        while (endCol + 1 < cells.size && (cells[endCol + 1].width == 0 || isWordChar(cells[endCol + 1].text))) {
            endCol++
        }
        return TerminalSelection(TerminalPoint(absoluteLine, startCol), TerminalPoint(absoluteLine, endCol))
    }

    /**
     * Detects either an explicit OSC 8 hyperlink or an HTTP(S) URL at the tapped cell (including wrapped lines).
     */
    fun findUrlAt(absoluteLine: Int, col: Int, snap: TerminalScreenSnapshot = _snapshot.value): String? {
        val lines = if (snap.isAlternateScreen) snap.screen else (snap.scrollback + snap.screen)
        if (absoluteLine !in lines.indices) return null
        val cells = lines[absoluteLine].cells
        if (col in cells.indices) {
            val osc8 = cells[col].style.hyperlink
            if (!osc8.isNullOrBlank()) return osc8
        }
        // Reconstruct logical line containing absoluteLine so wrapped URLs work seamlessly
        var first = absoluteLine
        while (first > 0 && lines[first - 1].isWrapped) first--
        var last = absoluteLine
        while (last + 1 < lines.size && lines[last].isWrapped) last++

        val sb = StringBuilder()
        var targetOffset = 0
        for (idx in first..last) {
            val rowCells = lines[idx].cells
            if (idx < absoluteLine) {
                rowCells.forEach { if (it.width > 0) sb.append(it.text) }
            } else if (idx == absoluteLine) {
                for (c in rowCells.indices) {
                    if (c == col) targetOffset = sb.length
                    if (rowCells[c].width > 0) sb.append(rowCells[c].text)
                }
            } else {
                rowCells.forEach { if (it.width > 0) sb.append(it.text) }
            }
        }
        val fullLine = sb.toString()
        val match = URL_REGEX.findAll(fullLine).firstOrNull { targetOffset in it.range }
        return match?.value?.trimEnd('.', ',', ';', ')', ']', '}', '\'', '"')
    }

    private fun processUtf16Char(ch: Char) {
        val pending = pendingHighSurrogate
        if (pending != null) {
            pendingHighSurrogate = null
            if (Character.isLowSurrogate(ch)) {
                val cp = Character.toCodePoint(pending, ch)
                val glyph = String(charArrayOf(pending, ch))
                when (parserState) {
                    ParserState.GROUND -> handleSupplementalCodePoint(cp, glyph)
                    ParserState.OSC -> if (oscBuffer.length < 65536) oscBuffer.append(glyph)
                    else -> Unit
                }
                return
            } else {
                processSingleChar(pending)
            }
        }
        if (Character.isHighSurrogate(ch)) {
            pendingHighSurrogate = ch
            return
        }
        processSingleChar(ch)
    }

    private fun handleSupplementalCodePoint(cp: Int, glyph: String) {
        // Skin tone modifiers (U+1F3FB..U+1F3FF), tag chars, or second char after ZWJ attach to previous glyph
        val isSkinTone = cp in 0x1F3FB..0x1F3FF
        val isRegional = cp in 0x1F1E6..0x1F1FF
        val w = codePointWidth(cp)

        if (pendingZwj || isSkinTone || w == 0 || (isRegional && pendingRegionalIndicator)) {
            pendingZwj = false
            pendingRegionalIndicator = false
            attachCombiningString(glyph)
            return
        }
        pendingRegionalIndicator = isRegional
        writePrintableGlyph(glyph, w)
    }

    private fun processSingleChar(ch: Char) {
        if ((ch == '\u0018' || ch == '\u001A') && parserState != ParserState.GROUND) {
            parserState = ParserState.GROUND
            csiBuffer.clear()
            oscBuffer.clear()
            return
        }

        when (parserState) {
            ParserState.GROUND -> handleGroundChar(ch)
            ParserState.ESCAPE -> handleEscapeChar(ch)
            ParserState.CSI -> handleCsiChar(ch)
            ParserState.OSC -> handleOscChar(ch)
            ParserState.OSC_ESC -> {
                if (ch == '\\') {
                    finishOsc()
                    parserState = ParserState.GROUND
                } else {
                    if (oscBuffer.length < 65536) oscBuffer.append('\u001B').append(ch)
                    parserState = ParserState.OSC
                }
            }
            ParserState.CHARSET -> {
                when (pendingCharsetTarget) {
                    0 -> charsetG0 = ch
                    1 -> charsetG1 = ch
                }
                parserState = ParserState.GROUND
            }
            ParserState.DEC_HASH -> {
                if (ch == '8') {
                    // DECALN: Fill screen with 'E'
                    val grid = activeGrid()
                    val wrapped = activeWrapped()
                    for (r in 0 until rows) {
                        grid[r] = Array(cols) { TerminalCell("E", CellStyle()) }
                        wrapped[r] = false
                    }
                    cursorRow = 0
                    cursorCol = 0
                    pendingWrap = false
                }
                parserState = ParserState.GROUND
            }
            ParserState.DCS_OR_STR -> {
                when (ch) {
                    '\u001B' -> parserState = ParserState.DCS_ESC
                    '\u0007' -> parserState = ParserState.GROUND
                }
            }
            ParserState.DCS_ESC -> {
                parserState = if (ch == '\\') ParserState.GROUND else ParserState.DCS_OR_STR
            }
        }
    }

    private fun handleC0Control(ch: Char): Boolean {
        return when (ch) {
            '\u0007' -> {
                onBell()
                true
            }
            '\u0008' -> {
                pendingZwj = false
                pendingRegionalIndicator = false
                if (pendingWrap) {
                    pendingWrap = false
                } else if (cursorCol > effectiveLeft()) {
                    cursorCol--
                } else if (reverseWrapMode && cursorRow > scrollTop) {
                    cursorRow--
                    cursorCol = effectiveRight()
                }
                true
            }
            '\t' -> {
                pendingWrap = false
                pendingZwj = false
                pendingRegionalIndicator = false
                cursorCol = nextTabStop(cursorCol)
                true
            }
            '\n', '\u000B', '\u000C' -> {
                pendingWrap = false
                pendingZwj = false
                pendingRegionalIndicator = false
                lineFeed()
                if (newLineMode) cursorCol = effectiveLeft()
                true
            }
            '\r' -> {
                pendingWrap = false
                pendingZwj = false
                pendingRegionalIndicator = false
                cursorCol = effectiveLeft()
                true
            }
            '\u000E' -> {
                useG1 = true
                true
            }
            '\u000F' -> {
                useG1 = false
                true
            }
            '\u0000' -> true
            else -> false
        }
    }

    private fun handleGroundChar(ch: Char) {
        if (ch == '\u001B') {
            pendingZwj = false
            pendingRegionalIndicator = false
            parserState = ParserState.ESCAPE
            return
        }
        if (handleC0Control(ch)) return
        val code = ch.code
        if (code >= 0x20 && code != 0x7F) {
            if (code == 0x200D) { // ZWJ joins the NEXT emoji onto the previous cell
                attachCombiningString(ch.toString())
                pendingZwj = true
                return
            }
            val activeCharset = if (useG1) charsetG1 else charsetG0
            val mapped = if (activeCharset == '0') mapDecSpecialGraphics(ch) else ch
            val w = codePointWidth(mapped.code)
            if (w == 0 || pendingZwj) {
                pendingZwj = false
                pendingRegionalIndicator = false
                attachCombiningString(mapped.toString())
            } else {
                pendingRegionalIndicator = false
                writePrintableGlyph(mapped.toString(), w)
            }
        }
    }

    private fun nextTabStop(fromCol: Int): Int {
        val right = effectiveRight()
        for (c in (fromCol + 1)..right) {
            if (tabStops.getOrElse(c) { c % 8 == 0 }) return c
        }
        return right
    }

    private fun prevTabStop(fromCol: Int): Int {
        val left = effectiveLeft()
        for (c in (fromCol - 1) downTo left) {
            if (tabStops.getOrElse(c) { c % 8 == 0 }) return c
        }
        return left
    }

    private fun attachCombiningString(mark: String) {
        val grid = activeGrid()
        val prevCol = if (pendingWrap) cursorCol else (cursorCol - 1).coerceAtLeast(0)
        if (cursorRow in 0 until rows && prevCol in 0 until cols) {
            val targetCol = if (grid[cursorRow][prevCol].width == 0 && prevCol > 0) prevCol - 1 else prevCol
            val prev = grid[cursorRow][targetCol]
            if (prev.text.length < 24) {
                grid[cursorRow][targetCol] = prev.copy(text = prev.text + mark)
            }
        }
    }

    private fun writePrintableGlyph(glyph: String, glyphWidth: Int) {
        val w = glyphWidth.coerceIn(1, 2)
        lastPrintedGlyph = glyph
        lastPrintedWidth = w

        val grid = activeGrid()
        val wrapped = activeWrapped()
        val left = effectiveLeft()
        val right = effectiveRight()

        if (pendingWrap) {
            if (autoWrapMode) {
                if (cursorRow in wrapped.indices) wrapped[cursorRow] = true
                cursorCol = left
                lineFeed()
            }
            pendingWrap = false
        }
        if (w == 2 && cursorCol == right) {
            if (autoWrapMode) {
                if (cursorRow in 0 until rows) {
                    clearOverwrittenCell(grid[cursorRow], right)
                    grid[cursorRow][right] = TerminalCell(" ", currentStyle)
                    wrapped[cursorRow] = true
                }
                cursorCol = left
                lineFeed()
            } else {
                return
            }
        }

        if (cursorRow in 0 until rows && cursorCol in 0 until cols) {
            val row = grid[cursorRow]
            if (insertMode) {
                for (c in right downTo (cursorCol + w)) {
                    row[c] = row[c - w]
                }
                if (right in 0 until cols && row[right].width == 2) {
                    row[right] = TerminalCell(" ", currentStyle)
                }
            }
            clearOverwrittenCell(row, cursorCol)
            if (w == 2 && cursorCol + 1 <= right) {
                clearOverwrittenCell(row, cursorCol + 1)
            }
            row[cursorCol] = TerminalCell(glyph, currentStyle, width = w)
            if (w == 2 && cursorCol + 1 <= right) {
                row[cursorCol + 1] = TerminalCell("", currentStyle, width = 0)
            }
        }
        if (cursorCol + w > right) {
            cursorCol = right
            pendingWrap = autoWrapMode
        } else {
            cursorCol += w
        }
    }

    private fun clearOverwrittenCell(row: Array<TerminalCell>, col: Int) {
        if (col !in 0 until cols) return
        val existing = row[col]
        if (existing.width == 0 && col > 0) {
            row[col - 1] = TerminalCell(" ", row[col - 1].style)
        } else if (existing.width == 2 && col + 1 < cols) {
            row[col + 1] = TerminalCell(" ", row[col + 1].style)
        }
    }

    private fun lineFeed() {
        if (cursorRow == scrollBottom) {
            scrollUp(1)
        } else if (cursorRow < rows - 1) {
            cursorRow++
        }
    }

    private fun reverseIndex() {
        if (cursorRow == scrollTop) {
            scrollDown(1)
        } else if (cursorRow > 0) {
            cursorRow--
        }
    }

    private fun scrollUp(count: Int) {
        val grid = activeGrid()
        val wrapped = activeWrapped()
        val regionHeight = (scrollBottom - scrollTop + 1).coerceAtLeast(1)
        val n = count.coerceIn(1, regionHeight)
        val blank = bceBlankCell()
        val fullWidth = !leftRightMarginMode || (scrollLeft == 0 && scrollRight == cols - 1)

        repeat(n) {
            if (!useAltBuffer && scrollTop == 0 && scrollBottom == rows - 1 && fullWidth) {
                val evicted = TerminalLineSnapshot(nextLineId++, grid[0].toList(), isWrapped = wrapped[0])
                pushScrollback(evicted)
                val plain = evicted.plainText()
                if (plain.isNotBlank()) onTranscriptLine(plain)
            }
            if (fullWidth) {
                for (r in scrollTop until scrollBottom) {
                    grid[r] = grid[r + 1]
                    wrapped[r] = wrapped[r + 1]
                }
                grid[scrollBottom] = Array(cols) { blank }
                wrapped[scrollBottom] = false
            } else {
                for (r in scrollTop until scrollBottom) {
                    for (c in scrollLeft..scrollRight) {
                        grid[r][c] = grid[r + 1][c]
                    }
                    wrapped[r] = false
                }
                for (c in scrollLeft..scrollRight) {
                    grid[scrollBottom][c] = blank
                }
                wrapped[scrollBottom] = false
            }
        }
    }

    private fun scrollDown(count: Int) {
        val grid = activeGrid()
        val wrapped = activeWrapped()
        val regionHeight = (scrollBottom - scrollTop + 1).coerceAtLeast(1)
        val n = count.coerceIn(1, regionHeight)
        val blank = bceBlankCell()
        val fullWidth = !leftRightMarginMode || (scrollLeft == 0 && scrollRight == cols - 1)

        repeat(n) {
            if (fullWidth) {
                for (r in scrollBottom downTo (scrollTop + 1)) {
                    grid[r] = grid[r - 1]
                    wrapped[r] = wrapped[r - 1]
                }
                grid[scrollTop] = Array(cols) { blank }
                wrapped[scrollTop] = false
            } else {
                for (r in scrollBottom downTo (scrollTop + 1)) {
                    for (c in scrollLeft..scrollRight) {
                        grid[r][c] = grid[r - 1][c]
                    }
                    wrapped[r] = false
                }
                for (c in scrollLeft..scrollRight) {
                    grid[scrollTop][c] = blank
                }
                wrapped[scrollTop] = false
            }
        }
    }

    private fun captureCursorState(): SavedCursorState = SavedCursorState(
        row = cursorRow,
        col = cursorCol,
        style = currentStyle,
        originMode = originMode,
        autoWrapMode = autoWrapMode,
        charsetG0 = charsetG0,
        charsetG1 = charsetG1,
        useG1 = useG1
    )

    private fun applyCursorState(saved: SavedCursorState) {
        cursorRow = saved.row.coerceIn(0, rows - 1)
        cursorCol = saved.col.coerceIn(0, cols - 1)
        currentStyle = saved.style
        originMode = saved.originMode
        autoWrapMode = saved.autoWrapMode
        charsetG0 = saved.charsetG0
        charsetG1 = saved.charsetG1
        useG1 = saved.useG1
        pendingWrap = false
    }

    private fun saveCurrentCursor() {
        val state = captureCursorState()
        if (useAltBuffer) savedAltCursor = state else savedMainCursor = state
    }

    private fun restoreCurrentCursor() {
        applyCursorState(if (useAltBuffer) savedAltCursor else savedMainCursor)
    }

    private fun handleEscapeChar(ch: Char) {
        when (ch) {
            '[' -> {
                csiBuffer.clear()
                parserState = ParserState.CSI
            }
            ']' -> {
                oscBuffer.clear()
                parserState = ParserState.OSC
            }
            'P', 'X', '^', '_' -> parserState = ParserState.DCS_OR_STR
            '(' -> {
                pendingCharsetTarget = 0
                parserState = ParserState.CHARSET
            }
            ')' -> {
                pendingCharsetTarget = 1
                parserState = ParserState.CHARSET
            }
            '*', '+' -> {
                pendingCharsetTarget = 2
                parserState = ParserState.CHARSET
            }
            '7' -> {
                saveCurrentCursor()
                parserState = ParserState.GROUND
            }
            '8' -> {
                restoreCurrentCursor()
                parserState = ParserState.GROUND
            }
            '=' -> {
                applicationKeypadMode = true
                parserState = ParserState.GROUND
            }
            '>' -> {
                applicationKeypadMode = false
                parserState = ParserState.GROUND
            }
            'D' -> {
                pendingWrap = false
                lineFeed()
                parserState = ParserState.GROUND
            }
            'E' -> {
                pendingWrap = false
                cursorCol = effectiveLeft()
                lineFeed()
                parserState = ParserState.GROUND
            }
            'H' -> {
                if (cursorCol in tabStops.indices) tabStops[cursorCol] = true
                parserState = ParserState.GROUND
            }
            'M' -> {
                pendingWrap = false
                reverseIndex()
                parserState = ParserState.GROUND
            }
            'c' -> {
                resetState()
                parserState = ParserState.GROUND
            }
            '#' -> parserState = ParserState.DEC_HASH
            else -> parserState = ParserState.GROUND
        }
    }

    private fun handleCsiChar(ch: Char) {
        if (ch == '\u001B') {
            csiBuffer.clear()
            parserState = ParserState.ESCAPE
            return
        }
        if (ch.code < 0x20) {
            handleC0Control(ch)
            return
        }
        if (ch.code in 0x40..0x7E) {
            executeCsi(csiBuffer.toString(), ch)
            parserState = ParserState.GROUND
        } else if (csiBuffer.length < 128) {
            csiBuffer.append(ch)
        }
    }

    private fun handleOscChar(ch: Char) {
        when (ch) {
            '\u0007' -> {
                finishOsc()
                parserState = ParserState.GROUND
            }
            '\u001B' -> parserState = ParserState.OSC_ESC
            else -> if (oscBuffer.length < 65536) oscBuffer.append(ch)
        }
    }

    private fun formatColorAsX11Rgb(color: Color): String {
        val r = (color.red * 255f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f).toInt().coerceIn(0, 255)
        return "rgb:%02x%02x/%02x%02x/%02x%02x".format(r, r, g, g, b, b)
    }

    private fun parseX11Color(spec: String): Color? {
        val s = spec.trim()
        if (s.startsWith("rgb:", ignoreCase = true)) {
            val parts = s.substring(4).split('/')
            if (parts.size == 3) {
                fun parseComp(hex: String): Int? {
                    val v = hex.toIntOrNull(16) ?: return null
                    return when (hex.length) {
                        1 -> v * 17
                        2 -> v
                        3 -> (v * 255) / 4095
                        4 -> v shr 8
                        else -> v.coerceIn(0, 255)
                    }
                }
                val r = parseComp(parts[0]) ?: return null
                val g = parseComp(parts[1]) ?: return null
                val b = parseComp(parts[2]) ?: return null
                return Color(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
            }
        } else if (s.startsWith("#")) {
            val hex = s.substring(1)
            if (hex.length == 6) {
                val rgb = hex.toIntOrNull(16) ?: return null
                return Color((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
            }
        }
        return null
    }

    private fun finishOsc() {
        val raw = oscBuffer.toString()
        val sep = raw.indexOf(';')
        if (sep < 0) {
            if (raw == "104") paletteOverrides.clear()
            return
        }
        val code = raw.substring(0, sep).toIntOrNull() ?: return
        val payload = raw.substring(sep + 1)
        when (code) {
            0, 2 -> {
                title = payload
                onTitleChange(payload)
            }
            4 -> {
                // OSC 4 ; index ; colorSpec (may repeat index;spec pairs)
                val parts = payload.split(';')
                var i = 0
                while (i + 1 < parts.size) {
                    val idx = parts[i].toIntOrNull()
                    val spec = parts[i + 1]
                    if (idx != null && idx in 0..255) {
                        if (spec == "?") {
                            val c = paletteOverrides[idx] ?: xterm256Color(idx, activeScheme)
                            onDeviceResponse("\u001B]4;$idx;${formatColorAsX11Rgb(c)}\u001B\\".toByteArray(Charsets.US_ASCII))
                        } else {
                            parseX11Color(spec)?.let { paletteOverrides[idx] = it }
                        }
                    }
                    i += 2
                }
            }
            7 -> {
                val extracted = extractOsc7Path(payload)
                if (!extracted.isNullOrBlank()) {
                    currentWorkingDir = extracted
                    onCwdChange(extracted)
                }
            }
            8 -> {
                // OSC 8 ; params ; uri — Hyperlink start / end (strictly http/https only)
                val secondSep = payload.indexOf(';')
                if (secondSep >= 0) {
                    val url = payload.substring(secondSep + 1).trim()
                    val safeUrl = url.takeIf { isSafeHyperlinkUrl(it) }
                    currentStyle = currentStyle.copy(hyperlink = safeUrl)
                }
            }
            10 -> {
                if (payload == "?") {
                    onDeviceResponse(
                        "\u001B]10;${formatColorAsX11Rgb(activeScheme.foreground)}\u001B\\".toByteArray(Charsets.US_ASCII)
                    )
                }
            }
            11 -> {
                if (payload == "?") {
                    onDeviceResponse(
                        "\u001B]11;${formatColorAsX11Rgb(activeScheme.background)}\u001B\\".toByteArray(Charsets.US_ASCII)
                    )
                }
            }
            12 -> {
                if (payload == "?") {
                    onDeviceResponse(
                        "\u001B]12;${formatColorAsX11Rgb(activeScheme.cursor)}\u001B\\".toByteArray(Charsets.US_ASCII)
                    )
                }
            }
            52 -> {
                val secondSep = payload.indexOf(';')
                if (secondSep >= 0) {
                    val data = payload.substring(secondSep + 1).trim()
                    if (data.isNotEmpty() && data != "?") {
                        runCatching {
                            val decoded = String(Base64.decode(data, Base64.DEFAULT), Charsets.UTF_8)
                            if (decoded.isNotEmpty()) onClipboardCopy(decoded)
                        }
                    }
                }
            }
            104 -> {
                if (payload.isBlank()) {
                    paletteOverrides.clear()
                } else {
                    payload.split(';').forEach { tok ->
                        tok.toIntOrNull()?.let { paletteOverrides.remove(it) }
                    }
                }
            }
        }
    }

    private fun extractOsc7Path(payload: String): String? {
        if (!payload.startsWith("file://")) return null
        val withoutScheme = payload.removePrefix("file://")
        val slashIdx = withoutScheme.indexOf('/')
        if (slashIdx < 0) return null
        val encoded = withoutScheme.substring(slashIdx).replace("+", "%2B")
        return runCatching { java.net.URLDecoder.decode(encoded, "UTF-8") }.getOrDefault(encoded)
    }

    private fun executeCsi(rawParams: String, finalChar: Char) {
        val prefix = rawParams.firstOrNull()?.takeIf { it == '?' || it == '>' || it == '=' || it == '<' }
        val withoutPrefix = if (prefix != null) rawParams.substring(1) else rawParams
        val intermediate = withoutPrefix.takeLastWhile { it in " !\"#$%&'()*+,-./" }
        val clean = withoutPrefix.dropLast(intermediate.length)

        // Soft terminal reset: CSI ! p (DECSTR)
        if (intermediate == "!" && finalChar == 'p') {
            softResetState()
            return
        }

        // DECSCUSR: CSI Ps SP q — Dynamic cursor shape & blink (vim/neovim/fish/zsh)
        if (prefix == null && intermediate == " " && finalChar == 'q') {
            val ps = clean.toIntOrNull() ?: 0
            when (ps) {
                0 -> {
                    cursorShapeOverride = null
                    cursorBlinkOverride = null
                }
                1 -> {
                    cursorShapeOverride = TerminalCursorShape.BLOCK
                    cursorBlinkOverride = true
                }
                2 -> {
                    cursorShapeOverride = TerminalCursorShape.BLOCK
                    cursorBlinkOverride = false
                }
                3 -> {
                    cursorShapeOverride = TerminalCursorShape.UNDERLINE
                    cursorBlinkOverride = true
                }
                4 -> {
                    cursorShapeOverride = TerminalCursorShape.UNDERLINE
                    cursorBlinkOverride = false
                }
                5 -> {
                    cursorShapeOverride = TerminalCursorShape.BAR
                    cursorBlinkOverride = true
                }
                6 -> {
                    cursorShapeOverride = TerminalCursorShape.BAR
                    cursorBlinkOverride = false
                }
            }
            return
        }

        // DECRQM: CSI ? Ps $ p (private mode query) / CSI Ps $ p (ANSI mode query)
        if (intermediate == "$" && finalChar == 'p') {
            val mode = clean.toIntOrNull() ?: 0
            if (prefix == '?') {
                val status = queryDecPrivateMode(mode)
                onDeviceResponse("\u001B[?$mode;$status\$y".toByteArray(Charsets.US_ASCII))
            } else if (prefix == null) {
                val status = when (mode) {
                    4 -> if (insertMode) 1 else 2
                    20 -> if (newLineMode) 1 else 2
                    else -> 0
                }
                onDeviceResponse("\u001B[$mode;$status\$y".toByteArray(Charsets.US_ASCII))
            }
            return
        }

        // Handle SGR separately to preserve colon subparameters (38:2::R:G:B, 4:3, 58:2::R:G:B)
        if (prefix == null && intermediate.isEmpty() && finalChar == 'm') {
            applySgrRaw(clean)
            return
        }

        val params = if (clean.isEmpty()) {
            emptyList()
        } else {
            clean.split(';').map { token ->
                token.substringBefore(':').toIntOrNull() ?: 0
            }
        }

        fun param(index: Int, default: Int): Int {
            val v = params.getOrNull(index) ?: 0
            return if (v == 0) default else v
        }

        if (prefix == '>') {
            when (finalChar) {
                'c' -> onDeviceResponse("\u001B[>1;276;0c".toByteArray(Charsets.US_ASCII))
            }
            return
        }

        if (prefix == '=') {
            if (finalChar == 'c') {
                // Tertiary Device Attributes (DA3)
                onDeviceResponse("\u001BP!|00000000\u001B\\".toByteArray(Charsets.US_ASCII))
            }
            return
        }

        if (prefix == '<') return

        if (prefix == '?') {
            when (finalChar) {
                'u' -> {
                    // Kitty keyboard protocol flags query -> report 0 (legacy xterm mode) so shells never stall
                    onDeviceResponse("\u001B[?0u".toByteArray(Charsets.US_ASCII))
                }
                'h' -> params.forEach { mode ->
                    when (mode) {
                        1 -> applicationCursorKeys = true
                        5 -> reverseVideo = true
                        6 -> {
                            originMode = true
                            cursorRow = scrollTop
                            cursorCol = effectiveLeft()
                            pendingWrap = false
                        }
                        7 -> autoWrapMode = true
                        12 -> cursorBlinkOverride = true
                        25 -> cursorVisible = true
                        45 -> reverseWrapMode = true
                        47, 1047 -> switchToAltBuffer(saveCursor = false)
                        69 -> leftRightMarginMode = true
                        1000, 1002, 1003 -> mouseReportingMode = mode
                        1004 -> focusReportingEnabled = true
                        1006 -> sgrMouseMode = true
                        1007 -> alternateScrollMode = true
                        1048 -> saveCurrentCursor()
                        1049 -> switchToAltBuffer(saveCursor = true)
                        2004 -> bracketedPasteMode = true
                        2026 -> {
                            synchronizedOutputMode = true
                            syncOutputStartedNanos = System.nanoTime()
                        }
                    }
                }
                'l' -> params.forEach { mode ->
                    when (mode) {
                        1 -> applicationCursorKeys = false
                        5 -> reverseVideo = false
                        6 -> {
                            originMode = false
                            cursorRow = 0
                            cursorCol = 0
                            pendingWrap = false
                        }
                        7 -> autoWrapMode = false
                        12 -> cursorBlinkOverride = false
                        25 -> cursorVisible = false
                        45 -> reverseWrapMode = false
                        47, 1047 -> switchToMainBuffer(restoreCursor = false)
                        69 -> {
                            leftRightMarginMode = false
                            scrollLeft = 0
                            scrollRight = cols - 1
                        }
                        1000, 1002, 1003 -> mouseReportingMode = 0
                        1004 -> focusReportingEnabled = false
                        1006 -> sgrMouseMode = false
                        1007 -> alternateScrollMode = false
                        1048 -> restoreCurrentCursor()
                        1049 -> switchToMainBuffer(restoreCursor = true)
                        2004 -> bracketedPasteMode = false
                        2026 -> {
                            synchronizedOutputMode = false
                            emitSnapshot(force = true)
                        }
                    }
                }
                'n' -> {
                    if (params.firstOrNull() == 6) {
                        val rowOut = if (originMode) (cursorRow - scrollTop + 1) else (cursorRow + 1)
                        onDeviceResponse("\u001B[?${rowOut};${cursorCol + 1}R".toByteArray(Charsets.US_ASCII))
                    }
                }
            }
            return
        }

        val grid = activeGrid()
        val wrapped = activeWrapped()
        when (finalChar) {
            'h' -> params.forEach { mode ->
                when (mode) {
                    4 -> insertMode = true
                    20 -> newLineMode = true
                }
            }
            'l' -> params.forEach { mode ->
                when (mode) {
                    4 -> insertMode = false
                    20 -> newLineMode = false
                }
            }
            'A' -> {
                pendingWrap = false
                val minRow = if (cursorRow >= scrollTop) scrollTop else 0
                cursorRow = (cursorRow - param(0, 1)).coerceAtLeast(minRow)
            }
            'B', 'e' -> {
                pendingWrap = false
                val maxRow = if (cursorRow <= scrollBottom) scrollBottom else rows - 1
                cursorRow = (cursorRow + param(0, 1)).coerceAtMost(maxRow)
            }
            'C', 'a' -> {
                pendingWrap = false
                cursorCol = (cursorCol + param(0, 1)).coerceAtMost(effectiveRight())
            }
            'D' -> {
                pendingWrap = false
                cursorCol = (cursorCol - param(0, 1)).coerceAtLeast(effectiveLeft())
            }
            'E' -> {
                pendingWrap = false
                val maxRow = if (cursorRow <= scrollBottom) scrollBottom else rows - 1
                cursorRow = (cursorRow + param(0, 1)).coerceAtMost(maxRow)
                cursorCol = effectiveLeft()
            }
            'F' -> {
                pendingWrap = false
                val minRow = if (cursorRow >= scrollTop) scrollTop else 0
                cursorRow = (cursorRow - param(0, 1)).coerceAtLeast(minRow)
                cursorCol = effectiveLeft()
            }
            'G', '`' -> {
                pendingWrap = false
                val baseCol = if (originMode) effectiveLeft() else 0
                val maxCol = if (originMode) effectiveRight() else (cols - 1)
                cursorCol = (baseCol + param(0, 1) - 1).coerceIn(baseCol, maxCol)
            }
            'd' -> {
                pendingWrap = false
                val baseRow = if (originMode) scrollTop else 0
                val maxRow = if (originMode) scrollBottom else rows - 1
                cursorRow = (baseRow + param(0, 1) - 1).coerceIn(baseRow, maxRow)
            }
            'H', 'f' -> {
                pendingWrap = false
                val baseRow = if (originMode) scrollTop else 0
                val maxRow = if (originMode) scrollBottom else rows - 1
                val baseCol = if (originMode) effectiveLeft() else 0
                val maxCol = if (originMode) effectiveRight() else (cols - 1)
                cursorRow = (baseRow + param(0, 1) - 1).coerceIn(baseRow, maxRow)
                cursorCol = (baseCol + param(1, 1) - 1).coerceIn(baseCol, maxCol)
            }
            'I' -> {
                pendingWrap = false
                repeat(param(0, 1).coerceAtMost(cols)) { cursorCol = nextTabStop(cursorCol) }
            }
            'Z' -> {
                pendingWrap = false
                repeat(param(0, 1).coerceAtMost(cols)) { cursorCol = prevTabStop(cursorCol) }
            }
            'g' -> {
                when (params.firstOrNull() ?: 0) {
                    0 -> if (cursorCol in tabStops.indices) tabStops[cursorCol] = false
                    3 -> tabStops.fill(false)
                }
            }
            'b' -> {
                val count = param(0, 1).coerceAtMost(cols * rows)
                repeat(count) { writePrintableGlyph(lastPrintedGlyph, lastPrintedWidth) }
            }
            'J' -> {
                val mode = params.firstOrNull() ?: 0
                val blank = bceBlankCell()
                when (mode) {
                    0 -> {
                        clearOverwrittenCell(grid[cursorRow], cursorCol)
                        for (c in cursorCol until cols) grid[cursorRow][c] = blank
                        wrapped[cursorRow] = false
                        for (r in (cursorRow + 1) until rows) {
                            grid[r] = Array(cols) { blank }
                            wrapped[r] = false
                        }
                    }
                    1 -> {
                        for (r in 0 until cursorRow) {
                            grid[r] = Array(cols) { blank }
                            wrapped[r] = false
                        }
                        clearOverwrittenCell(grid[cursorRow], cursorCol)
                        for (c in 0..cursorCol) grid[cursorRow][c] = blank
                    }
                    2, 3 -> {
                        for (r in 0 until rows) {
                            grid[r] = Array(cols) { blank }
                            wrapped[r] = false
                        }
                        if (mode == 3) {
                            scrollbackLines.clear()
                            scrollbackDirty = true
                        }
                    }
                }
            }
            'K' -> {
                val mode = params.firstOrNull() ?: 0
                val blank = bceBlankCell()
                when (mode) {
                    0 -> {
                        clearOverwrittenCell(grid[cursorRow], cursorCol)
                        for (c in cursorCol until cols) grid[cursorRow][c] = blank
                        wrapped[cursorRow] = false
                    }
                    1 -> {
                        clearOverwrittenCell(grid[cursorRow], cursorCol)
                        for (c in 0..cursorCol) grid[cursorRow][c] = blank
                    }
                    2 -> {
                        grid[cursorRow] = Array(cols) { blank }
                        wrapped[cursorRow] = false
                    }
                }
            }
            'L' -> {
                if (cursorRow in scrollTop..scrollBottom) {
                    pendingWrap = false
                    cursorCol = effectiveLeft()
                    val maxN = scrollBottom - cursorRow + 1
                    val n = param(0, 1).coerceIn(1, maxN)
                    val blank = bceBlankCell()
                    repeat(n) {
                        for (r in scrollBottom downTo (cursorRow + 1)) {
                            grid[r] = grid[r - 1]
                            wrapped[r] = wrapped[r - 1]
                        }
                        grid[cursorRow] = Array(cols) { blank }
                        wrapped[cursorRow] = false
                    }
                }
            }
            'M' -> {
                if (cursorRow in scrollTop..scrollBottom) {
                    pendingWrap = false
                    cursorCol = effectiveLeft()
                    val maxN = scrollBottom - cursorRow + 1
                    val n = param(0, 1).coerceIn(1, maxN)
                    val blank = bceBlankCell()
                    repeat(n) {
                        for (r in cursorRow until scrollBottom) {
                            grid[r] = grid[r + 1]
                            wrapped[r] = wrapped[r + 1]
                        }
                        grid[scrollBottom] = Array(cols) { blank }
                        wrapped[scrollBottom] = false
                    }
                }
            }
            '@' -> {
                pendingWrap = false
                val right = effectiveRight()
                val n = param(0, 1).coerceIn(1, (right - cursorCol + 1).coerceAtLeast(1))
                val row = grid[cursorRow]
                val blank = bceBlankCell()
                clearOverwrittenCell(row, cursorCol)
                for (c in right downTo (cursorCol + n)) {
                    row[c] = row[c - n]
                }
                for (c in cursorCol until minOf(right + 1, cursorCol + n)) {
                    row[c] = blank
                }
                if (right in 0 until cols && row[right].width == 2) row[right] = blank
            }
            'P' -> {
                pendingWrap = false
                val right = effectiveRight()
                val n = param(0, 1).coerceIn(1, (right - cursorCol + 1).coerceAtLeast(1))
                val row = grid[cursorRow]
                val blank = bceBlankCell()
                clearOverwrittenCell(row, cursorCol)
                for (c in cursorCol..(right - n)) {
                    row[c] = row[c + n]
                }
                for (c in maxOf(cursorCol, right - n + 1)..right) {
                    row[c] = blank
                }
            }
            'X' -> {
                pendingWrap = false
                val n = param(0, 1).coerceIn(1, cols - cursorCol)
                val blank = bceBlankCell()
                val row = grid[cursorRow]
                for (c in cursorCol until minOf(cols, cursorCol + n)) {
                    clearOverwrittenCell(row, c)
                    row[c] = blank
                }
            }
            'S' -> scrollUp(param(0, 1))
            'T' -> if (params.size <= 1) scrollDown(param(0, 1))
            'r' -> {
                val top = (param(0, 1) - 1).coerceIn(0, rows - 1)
                val bottom = (param(1, rows) - 1).coerceIn(0, rows - 1)
                if (top < bottom) {
                    scrollTop = top
                    scrollBottom = bottom
                } else {
                    scrollTop = 0
                    scrollBottom = rows - 1
                }
                cursorRow = if (originMode) scrollTop else 0
                cursorCol = if (originMode) effectiveLeft() else 0
                pendingWrap = false
            }
            's' -> {
                if (leftRightMarginMode) {
                    val left = (param(0, 1) - 1).coerceIn(0, cols - 1)
                    val right = (param(1, cols) - 1).coerceIn(0, cols - 1)
                    if (left < right) {
                        scrollLeft = left
                        scrollRight = right
                    } else {
                        scrollLeft = 0
                        scrollRight = cols - 1
                    }
                    cursorRow = if (originMode) scrollTop else 0
                    cursorCol = if (originMode) scrollLeft else 0
                    pendingWrap = false
                } else {
                    saveCurrentCursor()
                }
            }
            'u' -> restoreCurrentCursor()
            'n' -> {
                when (params.firstOrNull()) {
                    5 -> onDeviceResponse("\u001B[0n".toByteArray(Charsets.US_ASCII))
                    6 -> {
                        val rowOut = if (originMode) (cursorRow - scrollTop + 1) else (cursorRow + 1)
                        onDeviceResponse("\u001B[${rowOut};${cursorCol + 1}R".toByteArray(Charsets.US_ASCII))
                    }
                }
            }
            'c' -> {
                if ((params.firstOrNull() ?: 0) == 0) {
                    onDeviceResponse("\u001B[?62;22c".toByteArray(Charsets.US_ASCII))
                }
            }
            't' -> {
                when (params.firstOrNull()) {
                    14 -> onDeviceResponse(
                        "\u001B[4;${rows * cellHeightPxHint};${cols * cellWidthPxHint}t".toByteArray(Charsets.US_ASCII)
                    )
                    16 -> onDeviceResponse(
                        "\u001B[6;${cellHeightPxHint};${cellWidthPxHint}t".toByteArray(Charsets.US_ASCII)
                    )
                    18 -> onDeviceResponse("\u001B[8;${rows};${cols}t".toByteArray(Charsets.US_ASCII))
                    22 -> {
                        if (titleStack.size < 16) titleStack.addLast(title)
                    }
                    23 -> {
                        if (titleStack.isNotEmpty()) {
                            title = titleStack.removeLast()
                            onTitleChange(title)
                        }
                    }
                }
            }
        }
    }

    private fun queryDecPrivateMode(mode: Int): Int = when (mode) {
        1 -> if (applicationCursorKeys) 1 else 2
        5 -> if (reverseVideo) 1 else 2
        6 -> if (originMode) 1 else 2
        7 -> if (autoWrapMode) 1 else 2
        12 -> if (cursorBlinkOverride != false) 1 else 2
        25 -> if (cursorVisible) 1 else 2
        45 -> if (reverseWrapMode) 1 else 2
        47, 1047, 1049 -> if (useAltBuffer) 1 else 2
        69 -> if (leftRightMarginMode) 1 else 2
        1000 -> if (mouseReportingMode == 1000) 1 else 2
        1002 -> if (mouseReportingMode == 1002) 1 else 2
        1003 -> if (mouseReportingMode == 1003) 1 else 2
        1004 -> if (focusReportingEnabled) 1 else 2
        1006 -> if (sgrMouseMode) 1 else 2
        1007 -> if (alternateScrollMode) 1 else 2
        2004 -> if (bracketedPasteMode) 1 else 2
        2026 -> if (synchronizedOutputMode) 1 else 2
        else -> 0
    }

    private fun applySgrRaw(clean: String) {
        if (clean.isEmpty()) {
            currentStyle = CellStyle(hyperlink = currentStyle.hyperlink)
            return
        }
        val tokens = clean.split(';')
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            if (token.contains(':')) {
                val sub = token.split(':').map { it.toIntOrNull() }
                val main = sub.firstOrNull() ?: 0
                when (main) {
                    4 -> {
                        val uStyle = when (sub.getOrNull(1) ?: 1) {
                            0 -> UnderlineStyle.NONE
                            1 -> UnderlineStyle.SINGLE
                            2 -> UnderlineStyle.DOUBLE
                            3 -> UnderlineStyle.CURLY
                            4 -> UnderlineStyle.DOTTED
                            5 -> UnderlineStyle.DASHED
                            else -> UnderlineStyle.SINGLE
                        }
                        currentStyle = currentStyle.copy(
                            underline = uStyle != UnderlineStyle.NONE,
                            underlineStyle = uStyle
                        )
                    }
                    38, 48, 58 -> {
                        val colorMode = sub.getOrNull(1)
                        val color: TerminalColor? = when (colorMode) {
                            5 -> sub.getOrNull(2)?.let { TerminalColor.Indexed(it) }
                            2 -> {
                                val rIdx = if (sub.size >= 6) 3 else 2
                                val r = sub.getOrNull(rIdx)
                                val g = sub.getOrNull(rIdx + 1)
                                val b = sub.getOrNull(rIdx + 2)
                                if (r != null && g != null && b != null) TerminalColor.Rgb(r, g, b) else null
                            }
                            else -> null
                        }
                        if (color != null) {
                            currentStyle = when (main) {
                                38 -> currentStyle.copy(fg = color)
                                48 -> currentStyle.copy(bg = color)
                                else -> currentStyle.copy(underlineColor = color)
                            }
                        }
                    }
                }
                i++
                continue
            }

            val code = token.toIntOrNull() ?: 0
            when (code) {
                0 -> currentStyle = CellStyle(hyperlink = currentStyle.hyperlink)
                1 -> currentStyle = currentStyle.copy(bold = true)
                2 -> currentStyle = currentStyle.copy(dim = true)
                3 -> currentStyle = currentStyle.copy(italic = true)
                4 -> currentStyle = currentStyle.copy(underline = true, underlineStyle = UnderlineStyle.SINGLE)
                5, 6 -> currentStyle = currentStyle.copy(blink = true)
                7 -> currentStyle = currentStyle.copy(inverse = true)
                8 -> currentStyle = currentStyle.copy(hidden = true)
                9 -> currentStyle = currentStyle.copy(strikethrough = true)
                21 -> currentStyle = currentStyle.copy(underline = true, underlineStyle = UnderlineStyle.DOUBLE)
                22 -> currentStyle = currentStyle.copy(bold = false, dim = false)
                23 -> currentStyle = currentStyle.copy(italic = false)
                24 -> currentStyle = currentStyle.copy(underline = false, underlineStyle = UnderlineStyle.NONE)
                25 -> currentStyle = currentStyle.copy(blink = false)
                27 -> currentStyle = currentStyle.copy(inverse = false)
                28 -> currentStyle = currentStyle.copy(hidden = false)
                29 -> currentStyle = currentStyle.copy(strikethrough = false)
                in 30..37 -> currentStyle = currentStyle.copy(fg = TerminalColor.Indexed(code - 30))
                39 -> currentStyle = currentStyle.copy(fg = TerminalColor.DefaultFg)
                in 40..47 -> currentStyle = currentStyle.copy(bg = TerminalColor.Indexed(code - 40))
                49 -> currentStyle = currentStyle.copy(bg = TerminalColor.DefaultBg)
                53 -> currentStyle = currentStyle.copy(overline = true)
                55 -> currentStyle = currentStyle.copy(overline = false)
                59 -> currentStyle = currentStyle.copy(underlineColor = null)
                in 90..97 -> currentStyle = currentStyle.copy(fg = TerminalColor.Indexed(code - 90 + 8))
                in 100..107 -> currentStyle = currentStyle.copy(bg = TerminalColor.Indexed(code - 100 + 8))
                38, 48, 58 -> {
                    val next1 = tokens.getOrNull(i + 1)?.toIntOrNull()
                    if (next1 == 5 && i + 2 < tokens.size) {
                        val idx = tokens[i + 2].toIntOrNull() ?: 0
                        val col = TerminalColor.Indexed(idx)
                        currentStyle = when (code) {
                            38 -> currentStyle.copy(fg = col)
                            48 -> currentStyle.copy(bg = col)
                            else -> currentStyle.copy(underlineColor = col)
                        }
                        i += 2
                    } else if (next1 == 2 && i + 4 < tokens.size) {
                        val r = tokens[i + 2].toIntOrNull() ?: 0
                        val g = tokens[i + 3].toIntOrNull() ?: 0
                        val b = tokens[i + 4].toIntOrNull() ?: 0
                        val col = TerminalColor.Rgb(r, g, b)
                        currentStyle = when (code) {
                            38 -> currentStyle.copy(fg = col)
                            48 -> currentStyle.copy(bg = col)
                            else -> currentStyle.copy(underlineColor = col)
                        }
                        i += 4
                    }
                }
            }
            i++
        }
    }

    private fun switchToAltBuffer(saveCursor: Boolean) {
        if (useAltBuffer) {
            altBuffer = createGrid(rows, cols)
            altWrapped = BooleanArray(rows)
            cursorRow = 0
            cursorCol = 0
            pendingWrap = false
            return
        }
        if (saveCursor) altBufferEntryCursor = captureCursorState()
        useAltBuffer = true
        altBuffer = createGrid(rows, cols)
        altWrapped = BooleanArray(rows)
        scrollTop = 0
        scrollBottom = rows - 1
        scrollLeft = 0
        scrollRight = cols - 1
        leftRightMarginMode = false
        cursorRow = 0
        cursorCol = 0
        pendingWrap = false
    }

    private fun switchToMainBuffer(restoreCursor: Boolean) {
        if (!useAltBuffer) return
        useAltBuffer = false
        scrollTop = 0
        scrollBottom = rows - 1
        scrollLeft = 0
        scrollRight = cols - 1
        leftRightMarginMode = false
        if (restoreCursor) applyCursorState(altBufferEntryCursor)
        pendingWrap = false
    }

    private fun softResetState() {
        cursorVisible = true
        cursorShapeOverride = null
        cursorBlinkOverride = null
        insertMode = false
        originMode = false
        autoWrapMode = true
        reverseWrapMode = false
        applicationCursorKeys = false
        applicationKeypadMode = false
        scrollTop = 0
        scrollBottom = rows - 1
        scrollLeft = 0
        scrollRight = cols - 1
        leftRightMarginMode = false
        currentStyle = CellStyle()
        charsetG0 = 'B'
        charsetG1 = 'B'
        useG1 = false
        savedMainCursor = SavedCursorState()
        savedAltCursor = SavedCursorState()
        pendingWrap = false
    }

    private fun resetState() {
        useAltBuffer = false
        mainBuffer = createGrid(rows, cols)
        altBuffer = createGrid(rows, cols)
        mainWrapped = BooleanArray(rows)
        altWrapped = BooleanArray(rows)
        cursorRow = 0
        cursorCol = 0
        scrollTop = 0
        scrollBottom = rows - 1
        scrollLeft = 0
        scrollRight = cols - 1
        leftRightMarginMode = false
        tabStops = defaultTabStops(cols)
        currentStyle = CellStyle()
        cursorVisible = true
        cursorShapeOverride = null
        cursorBlinkOverride = null
        reverseVideo = false
        insertMode = false
        newLineMode = false
        originMode = false
        autoWrapMode = true
        reverseWrapMode = false
        bracketedPasteMode = false
        applicationCursorKeys = false
        applicationKeypadMode = false
        mouseReportingMode = 0
        sgrMouseMode = false
        focusReportingEnabled = false
        alternateScrollMode = true
        synchronizedOutputMode = false
        paletteOverrides.clear()
        charsetG0 = 'B'
        charsetG1 = 'B'
        useG1 = false
        savedMainCursor = SavedCursorState()
        savedAltCursor = SavedCursorState()
        altBufferEntryCursor = SavedCursorState()
        pendingWrap = false
    }

    private fun buildSnapshot(): TerminalScreenSnapshot {
        val grid = activeGrid()
        val wrapped = activeWrapped()
        val screenLines = grid.mapIndexed { idx, row ->
            TerminalLineSnapshot(
                id = 1_000_000_000L + idx,
                cells = row.toList(),
                isWrapped = wrapped.getOrElse(idx) { false }
            )
        }
        if (scrollbackDirty) {
            cachedScrollbackList = scrollbackLines.toList()
            scrollbackDirty = false
        }
        return TerminalScreenSnapshot(
            cols = cols,
            rows = rows,
            scrollback = if (useAltBuffer) emptyList() else cachedScrollbackList,
            screen = screenLines,
            cursorRow = cursorRow,
            cursorCol = cursorCol,
            cursorVisible = cursorVisible,
            cursorShapeOverride = cursorShapeOverride,
            cursorBlinkOverride = cursorBlinkOverride,
            isAlternateScreen = useAltBuffer,
            reverseVideo = reverseVideo,
            bracketedPasteMode = bracketedPasteMode,
            applicationCursorKeys = applicationCursorKeys,
            applicationKeypadMode = applicationKeypadMode,
            mouseReportingMode = mouseReportingMode,
            mouseReportingEnabled = mouseReportingMode != 0,
            sgrMouseMode = sgrMouseMode,
            focusReportingEnabled = focusReportingEnabled,
            alternateScrollMode = alternateScrollMode,
            paletteOverrides = if (paletteOverrides.isEmpty()) emptyMap() else HashMap(paletteOverrides),
            title = title,
            currentWorkingDir = currentWorkingDir,
            revision = revision
        )
    }

    private fun emitSnapshot(force: Boolean = false) {
        if (synchronizedOutputMode) {
            val elapsed = System.nanoTime() - syncOutputStartedNanos
            if (elapsed < 120_000_000L) {
                hasPendingChanges = true
                return
            }
            synchronizedOutputMode = false
        }
        val now = System.nanoTime()
        if (!force && (now - lastEmitNanos) < 16_000_000L) {
            hasPendingChanges = true
            return
        }
        lastEmitNanos = now
        hasPendingChanges = false
        revision++
        _snapshot.value = buildSnapshot()
    }

    companion object {
        private val URL_REGEX = Regex("""https?://[^\s<>'"`\]\[(){}]+""")

        fun isSafeHyperlinkUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isEmpty() || trimmed.length > 2048) return false
            if (trimmed.any { it.isISOControl() || it.isWhitespace() }) return false
            val lower = trimmed.lowercase()
            return lower.startsWith("https://") || lower.startsWith("http://")
        }

        fun mapDecSpecialGraphics(ch: Char): Char = when (ch) {
            '`' -> '◆'
            'a' -> '▒'
            'f' -> '°'
            'g' -> '±'
            'j' -> '┘'
            'k' -> '┐'
            'l' -> '┌'
            'm' -> '└'
            'n' -> '┼'
            'o' -> '⎺'
            'p' -> '⎻'
            'q' -> '─'
            'r' -> '⎼'
            's' -> '⎽'
            't' -> '├'
            'u' -> '┤'
            'v' -> '┴'
            'w' -> '┬'
            'x' -> '│'
            'y' -> '≤'
            'z' -> '≥'
            '{' -> 'π'
            '|' -> '≠'
            '}' -> '£'
            '~' -> '·'
            else -> ch
        }

        fun codePointWidth(cp: Int): Int {
            val type = Character.getType(cp)
            if (type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt() ||
                cp == 0x200D || cp == 0xFE0E || cp == 0xFE0F ||
                cp in 0x1F3FB..0x1F3FF
            ) return 0

            // Box-drawing, block elements, geometric shapes, Powerline glyphs are strictly 1 column
            if (cp in 0x2500..0x259F || cp in 0xE0A0..0xE0D4) return 1

            // Emoji & East Asian Wide / Fullwidth ranges
            if (cp >= 0x1F300 ||
                cp in 0x1100..0x115F ||
                cp in 0x2329..0x232A ||
                cp in 0x2600..0x27BF ||
                cp in 0x2E80..0x303E ||
                cp in 0x3041..0x33FF ||
                cp in 0x3400..0x4DBF ||
                cp in 0x4E00..0xA4CF ||
                cp in 0xAC00..0xD7A3 ||
                cp in 0xF900..0xFAFF ||
                cp in 0xFE10..0xFE19 ||
                cp in 0xFE30..0xFE6F ||
                cp in 0xFF00..0xFF60 ||
                cp in 0xFFE0..0xFFE6
            ) return 2

            return 1
        }
    }
}
