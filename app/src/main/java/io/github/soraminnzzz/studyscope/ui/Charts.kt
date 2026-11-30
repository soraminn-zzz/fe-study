package io.github.soraminnzzz.studyscope.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.soraminnzzz.studyscope.analytics.Bucket
import io.github.soraminnzzz.studyscope.analytics.Metric
import io.github.soraminnzzz.studyscope.ui.theme.LocalChartColors
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** 目盛りの上端をきりのよい値にする。 */
private fun niceMax(v: Double, metric: Metric): Double {
    if (metric == Metric.ACCURACY) return 100.0
    if (v <= 0) return if (metric == Metric.STUDY_TIME) 60.0 else 10.0
    val steps = if (metric == Metric.STUDY_TIME) listOf(15.0, 30.0, 60.0, 120.0, 180.0, 240.0, 360.0, 480.0, 720.0)
    else listOf(5.0, 10.0, 20.0, 50.0, 100.0, 200.0, 500.0)
    return steps.firstOrNull { it >= v } ?: (ceil(v / 100) * 100)
}

/** 凡例（今＝実線、前＝点線）。 */
@Composable
fun ChartLegend(modifier: Modifier = Modifier) {
    val colors = LocalChartColors.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        LegendSwatch(colors.current, dashed = false)
        Text("今の期間", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(16.dp))
        LegendSwatch(colors.previous, dashed = true)
        Text("前の期間", style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * 今の期間（青の実線）と前の期間（灰色の点線）を重ねた折れ線グラフ。
 * [compact] は一覧用の小さい形（目盛り・操作なし）。
 * 大きい形では、タップ・横になぞるとその位置の値を上に出す。
 */
@Composable
fun ComparisonChart(
    current: List<Bucket>,
    previous: List<Bucket>,
    metric: Metric,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = LocalChartColors.current
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val n = current.size
    val cur = current.map { it.totals.value(metric) }
    val prev = previous.map { it.totals.value(metric) }
    val top = niceMax((cur + prev).filterNotNull().maxOrNull() ?: 0.0, metric)
    var selected by remember(n, metric) { mutableStateOf<Int?>(null) }
    val leftDp = if (compact) 0.dp else 44.dp
    val rightDp = if (compact) 4.dp else 8.dp

    Column(modifier) {
        if (!compact) {
            Text(
                selected?.let {
                    "${current[it].label}  ${formatMetricValue(metric, cur[it])}　／　前 ${previous[it].label}  ${formatMetricValue(metric, prev[it])}"
                } ?: "グラフを触ると値が出ます",
                style = MaterialTheme.typography.labelMedium,
                color = if (selected == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
        }
        var canvas = Modifier.fillMaxWidth().height(if (compact) 72.dp else 220.dp)
        if (!compact) {
            canvas = canvas
                .pointerInput(n) {
                    detectTapGestures { o -> selected = indexAt(o.x, leftDp.toPx(), size.width - rightDp.toPx(), n) }
                }
                .pointerInput(n) {
                    detectHorizontalDragGestures { change, _ ->
                        selected = indexAt(change.position.x, leftDp.toPx(), size.width - rightDp.toPx(), n)
                    }
                }
        }
        Canvas(canvas) {
            val left = leftDp.toPx()
            val right = size.width - rightDp.toPx()
            val topY = if (compact) 4.dp.toPx() else 8.dp.toPx()
            val bottom = size.height - if (compact) 2.dp.toPx() else 20.dp.toPx()
            fun x(i: Int) = if (n <= 1) (left + right) / 2 else left + (right - left) * i / (n - 1)
            fun y(v: Double) = (bottom - (bottom - topY) * (v / top)).toFloat()

            if (compact) {
                drawLine(colors.grid, Offset(left, bottom), Offset(right, bottom), strokeWidth = 1.dp.toPx())
            } else {
                for (k in 0..2) {
                    val v = top * k / 2
                    drawLine(colors.grid, Offset(left, y(v)), Offset(right, y(v)), strokeWidth = 1.dp.toPx())
                    val t = measurer.measure(formatAxis(metric, v), labelStyle)
                    drawText(t, topLeft = Offset(left - t.size.width - 6.dp.toPx(), y(v) - t.size.height / 2))
                }
                val step = if (n == 24) 6 else max(1, ceil(n / 7.0).toInt())
                for (i in 0 until n step step) {
                    val t = measurer.measure(current[i].label, labelStyle)
                    val tx = (x(i) - t.size.width / 2).coerceIn(0f, size.width - t.size.width)
                    drawText(t, topLeft = Offset(tx, bottom + 4.dp.toPx()))
                }
                selected?.let { i ->
                    drawLine(colors.grid, Offset(x(i), topY), Offset(x(i), bottom), strokeWidth = 2.dp.toPx())
                }
            }
            drawSeries(prev, ::x, ::y, colors.previous, dashed = true, dots = false, selected = selected)
            drawSeries(cur, ::x, ::y, colors.current, dashed = false, dots = !compact && n <= 14, selected = selected)
        }
    }
}

/** 横位置 [px] に一番近いデータの番号。[left]〜[right] は描画の領域（グラフ本体と同じ値）。 */
private fun indexAt(px: Float, left: Float, right: Float, n: Int): Int {
    if (n <= 1) return 0
    val ratio = ((px - left) / (right - left)).coerceIn(0f, 1f)
    return (ratio * (n - 1)).roundToInt()
}

private fun DrawScope.drawSeries(
    values: List<Double?>,
    x: (Int) -> Float,
    y: (Double) -> Float,
    color: Color,
    dashed: Boolean,
    dots: Boolean,
    selected: Int?,
) {
    val path = Path()
    var penDown = false
    values.forEachIndexed { i, v ->
        if (v == null) {
            penDown = false
        } else if (!penDown) {
            path.moveTo(x(i), y(v)); penDown = true
        } else {
            path.lineTo(x(i), y(v))
        }
    }
    drawPath(
        path, color,
        style = Stroke(
            width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())) else null,
        ),
    )
    values.forEachIndexed { i, v ->
        if (v != null && (dots || i == selected)) {
            drawCircle(color, radius = 4.dp.toPx(), center = Offset(x(i), y(v)))
        }
    }
}

@Composable
private fun LegendSwatch(color: Color, dashed: Boolean) {
    Canvas(Modifier.padding(end = 6.dp).width(20.dp).height(10.dp)) {
        drawLine(
            color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
            strokeWidth = 2.dp.toPx(),
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null,
        )
    }
}
