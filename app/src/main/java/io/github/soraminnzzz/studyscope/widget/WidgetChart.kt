package io.github.soraminnzzz.studyscope.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap

/**
 * ウィジェット用の比較グラフを画像にする（Glance には線グラフの部品がないため）。
 * アプリの小さいグラフと同じ見た目: 今＝青の実線、前＝灰色の点線、下に基準線。
 */
fun renderComparisonChart(
    current: List<Double>,
    previous: List<Double>,
    widthPx: Int,
    heightPx: Int,
    density: Float,
    dark: Boolean,
): Bitmap {
    val bmp = createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1))
    val canvas = Canvas(bmp)
    val currentColor = if (dark) 0xFF338CED.toInt() else 0xFF257DE0.toInt()
    val previousColor = 0xFF8A8A8A.toInt()
    val gridColor = if (dark) 0xFF444444.toInt() else 0xFFE3E3E3.toInt()

    val pad = 4 * density
    val left = pad
    val right = widthPx - pad
    val top = pad
    val bottom = heightPx - 2 * density
    val max = (current + previous).maxOrNull()?.takeIf { it > 0 } ?: 1.0
    val n = current.size
    fun x(i: Int) = if (n <= 1) (left + right) / 2 else left + (right - left) * i / (n - 1)
    fun y(v: Double) = (bottom - (bottom - top) * (v / max)).toFloat()

    canvas.drawLine(left, bottom, right, bottom, Paint().apply { color = gridColor; strokeWidth = density })

    fun line(values: List<Double>, color: Int, dashed: Boolean) {
        if (values.isEmpty()) return
        val path = Path()
        values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 2 * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            if (dashed) pathEffect = DashPathEffect(floatArrayOf(6 * density, 4 * density), 0f)
        })
    }
    line(previous, previousColor, dashed = true)
    line(current, currentColor, dashed = false)
    val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = currentColor }
    current.lastOrNull()?.let { canvas.drawCircle(x(n - 1), y(it), 3 * density, dot) }
    return bmp
}
