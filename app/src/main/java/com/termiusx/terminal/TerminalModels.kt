package com.termiusx.terminal

import androidx.compose.ui.graphics.Color
import com.termiusx.ui.theme.TerminalColorScheme

enum class UnderlineStyle {
    NONE,
    SINGLE,
    DOUBLE,
    CURLY,
    DOTTED,
    DASHED
}

enum class TerminalCursorShape {
    BLOCK,
    UNDERLINE,
    BAR
}

data class CellStyle(
    val fg: TerminalColor = TerminalColor.DefaultFg,
    val bg: TerminalColor = TerminalColor.DefaultBg,
    val bold: Boolean = false,
    val dim: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val underlineStyle: UnderlineStyle = UnderlineStyle.NONE,
    val underlineColor: TerminalColor? = null,
    val inverse: Boolean = false,
    val hidden: Boolean = false,
    val strikethrough: Boolean = false,
    val overline: Boolean = false,
    val blink: Boolean = false,
    val hyperlink: String? = null
)

sealed interface TerminalColor {
    data object DefaultFg : TerminalColor
    data object DefaultBg : TerminalColor
    data class Indexed(val index: Int) : TerminalColor
    data class Rgb(val r: Int, val g: Int, val b: Int) : TerminalColor

    fun resolve(
        scheme: TerminalColorScheme,
        isForeground: Boolean,
        boldBright: Boolean = false,
        paletteOverrides: Map<Int, Color> = emptyMap()
    ): Color {
        return when (this) {
            DefaultFg -> scheme.foreground
            DefaultBg -> scheme.background
            is Indexed -> {
                val idx = if (boldBright && isForeground && index in 0..7) index + 8 else index
                paletteOverrides[idx] ?: xterm256Color(idx, scheme)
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
 * Terminal cell supporting full Unicode grapheme clusters (surrogate pairs, ZWJ emoji,
 * variation selectors, CJK wide chars, OSC 8 hyperlinks, and ITU T.416 undercurl).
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
    val cells: List<TerminalCell>,
    val isWrapped: Boolean = false
) {
    fun plainText(): String = buildString(cells.size) {
        cells.forEach { cell ->
            if (cell.width > 0) append(cell.text)
        }
    }.trimEnd()
}

data class TerminalPoint(
    val absoluteLine: Int,
    val col: Int
) : Comparable<TerminalPoint> {
    override fun compareTo(other: TerminalPoint): Int {
        val lineCmp = absoluteLine.compareTo(other.absoluteLine)
        return if (lineCmp != 0) lineCmp else col.compareTo(other.col)
    }
}

data class TerminalSelection(
    val start: TerminalPoint,
    val end: TerminalPoint
) {
    val normalizedStart: TerminalPoint get() = if (start <= end) start else end
    val normalizedEnd: TerminalPoint get() = if (start <= end) end else start

    fun contains(absoluteLine: Int, col: Int): Boolean {
        val s = normalizedStart
        val e = normalizedEnd
        if (absoluteLine < s.absoluteLine || absoluteLine > e.absoluteLine) return false
        if (s.absoluteLine == e.absoluteLine) return col in s.col..e.col
        return when (absoluteLine) {
            s.absoluteLine -> col >= s.col
            e.absoluteLine -> col <= e.col
            else -> true
        }
    }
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
    val cursorShapeOverride: TerminalCursorShape? = null,
    val cursorBlinkOverride: Boolean? = null,
    val isAlternateScreen: Boolean,
    val reverseVideo: Boolean = false,
    val bracketedPasteMode: Boolean,
    val applicationCursorKeys: Boolean,
    val applicationKeypadMode: Boolean,
    val mouseReportingMode: Int = 0,
    val mouseReportingEnabled: Boolean,
    val sgrMouseMode: Boolean,
    val focusReportingEnabled: Boolean,
    val alternateScrollMode: Boolean = true,
    val paletteOverrides: Map<Int, Color> = emptyMap(),
    val title: String,
    val currentWorkingDir: String?,
    val revision: Long
)
