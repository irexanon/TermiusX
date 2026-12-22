package com.termiusx.ui.terminal

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import com.termiusx.terminal.UnderlineStyle
import kotlin.math.sin

/**
 * Pixel-exact vector painter for Box Drawing (U+2500..U+257F), Block Elements (U+2580..U+259F),
 * Powerline separators (U+E0B0..U+E0B3), and ITU T.416 underline styles (single, double, curly,
 * dotted, dashed). Prevents font-metric gaps in tmux, htop, btop, neovim, lazygit, and starship.
 */
internal object TerminalGlyphPainter {
    private val path = Path()
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.SQUARE
        strokeJoin = Paint.Join.MITER
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val decorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    /**
     * Draws a crisp vector glyph if [ch] is a box-drawing, block-element, or Powerline glyph.
     * Returns true if drawn natively, false to fall back to font glyph rendering.
     */
    fun drawCustomGlyph(
        canvas: Canvas,
        ch: Char,
        left: Float,
        top: Float,
        cellW: Float,
        cellH: Float,
        color: Int
    ): Boolean {
        val code = ch.code
        if (code in 0x2500..0x257F) {
            return drawBoxDrawing(canvas, ch, left, top, cellW, cellH, color)
        }
        if (code in 0x2580..0x259F) {
            return drawBlockElement(canvas, ch, left, top, cellW, cellH, color)
        }
        if (code in 0xE0B0..0xE0B3) {
            return drawPowerline(canvas, ch, left, top, cellW, cellH, color)
        }
        return false
    }

    private fun drawBoxDrawing(
        canvas: Canvas,
        ch: Char,
        left: Float,
        top: Float,
        cellW: Float,
        cellH: Float,
        color: Int
    ): Boolean {
        val cx = left + cellW * 0.5f
        val cy = top + cellH * 0.5f
        val right = left + cellW
        val bottom = top + cellH
        val thin = (cellW * 0.11f).coerceAtLeast(1.4f)
        val thick = (thin * 2.1f).coerceAtLeast(2.6f)
        val dOff = (thin * 1.35f).coerceAtLeast(1.8f)

        strokePaint.color = color
        strokePaint.pathEffect = null

        fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = thin) {
            strokePaint.strokeWidth = w
            canvas.drawLine(x1, y1, x2, y2, strokePaint)
        }

        when (ch) {
            '─' -> line(left, cy, right, cy)
            '━' -> line(left, cy, right, cy, thick)
            '│' -> line(cx, top, cx, bottom)
            '┃' -> line(cx, top, cx, bottom, thick)
            '┌', '╭' -> {
                line(cx, cy, right, cy)
                line(cx, cy, cx, bottom)
            }
            '┐', '╮' -> {
                line(left, cy, cx, cy)
                line(cx, cy, cx, bottom)
            }
            '└', '╰' -> {
                line(cx, top, cx, cy)
                line(cx, cy, right, cy)
            }
            '┘', '╯' -> {
                line(cx, top, cx, cy)
                line(left, cy, cx, cy)
            }
            '┏' -> {
                line(cx, cy, right, cy, thick)
                line(cx, cy, cx, bottom, thick)
            }
            '┓' -> {
                line(left, cy, cx, cy, thick)
                line(cx, cy, cx, bottom, thick)
            }
            '┗' -> {
                line(cx, top, cx, cy, thick)
                line(cx, cy, right, cy, thick)
            }
            '┛' -> {
                line(cx, top, cx, cy, thick)
                line(left, cy, cx, cy, thick)
            }
            '├' -> {
                line(cx, top, cx, bottom)
                line(cx, cy, right, cy)
            }
            '┤' -> {
                line(cx, top, cx, bottom)
                line(left, cy, cx, cy)
            }
            '┬' -> {
                line(left, cy, right, cy)
                line(cx, cy, cx, bottom)
            }
            '┴' -> {
                line(left, cy, right, cy)
                line(cx, top, cx, cy)
            }
            '┼' -> {
                line(left, cy, right, cy)
                line(cx, top, cx, bottom)
            }
            '┣' -> {
                line(cx, top, cx, bottom, thick)
                line(cx, cy, right, cy, thick)
            }
            '┫' -> {
                line(cx, top, cx, bottom, thick)
                line(left, cy, cx, cy, thick)
            }
            '┳' -> {
                line(left, cy, right, cy, thick)
                line(cx, cy, cx, bottom, thick)
            }
            '┻' -> {
                line(left, cy, right, cy, thick)
                line(cx, top, cx, cy, thick)
            }
            '╋' -> {
                line(left, cy, right, cy, thick)
                line(cx, top, cx, bottom, thick)
            }
            '═' -> {
                line(left, cy - dOff, right, cy - dOff)
                line(left, cy + dOff, right, cy + dOff)
            }
            '║' -> {
                line(cx - dOff, top, cx - dOff, bottom)
                line(cx + dOff, top, cx + dOff, bottom)
            }
            '╔' -> {
                line(cx - dOff, cy - dOff, right, cy - dOff)
                line(cx - dOff, cy - dOff, cx - dOff, bottom)
                line(cx + dOff, cy + dOff, right, cy + dOff)
                line(cx + dOff, cy + dOff, cx + dOff, bottom)
            }
            '╗' -> {
                line(left, cy - dOff, cx + dOff, cy - dOff)
                line(cx + dOff, cy - dOff, cx + dOff, bottom)
                line(left, cy + dOff, cx - dOff, cy + dOff)
                line(cx - dOff, cy + dOff, cx - dOff, bottom)
            }
            '╚' -> {
                line(cx - dOff, top, cx - dOff, cy + dOff)
                line(cx - dOff, cy + dOff, right, cy + dOff)
                line(cx + dOff, top, cx + dOff, cy - dOff)
                line(cx + dOff, cy - dOff, right, cy - dOff)
            }
            '╝' -> {
                line(cx + dOff, top, cx + dOff, cy + dOff)
                line(left, cy + dOff, cx + dOff, cy + dOff)
                line(cx - dOff, top, cx - dOff, cy - dOff)
                line(left, cy - dOff, cx - dOff, cy - dOff)
            }
            '╠' -> {
                line(cx - dOff, top, cx - dOff, bottom)
                line(cx + dOff, top, cx + dOff, cy - dOff)
                line(cx + dOff, cy - dOff, right, cy - dOff)
                line(cx + dOff, cy + dOff, right, cy + dOff)
                line(cx + dOff, cy + dOff, cx + dOff, bottom)
            }
            '╣' -> {
                line(cx + dOff, top, cx + dOff, bottom)
                line(cx - dOff, top, cx - dOff, cy - dOff)
                line(left, cy - dOff, cx - dOff, cy - dOff)
                line(left, cy + dOff, cx - dOff, cy + dOff)
                line(cx - dOff, cy + dOff, cx - dOff, bottom)
            }
            '╦' -> {
                line(left, cy - dOff, right, cy - dOff)
                line(left, cy + dOff, cx - dOff, cy + dOff)
                line(cx - dOff, cy + dOff, cx - dOff, bottom)
                line(cx + dOff, cy + dOff, right, cy + dOff)
                line(cx + dOff, cy + dOff, cx + dOff, bottom)
            }
            '╩' -> {
                line(left, cy + dOff, right, cy + dOff)
                line(left, cy - dOff, cx - dOff, cy - dOff)
                line(cx - dOff, top, cx - dOff, cy - dOff)
                line(cx + dOff, cy - dOff, right, cy - dOff)
                line(cx + dOff, top, cx + dOff, cy - dOff)
            }
            '╬' -> {
                line(cx - dOff, top, cx - dOff, cy - dOff)
                line(left, cy - dOff, cx - dOff, cy - dOff)
                line(cx + dOff, top, cx + dOff, cy - dOff)
                line(cx + dOff, cy - dOff, right, cy - dOff)
                line(left, cy + dOff, cx - dOff, cy + dOff)
                line(cx - dOff, cy + dOff, cx - dOff, bottom)
                line(cx + dOff, cy + dOff, right, cy + dOff)
                line(cx + dOff, cy + dOff, cx + dOff, bottom)
            }
            '╴' -> line(left, cy, cx, cy)
            '╵' -> line(cx, top, cx, cy)
            '╶' -> line(cx, cy, right, cy)
            '╷' -> line(cx, cy, cx, bottom)
            '┄', '┈' -> {
                strokePaint.pathEffect = DashPathEffect(floatArrayOf(cellW * 0.22f, cellW * 0.14f), 0f)
                line(left, cy, right, cy)
                strokePaint.pathEffect = null
            }
            '┆', '┊' -> {
                strokePaint.pathEffect = DashPathEffect(floatArrayOf(cellH * 0.18f, cellH * 0.12f), 0f)
                line(cx, top, cx, bottom)
                strokePaint.pathEffect = null
            }
            else -> return false
        }
        return true
    }

    private fun drawBlockElement(
        canvas: Canvas,
        ch: Char,
        left: Float,
        top: Float,
        cellW: Float,
        cellH: Float,
        color: Int
    ): Boolean {
        val right = left + cellW
        val bottom = top + cellH
        fillPaint.color = color
        fillPaint.alpha = (color ushr 24) and 0xFF

        when (ch) {
            '▀' -> canvas.drawRect(left, top, right, top + cellH * 0.5f, fillPaint)
            '▄' -> canvas.drawRect(left, top + cellH * 0.5f, right, bottom, fillPaint)
            '█' -> canvas.drawRect(left, top, right, bottom, fillPaint)
            '▌' -> canvas.drawRect(left, top, left + cellW * 0.5f, bottom, fillPaint)
            '▐' -> canvas.drawRect(left + cellW * 0.5f, top, right, bottom, fillPaint)
            '▁' -> canvas.drawRect(left, bottom - cellH * 0.125f, right, bottom, fillPaint)
            '▂' -> canvas.drawRect(left, bottom - cellH * 0.25f, right, bottom, fillPaint)
            '▃' -> canvas.drawRect(left, bottom - cellH * 0.375f, right, bottom, fillPaint)
            '▅' -> canvas.drawRect(left, bottom - cellH * 0.625f, right, bottom, fillPaint)
            '▆' -> canvas.drawRect(left, bottom - cellH * 0.75f, right, bottom, fillPaint)
            '▇' -> canvas.drawRect(left, bottom - cellH * 0.875f, right, bottom, fillPaint)
            '▉' -> canvas.drawRect(left, top, left + cellW * 0.875f, bottom, fillPaint)
            '▊' -> canvas.drawRect(left, top, left + cellW * 0.75f, bottom, fillPaint)
            '▋' -> canvas.drawRect(left, top, left + cellW * 0.625f, bottom, fillPaint)
            '▍' -> canvas.drawRect(left, top, left + cellW * 0.375f, bottom, fillPaint)
            '▎' -> canvas.drawRect(left, top, left + cellW * 0.25f, bottom, fillPaint)
            '▏' -> canvas.drawRect(left, top, left + cellW * 0.125f, bottom, fillPaint)
            '▔' -> canvas.drawRect(left, top, right, top + cellH * 0.125f, fillPaint)
            '▕' -> canvas.drawRect(right - cellW * 0.125f, top, right, bottom, fillPaint)
            '░' -> {
                fillPaint.alpha = (((color ushr 24) and 0xFF) * 0.25f).toInt()
                canvas.drawRect(left, top, right, bottom, fillPaint)
            }
            '▒' -> {
                fillPaint.alpha = (((color ushr 24) and 0xFF) * 0.50f).toInt()
                canvas.drawRect(left, top, right, bottom, fillPaint)
            }
            '▓' -> {
                fillPaint.alpha = (((color ushr 24) and 0xFF) * 0.75f).toInt()
                canvas.drawRect(left, top, right, bottom, fillPaint)
            }
            '▖' -> canvas.drawRect(left, top + cellH * 0.5f, left + cellW * 0.5f, bottom, fillPaint)
            '▗' -> canvas.drawRect(left + cellW * 0.5f, top + cellH * 0.5f, right, bottom, fillPaint)
            '▘' -> canvas.drawRect(left, top, left + cellW * 0.5f, top + cellH * 0.5f, fillPaint)
            '▝' -> canvas.drawRect(left + cellW * 0.5f, top, right, top + cellH * 0.5f, fillPaint)
            else -> return false
        }
        return true
    }

    private fun drawPowerline(
        canvas: Canvas,
        ch: Char,
        left: Float,
        top: Float,
        cellW: Float,
        cellH: Float,
        color: Int
    ): Boolean {
        val right = left + cellW
        val bottom = top + cellH
        val cy = top + cellH * 0.5f
        path.reset()
        when (ch) {
            '\uE0B0' -> { // Filled right triangle
                fillPaint.color = color
                path.moveTo(left, top)
                path.lineTo(right, cy)
                path.lineTo(left, bottom)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            '\uE0B1' -> { // Thin right chevron
                strokePaint.color = color
                strokePaint.strokeWidth = (cellW * 0.11f).coerceAtLeast(1.4f)
                strokePaint.pathEffect = null
                path.moveTo(left, top)
                path.lineTo(right, cy)
                path.lineTo(left, bottom)
                canvas.drawPath(path, strokePaint)
            }
            '\uE0B2' -> { // Filled left triangle
                fillPaint.color = color
                path.moveTo(right, top)
                path.lineTo(left, cy)
                path.lineTo(right, bottom)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            '\uE0B3' -> { // Thin left chevron
                strokePaint.color = color
                strokePaint.strokeWidth = (cellW * 0.11f).coerceAtLeast(1.4f)
                strokePaint.pathEffect = null
                path.moveTo(right, top)
                path.lineTo(left, cy)
                path.lineTo(right, bottom)
                canvas.drawPath(path, strokePaint)
            }
            else -> return false
        }
        return true
    }

    fun drawUnderline(
        canvas: Canvas,
        style: UnderlineStyle,
        left: Float,
        right: Float,
        baselineY: Float,
        cellH: Float,
        color: Int
    ) {
        if (style == UnderlineStyle.NONE) return
        val y = baselineY + (cellH * 0.12f).coerceAtLeast(2f)
        val thickness = (cellH * 0.06f).coerceIn(1.3f, 2.6f)
        decorPaint.color = color
        decorPaint.strokeWidth = thickness
        decorPaint.pathEffect = null

        when (style) {
            UnderlineStyle.SINGLE -> canvas.drawLine(left, y, right, y, decorPaint)
            UnderlineStyle.DOUBLE -> {
                canvas.drawLine(left, y - thickness * 0.7f, right, y - thickness * 0.7f, decorPaint)
                canvas.drawLine(left, y + thickness * 1.1f, right, y + thickness * 1.1f, decorPaint)
            }
            UnderlineStyle.DOTTED -> {
                decorPaint.pathEffect = DashPathEffect(floatArrayOf(thickness * 1.2f, thickness * 1.5f), 0f)
                canvas.drawLine(left, y, right, y, decorPaint)
                decorPaint.pathEffect = null
            }
            UnderlineStyle.DASHED -> {
                decorPaint.pathEffect = DashPathEffect(floatArrayOf(thickness * 3.5f, thickness * 2.2f), 0f)
                canvas.drawLine(left, y, right, y, decorPaint)
                decorPaint.pathEffect = null
            }
            UnderlineStyle.CURLY -> {
                val amp = (thickness * 1.15f).coerceAtLeast(1.8f)
                val period = (thickness * 4.5f).coerceAtLeast(6f)
                path.reset()
                var x = left
                var first = true
                while (x <= right) {
                    val wy = y + amp * sin(((x - left) / period) * (Math.PI * 2.0)).toFloat()
                    if (first) {
                        path.moveTo(x, wy)
                        first = false
                    } else {
                        path.lineTo(x, wy)
                    }
                    x += 2f
                }
                canvas.drawPath(path, decorPaint)
            }
            UnderlineStyle.NONE -> Unit
        }
    }
}
