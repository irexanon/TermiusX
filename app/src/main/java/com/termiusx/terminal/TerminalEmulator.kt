package com.termiusx.terminal

import androidx.compose.ui.graphics.Color
import com.termiusx.ui.theme.TerminalColorScheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction

data class CellStyle(
    val fg: TerminalColor = TerminalColor.DefaultFg,
    val bg: TerminalColor = TerminalColor.DefaultBg,
    val bold: Boolean = false,
    val dim: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val inverse: Boolean = false,
    val strikethrough: Boolean = false
)

sealed interface TerminalColor {
    data object DefaultFg : TerminalColor
    data object DefaultBg : TerminalColor
    data class Indexed(val index: Int) : TerminalColor
    data class Rgb(val r: Int, val g: Int, val b: Int) : TerminalColor

    fun resolve(scheme: TerminalColorScheme, isForeground: Boolean, boldBright: Boolean = false): Color {
        return when (this) {
            DefaultFg -> scheme.foreground
            DefaultBg -> scheme.background
            is Indexed -> {
                val idx = if (boldBright && isForeground && index in 0..7) index + 8 else index
                xterm256Color(idx, scheme)
            }
            is Rgb -> Color(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
        }
    }
}

fun xterm256Color(index: Int, scheme: TerminalColorScheme): Color {
    if (index in 0..15) return scheme.ansiColors[index]
    if (index in 16..231) {
        val n = index - 16
        val r = n / 36
        val g = (n % 36) / 6
        val b = n % 6
        val steps = intArrayOf(0, 95, 135, 175, 215, 255)
        return Color(steps[r], steps[g], steps[b])
    }
    if (index in 232..255) {
        val gray = 8 + (index - 232) * 10
        return Color(gray, gray, gray)
    }
    return scheme.foreground
}

/**
 * Terminal cell supporting full Unicode codepoints (surrogate pairs, emoji, CJK wide chars).
 * width = 1 (standard), 2 (wide CJK/emoji), 0 (trailing continuation cell for a width-2 glyph).
 */
data class TerminalCell(
    val text: String = " ",
    val style: CellStyle = CellStyle(),
    val width: Int = 1
) {
    val char: Char get() = text.firstOrNull() ?: ' '
}

data class TerminalLineSnapshot(
    val id: Long,
    val cells: List<TerminalCell>
) {
    fun plainText(): String = buildString(cells.size) {
        cells.forEach { cell ->
            if (cell.width > 0) append(cell.text)
        }
    }.trimEnd()
}

data class TerminalSearchMatch(
    val absoluteLineIndex: Int,
    val startCharIndex: Int,
    val length: Int,
    val preview: String
)

data class TerminalScreenSnapshot(
    val cols: Int,
    val rows: Int,
    val scrollback: List<TerminalLineSnapshot>,
    val screen: List<TerminalLineSnapshot>,
    val cursorRow: Int,
    val cursorCol: Int,
    val cursorVisible: Boolean,
    val isAlternateScreen: Boolean,
    val bracketedPasteMode: Boolean,
    val applicationCursorKeys: Boolean,
    val mouseReportingEnabled: Boolean,
    val sgrMouseMode: Boolean,
    val title: String,
    val currentWorkingDir: String?,
    val revision: Long
)

class TerminalEmulator(
    initialCols: Int = 80,
    initialRows: Int = 24,
    private val maxScrollback: Int = 4000,
    private val onBell: () -> Unit = {},
    private val onTitleChange: (String) -> Unit = {},
    private val onCwdChange: (String) -> Unit = {},
    private val onTranscriptLine: (String) -> Unit = {},
    private val onDeviceResponse: (ByteArray) -> Unit = {}
) {
    private var cols = initialCols.coerceAtLeast(20)
    private var rows = initialRows.coerceAtLeast(8)
    private var mainBuffer = createGrid(rows, cols)
    private var altBuffer = createGrid(rows, cols)
    private var useAltBuffer = false

    private val scrollbackLines = ArrayDeque<TerminalLineSnapshot>()
    private var cachedScrollbackList: List<TerminalLineSnapshot> = emptyList()
    private var scrollbackDirty = false
    private var nextLineId = 1L

    private var cursorRow = 0
    private var cursorCol = 0
    private var savedMainCursorRow = 0
    private var savedMainCursorCol = 0
    private var savedCursorStyle = CellStyle()
    private var cursorVisible = true
    private var pendingWrap = false

    private var scrollTop = 0
    private var scrollBottom = rows - 1

    private var currentStyle = CellStyle()
    private var title = ""
    private var currentWorkingDir: String? = null
    private var revision = 0L

    // DEC private modes
    private var bracketedPasteMode = false
    private var applicationCursorKeys = false
    private var mouseReportingMode = 0
    private var sgrMouseMode = false

    // Burst output frame coalescing (~60fps)
    private var lastEmitNanos = 0L
    @Volatile
    private var hasPendingChanges = false

    private enum class ParserState {
        GROUND, ESCAPE, CSI, OSC, OSC_ESC, CHARSET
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
    fun isMouseReportingEnabled(): Boolean = mouseReportingMode != 0
    fun isSgrMouseMode(): Boolean = sgrMouseMode

    private fun activeGrid(): Array<Array<TerminalCell>> = if (useAltBuffer) altBuffer else mainBuffer

    private fun createGrid(r: Int, c: Int): Array<Array<TerminalCell>> =
        Array(r) { Array(c) { TerminalCell() } }

    @Synchronized
    fun resize(newCols: Int, newRows: Int) {
        val targetCols = newCols.coerceIn(20, 240)
        val targetRows = newRows.coerceIn(8, 120)
        if (targetCols == cols && targetRows == rows) return

        var shiftUp = 0
        if (!useAltBuffer && targetRows < rows && cursorRow >= targetRows) {
            shiftUp = cursorRow - targetRows + 1
            for (r in 0 until shiftUp) {
                pushScrollback(TerminalLineSnapshot(nextLineId++, mainBuffer[r].take(targetCols)))
            }
        }

        mainBuffer = resizeGrid(mainBuffer, targetRows, targetCols, shiftUp)
        altBuffer = resizeGrid(altBuffer, targetRows, targetCols, 0)
        cols = targetCols
        rows = targetRows
        scrollTop = 0
        scrollBottom = rows - 1
        cursorRow = (cursorRow - shiftUp).coerceIn(0, rows - 1)
        cursorCol = cursorCol.coerceIn(0, cols - 1)
        pendingWrap = false
        emitSnapshot(force = true)
    }

    private fun pushScrollback(line: TerminalLineSnapshot) {
        scrollbackLines.addLast(line)
        while (scrollbackLines.size > maxScrollback) {
            scrollbackLines.removeFirst()
        }
        scrollbackDirty = true
    }

    private fun resizeGrid(
        old: Array<Array<TerminalCell>>,
        newRows: Int,
        newCols: Int,
        rowOffset: Int = 0
    ): Array<Array<TerminalCell>> {
        val next = createGrid(newRows, newCols)
        val availableRows = (old.size - rowOffset).coerceAtLeast(0)
        val copyRows = minOf(availableRows, newRows)
        for (r in 0 until copyRows) {
            val srcRow = old[r + rowOffset]
            val copyCols = minOf(srcRow.size, newCols)
            for (c in 0 until copyCols) {
                next[r][c] = srcRow[c]
            }
        }
        return next
    }

    /**
     * Feeds raw bytes from SSH/Telnet/Local stream. Uses 16ms frame coalescing during heavy burst output.
     */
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
        if (hasPendingChanges) {
            emitSnapshot(force = true)
        }
    }

    @Synchronized
    fun feedLocalText(text: String) {
        text.forEach { ch ->
            if (ch == '\n') {
                processUtf16Char('\r')
                processUtf16Char('\n')
            } else {
                processUtf16Char(ch)
            }
        }
        emitSnapshot(force = true)
    }

    @Synchronized
    fun clearScrollbackAndScreen() {
        scrollbackLines.clear()
        scrollbackDirty = true
        mainBuffer = createGrid(rows, cols)
        altBuffer = createGrid(rows, cols)
        cursorRow = 0
        cursorCol = 0
        pendingWrap = false
        emitSnapshot(force = true)
    }

    @Synchronized
    fun fullTranscriptText(): String = buildString {
        scrollbackLines.forEach { appendLine(it.plainText()) }
        activeGrid().forEach { row ->
            val txt = buildString {
                row.forEach { if (it.width > 0) append(it.text) }
            }.trimEnd()
            if (txt.isNotEmpty()) appendLine(txt)
        }
    }

    @Synchronized
    fun searchLines(query: String): List<TerminalSearchMatch> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        val snap = _snapshot.value
        val combined = snap.scrollback + snap.screen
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

    private fun processUtf16Char(ch: Char) {
        val pending = pendingHighSurrogate
        if (pending != null) {
            pendingHighSurrogate = null
            if (Character.isLowSurrogate(ch)) {
                val cp = Character.toCodePoint(pending, ch)
                val glyph = String(charArrayOf(pending, ch))
                if (parserState == ParserState.GROUND) {
                    writePrintableGlyph(glyph, codePointWidth(cp))
                } else if (parserState == ParserState.OSC) {
                    oscBuffer.append(glyph)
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

    private fun processSingleChar(ch: Char) {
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
                    oscBuffer.append('\u001B').append(ch)
                    parserState = ParserState.OSC
                }
            }
            ParserState.CHARSET -> {
                parserState = ParserState.GROUND
            }
        }
    }

    private fun handleGroundChar(ch: Char) {
        when (ch) {
            '\u0007' -> onBell()
            '\u0008' -> {
                pendingWrap = false
                if (cursorCol > 0) cursorCol--
            }
            '\t' -> {
                pendingWrap = false
                val nextStop = ((cursorCol / 8) + 1) * 8
                cursorCol = minOf(cols - 1, nextStop)
            }
            '\n', '\u000B', '\u000C' -> {
                pendingWrap = false
                lineFeed()
            }
            '\r' -> {
                pendingWrap = false
                cursorCol = 0
            }
            '\u001B' -> parserState = ParserState.ESCAPE
            '\u0000', '\u000E', '\u000F' -> Unit
            else -> {
                val code = ch.code
                if (code >= 0x20) {
                    val w = codePointWidth(code)
                    if (w == 0) {
                        // Combining mark: attach to previous cell if available
                        attachCombiningChar(ch)
                    } else {
                        writePrintableGlyph(ch.toString(), w)
                    }
                }
            }
        }
    }

    private fun attachCombiningChar(ch: Char) {
        val grid = activeGrid()
        val prevCol = (cursorCol - 1).coerceAtLeast(0)
        if (cursorRow in 0 until rows && prevCol in 0 until cols) {
            val targetCol = if (grid[cursorRow][prevCol].width == 0 && prevCol > 0) prevCol - 1 else prevCol
            val prev = grid[cursorRow][targetCol]
            if (prev.text.length < 8) {
                grid[cursorRow][targetCol] = prev.copy(text = prev.text + ch)
            }
        }
    }

    private fun writePrintableGlyph(glyph: String, glyphWidth: Int) {
        val w = glyphWidth.coerceIn(1, 2)
        if (pendingWrap || (w == 2 && cursorCol == cols - 1)) {
            cursorCol = 0
            lineFeed()
            pendingWrap = false
        }
        val grid = activeGrid()
        if (cursorRow in 0 until rows && cursorCol in 0 until cols) {
            // Clear broken half of overwritten wide char
            if (grid[cursorRow][cursorCol].width == 0 && cursorCol > 0) {
                grid[cursorRow][cursorCol - 1] = TerminalCell(" ", currentStyle)
            }
            if (grid[cursorRow][cursorCol].width == 2 && cursorCol + 1 < cols) {
                grid[cursorRow][cursorCol + 1] = TerminalCell(" ", currentStyle)
            }
            grid[cursorRow][cursorCol] = TerminalCell(glyph, currentStyle, width = w)
            if (w == 2 && cursorCol + 1 < cols) {
                grid[cursorRow][cursorCol + 1] = TerminalCell("", currentStyle, width = 0)
            }
        }
        if (cursorCol + w >= cols) {
            cursorCol = cols - 1
            pendingWrap = true
        } else {
            cursorCol += w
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
        val n = count.coerceAtLeast(1)
        repeat(n) {
            if (!useAltBuffer && scrollTop == 0 && scrollBottom == rows - 1) {
                val evicted = TerminalLineSnapshot(nextLineId++, grid[0].toList())
                pushScrollback(evicted)
                val plain = evicted.plainText()
                if (plain.isNotBlank()) onTranscriptLine(plain)
            }
            for (r in scrollTop until scrollBottom) {
                grid[r] = grid[r + 1]
            }
            grid[scrollBottom] = Array(cols) { TerminalCell(" ", currentStyle.copy(inverse = false)) }
        }
    }

    private fun scrollDown(count: Int) {
        val grid = activeGrid()
        val n = count.coerceAtLeast(1)
        repeat(n) {
            for (r in scrollBottom downTo (scrollTop + 1)) {
                grid[r] = grid[r - 1]
            }
            grid[scrollTop] = Array(cols) { TerminalCell(" ", currentStyle.copy(inverse = false)) }
        }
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
            '(', ')', '*', '+' -> parserState = ParserState.CHARSET
            '7' -> {
                savedMainCursorRow = cursorRow
                savedMainCursorCol = cursorCol
                savedCursorStyle = currentStyle
                parserState = ParserState.GROUND
            }
            '8' -> {
                cursorRow = savedMainCursorRow.coerceIn(0, rows - 1)
                cursorCol = savedMainCursorCol.coerceIn(0, cols - 1)
                currentStyle = savedCursorStyle
                pendingWrap = false
                parserState = ParserState.GROUND
            }
            'D' -> {
                lineFeed()
                parserState = ParserState.GROUND
            }
            'E' -> {
                cursorCol = 0
                lineFeed()
                parserState = ParserState.GROUND
            }
            'M' -> {
                reverseIndex()
                parserState = ParserState.GROUND
            }
            'c' -> {
                resetState()
                parserState = ParserState.GROUND
            }
            else -> parserState = ParserState.GROUND
        }
    }

    private fun handleCsiChar(ch: Char) {
        if (ch.code in 0x40..0x7E) {
            executeCsi(csiBuffer.toString(), ch)
            parserState = ParserState.GROUND
        } else {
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
            else -> if (oscBuffer.length < 2048) oscBuffer.append(ch)
        }
    }

    private fun finishOsc() {
        val raw = oscBuffer.toString()
        val sep = raw.indexOf(';')
        if (sep > 0) {
            val code = raw.substring(0, sep).toIntOrNull()
            val payload = raw.substring(sep + 1)
            when (code) {
                0, 2 -> {
                    title = payload
                    onTitleChange(payload)
                }
                7 -> {
                    // OSC 7: file://hostname/path/to/cwd
                    val extracted = extractOsc7Path(payload)
                    if (!extracted.isNullOrBlank()) {
                        currentWorkingDir = extracted
                        onCwdChange(extracted)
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
        val encoded = withoutScheme.substring(slashIdx)
        return runCatching { java.net.URLDecoder.decode(encoded, "UTF-8") }.getOrDefault(encoded)
    }

    private fun executeCsi(rawParams: String, finalChar: Char) {
        val isPrivate = rawParams.startsWith("?")
        val clean = rawParams.trimStart('?', '>', '!')
        val params = if (clean.isEmpty()) emptyList() else clean.split(';').map { it.toIntOrNull() ?: 0 }

        fun param(index: Int, default: Int): Int {
            val v = params.getOrNull(index) ?: 0
            return if (v == 0) default else v
        }

        if (isPrivate) {
            when (finalChar) {
                'h' -> params.forEach { mode ->
                    when (mode) {
                        1 -> applicationCursorKeys = true
                        25 -> cursorVisible = true
                        47, 1047, 1049 -> switchToAltBuffer(saveCursor = mode == 1049)
                        1000, 1002, 1003 -> mouseReportingMode = mode
                        1006 -> sgrMouseMode = true
                        2004 -> bracketedPasteMode = true
                    }
                }
                'l' -> params.forEach { mode ->
                    when (mode) {
                        1 -> applicationCursorKeys = false
                        25 -> cursorVisible = false
                        47, 1047, 1049 -> switchToMainBuffer(restoreCursor = mode == 1049)
                        1000, 1002, 1003 -> mouseReportingMode = 0
                        1006 -> sgrMouseMode = false
                        2004 -> bracketedPasteMode = false
                    }
                }
            }
            return
        }

        val grid = activeGrid()
        when (finalChar) {
            'A' -> {
                pendingWrap = false
                cursorRow = (cursorRow - param(0, 1)).coerceAtLeast(scrollTop)
            }
            'B' -> {
                pendingWrap = false
                cursorRow = (cursorRow + param(0, 1)).coerceAtMost(scrollBottom)
            }
            'C' -> {
                pendingWrap = false
                cursorCol = (cursorCol + param(0, 1)).coerceAtMost(cols - 1)
            }
            'D' -> {
                pendingWrap = false
                cursorCol = (cursorCol - param(0, 1)).coerceAtLeast(0)
            }
            'E' -> {
                pendingWrap = false
                cursorRow = (cursorRow + param(0, 1)).coerceAtMost(scrollBottom)
                cursorCol = 0
            }
            'F' -> {
                pendingWrap = false
                cursorRow = (cursorRow - param(0, 1)).coerceAtLeast(scrollTop)
                cursorCol = 0
            }
            'G', '`' -> {
                pendingWrap = false
                cursorCol = (param(0, 1) - 1).coerceIn(0, cols - 1)
            }
            'd' -> {
                pendingWrap = false
                cursorRow = (param(0, 1) - 1).coerceIn(0, rows - 1)
            }
            'H', 'f' -> {
                pendingWrap = false
                val targetRow = (param(0, 1) - 1).coerceIn(0, rows - 1)
                val targetCol = (param(1, 1) - 1).coerceIn(0, cols - 1)
                cursorRow = targetRow
                cursorCol = targetCol
            }
            'J' -> {
                val mode = params.firstOrNull() ?: 0
                val blank = TerminalCell(" ", currentStyle.copy(inverse = false))
                when (mode) {
                    0 -> {
                        for (c in cursorCol until cols) grid[cursorRow][c] = blank
                        for (r in (cursorRow + 1) until rows) grid[r] = Array(cols) { blank }
                    }
                    1 -> {
                        for (r in 0 until cursorRow) grid[r] = Array(cols) { blank }
                        for (c in 0..cursorCol) grid[cursorRow][c] = blank
                    }
                    2, 3 -> {
                        for (r in 0 until rows) grid[r] = Array(cols) { blank }
                        if (mode == 3) {
                            scrollbackLines.clear()
                            scrollbackDirty = true
                        }
                    }
                }
            }
            'K' -> {
                val mode = params.firstOrNull() ?: 0
                val blank = TerminalCell(" ", currentStyle.copy(inverse = false))
                when (mode) {
                    0 -> for (c in cursorCol until cols) grid[cursorRow][c] = blank
                    1 -> for (c in 0..cursorCol) grid[cursorRow][c] = blank
                    2 -> grid[cursorRow] = Array(cols) { blank }
                }
            }
            'L' -> {
                val n = param(0, 1)
                repeat(n) {
                    for (r in scrollBottom downTo (cursorRow + 1)) {
                        grid[r] = grid[r - 1]
                    }
                    grid[cursorRow] = Array(cols) { TerminalCell() }
                }
            }
            'M' -> {
                val n = param(0, 1)
                repeat(n) {
                    for (r in cursorRow until scrollBottom) {
                        grid[r] = grid[r + 1]
                    }
                    grid[scrollBottom] = Array(cols) { TerminalCell() }
                }
            }
            '@' -> {
                val n = param(0, 1)
                val row = grid[cursorRow]
                for (c in (cols - 1) downTo (cursorCol + n)) {
                    row[c] = row[c - n]
                }
                for (c in cursorCol until minOf(cols, cursorCol + n)) {
                    row[c] = TerminalCell(" ", currentStyle.copy(inverse = false))
                }
            }
            'P' -> {
                val n = param(0, 1)
                val row = grid[cursorRow]
                for (c in cursorCol until (cols - n)) {
                    row[c] = row[c + n]
                }
                for (c in maxOf(cursorCol, cols - n) until cols) {
                    row[c] = TerminalCell(" ", currentStyle.copy(inverse = false))
                }
            }
            'X' -> {
                val n = param(0, 1)
                val blank = TerminalCell(" ", currentStyle.copy(inverse = false))
                for (c in cursorCol until minOf(cols, cursorCol + n)) {
                    grid[cursorRow][c] = blank
                }
            }
            'S' -> scrollUp(param(0, 1))
            'T' -> scrollDown(param(0, 1))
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
                cursorRow = 0
                cursorCol = 0
                pendingWrap = false
            }
            's' -> {
                savedMainCursorRow = cursorRow
                savedMainCursorCol = cursorCol
            }
            'u' -> {
                cursorRow = savedMainCursorRow.coerceIn(0, rows - 1)
                cursorCol = savedMainCursorCol.coerceIn(0, cols - 1)
            }
            'n' -> {
                when (params.firstOrNull()) {
                    5 -> onDeviceResponse("\u001B[0n".toByteArray(Charsets.US_ASCII))
                    6 -> onDeviceResponse("\u001B[${cursorRow + 1};${cursorCol + 1}R".toByteArray(Charsets.US_ASCII))
                }
            }
            'c' -> {
                onDeviceResponse("\u001B[?1;2c".toByteArray(Charsets.US_ASCII))
            }
            'm' -> applySgr(if (params.isEmpty()) listOf(0) else params)
        }
    }

    private fun applySgr(codes: List<Int>) {
        var i = 0
        while (i < codes.size) {
            when (val code = codes[i]) {
                0 -> currentStyle = CellStyle()
                1 -> currentStyle = currentStyle.copy(bold = true)
                2 -> currentStyle = currentStyle.copy(dim = true)
                3 -> currentStyle = currentStyle.copy(italic = true)
                4 -> currentStyle = currentStyle.copy(underline = true)
                7 -> currentStyle = currentStyle.copy(inverse = true)
                9 -> currentStyle = currentStyle.copy(strikethrough = true)
                21, 22 -> currentStyle = currentStyle.copy(bold = false, dim = false)
                23 -> currentStyle = currentStyle.copy(italic = false)
                24 -> currentStyle = currentStyle.copy(underline = false)
                27 -> currentStyle = currentStyle.copy(inverse = false)
                29 -> currentStyle = currentStyle.copy(strikethrough = false)
                in 30..37 -> currentStyle = currentStyle.copy(fg = TerminalColor.Indexed(code - 30))
                39 -> currentStyle = currentStyle.copy(fg = TerminalColor.DefaultFg)
                in 40..47 -> currentStyle = currentStyle.copy(bg = TerminalColor.Indexed(code - 40))
                49 -> currentStyle = currentStyle.copy(bg = TerminalColor.DefaultBg)
                in 90..97 -> currentStyle = currentStyle.copy(fg = TerminalColor.Indexed(code - 90 + 8))
                in 100..107 -> currentStyle = currentStyle.copy(bg = TerminalColor.Indexed(code - 100 + 8))
                38 -> {
                    if (i + 2 < codes.size && codes[i + 1] == 5) {
                        currentStyle = currentStyle.copy(fg = TerminalColor.Indexed(codes[i + 2]))
                        i += 2
                    } else if (i + 4 < codes.size && codes[i + 1] == 2) {
                        currentStyle = currentStyle.copy(
                            fg = TerminalColor.Rgb(codes[i + 2], codes[i + 3], codes[i + 4])
                        )
                        i += 4
                    }
                }
                48 -> {
                    if (i + 2 < codes.size && codes[i + 1] == 5) {
                        currentStyle = currentStyle.copy(bg = TerminalColor.Indexed(codes[i + 2]))
                        i += 2
                    } else if (i + 4 < codes.size && codes[i + 1] == 2) {
                        currentStyle = currentStyle.copy(
                            bg = TerminalColor.Rgb(codes[i + 2], codes[i + 3], codes[i + 4])
                        )
                        i += 4
                    }
                }
            }
            i++
        }
    }

    private fun switchToAltBuffer(saveCursor: Boolean) {
        if (saveCursor) {
            savedMainCursorRow = cursorRow
            savedMainCursorCol = cursorCol
            savedCursorStyle = currentStyle
        }
        useAltBuffer = true
        altBuffer = createGrid(rows, cols)
        cursorRow = 0
        cursorCol = 0
        pendingWrap = false
    }

    private fun switchToMainBuffer(restoreCursor: Boolean) {
        useAltBuffer = false
        if (restoreCursor) {
            cursorRow = savedMainCursorRow.coerceIn(0, rows - 1)
            cursorCol = savedMainCursorCol.coerceIn(0, cols - 1)
            currentStyle = savedCursorStyle
        }
        pendingWrap = false
    }

    private fun resetState() {
        useAltBuffer = false
        mainBuffer = createGrid(rows, cols)
        altBuffer = createGrid(rows, cols)
        cursorRow = 0
        cursorCol = 0
        scrollTop = 0
        scrollBottom = rows - 1
        currentStyle = CellStyle()
        cursorVisible = true
        bracketedPasteMode = false
        applicationCursorKeys = false
        mouseReportingMode = 0
        sgrMouseMode = false
        pendingWrap = false
    }

    private fun buildSnapshot(): TerminalScreenSnapshot {
        val grid = activeGrid()
        val screenLines = grid.mapIndexed { idx, row ->
            TerminalLineSnapshot(
                id = 1_000_000_000L + idx,
                cells = row.toList()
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
            isAlternateScreen = useAltBuffer,
            bracketedPasteMode = bracketedPasteMode,
            applicationCursorKeys = applicationCursorKeys,
            mouseReportingEnabled = mouseReportingMode != 0,
            sgrMouseMode = sgrMouseMode,
            title = title,
            currentWorkingDir = currentWorkingDir,
            revision = revision
        )
    }

    private fun emitSnapshot(force: Boolean = false) {
        val now = System.nanoTime()
        // 16ms frame coalescing prevents GC & Compose recomposition storms during heavy burst output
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
        fun codePointWidth(cp: Int): Int {
            // Combining marks & zero-width joiners
            val type = Character.getType(cp)
            if (type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt() ||
                cp == 0x200D || cp == 0xFE0E || cp == 0xFE0F
            ) return 0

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
