package io.github.soraminnzzz.studyscope.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap

/** グラフの1本。[max] は高さの上端（線ごとに単位が違うので、それぞれの最大値に合わせる）。 */
class ChartLine(val values: List<Double?>, val max: Double, val color: Int)

/**
 * ウィジェット用の線グラフを画像にする（Glance には線グラフの部品がないため）。
 * 目盛りは出さず、下に基準線だけを引く。値がない点（正答率で解いていない日）は線を切る。
 */
fun renderLines(lines: List<ChartLine>, widthPx: Int, heightPx: Int, density: Float, gridColor: Int): Bitmap {
    val bmp = createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1))
    val canvas = Canvas(bmp)
    val pad = 4 * density
    val left = pad
    val right = widthPx - pad
    val top = pad
    val bottom = heightPx - 2 * density

    canvas.drawLine(left, bottom, right, bottom, Paint().apply { color = gridColor; strokeWidth = density })

    for (line in lines) {
        val n = line.values.size
        val max = if (line.max > 0) line.max else 1.0
        fun x(i: Int) = if (n <= 1) (left + right) / 2 else left + (right - left) * i / (n - 1)
        fun y(v: Double) = (bottom - (bottom - top) * (v / max)).toFloat()
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = line.color
            style = Paint.Style.STROKE
            strokeWidth = 2 * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = line.color }
        val path = Path()
        var penDown = false
        line.values.forEachIndexed { i, v ->
            if (v == null) {
                penDown = false
            } else {
                if (penDown) path.lineTo(x(i), y(v)) else path.moveTo(x(i), y(v))
                penDown = true
                canvas.drawCircle(x(i), y(v), 2.5f * density, dot)
            }
        }
        canvas.drawPath(path, stroke)
    }
    return bmp
}
