package io.github.soraminnzzz.studyscope.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import io.github.soraminnzzz.studyscope.analytics.CategoryStat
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

/**
 * 今の期間（青の実線）と前の期間（灰色の点線）を重ねた折れ線グラフ。
 * タップ・横になぞると、その位置の値を上に表示する。
 */
@Composable
fun ComparisonChart(
    current: List<Bucket>,
    previous: List<Bucket>,
    metric: Metric,
    modifier: Modifier = Modifier,
) {
    val colors = LocalChartColors.current
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = textColor)
    val measurer = rememberTextMeasurer()
    val n = current.size
    val cur = current.map { it.totals.value(metric) }
    val prev = previous.map { it.totals.value(metric) }
    val top = niceMax((cur + prev).filterNotNull().maxOrNull() ?: 0.0, metric)
    var selected by remember(n, metric) { mutableStateOf<Int?>(null) }

    Column(modifier) {
        // 選んだ位置の値（凡例も兼ねる）
        Row(verticalAlignment = Alignment.CenterVertically) {
            LegendSwatch(colors.current, dashed = false)
            Text(
                selected?.let { "${current[it].label}  ${formatMetricValue(metric, cur[it])}" } ?: "今の期間",
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.width(16.dp))
            LegendSwatch(colors.previous, dashed = true)
            Text(
                selected?.let { "${previous[it].label}  ${formatMetricValue(metric, prev[it])}" } ?: "前の期間",
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(200.dp)
                .pointerInput(n) {
                    detectTapGestures { o ->
                        selected = indexAt(o.x, 44.dp.toPx(), size.width - 8.dp.toPx(), n)
                    }
                }
                .pointerInput(n) {
                    detectHorizontalDragGestures { change, _ ->
                        selected = indexAt(change.position.x, 44.dp.toPx(), size.width - 8.dp.toPx(), n)
                    }
                }
        ) {
            val left = 44.dp.toPx()
            val bottom = size.height - 20.dp.toPx()
            val topY = 8.dp.toPx()
            val right = size.width - 8.dp.toPx()
            fun x(i: Int) = if (n <= 1) (left + right) / 2 else left + (right - left) * i / (n - 1)
            fun y(v: Double) = (bottom - (bottom - topY) * (v / top)).toFloat()

            // 目盛り線（控えめに）と値ラベル
            for (k in 0..2) {
                val v = top * k / 2
                drawLine(colors.grid, Offset(left, y(v)), Offset(right, y(v)), strokeWidth = 1.dp.toPx())
                val t = measurer.measure(formatAxis(metric, v), labelStyle)
                drawText(t, topLeft = Offset(left - t.size.width - 6.dp.toPx(), y(v) - t.size.height / 2))
            }
            // 横軸ラベル（間引く）
            val step = if (n == 24) 6 else max(1, ceil(n / 7.0).toInt())
            for (i in 0 until n step step) {
                val t = measurer.measure(current[i].label, labelStyle)
                drawText(t, topLeft = Offset(x(i) - t.size.width / 2, bottom + 4.dp.toPx()))
            }
            selected?.let { i ->
                drawLine(colors.grid, Offset(x(i), topY), Offset(x(i), bottom), strokeWidth = 2.dp.toPx())
            }
            drawSeries(prev, ::x, ::y, colors.previous, dashed = true, dots = false, selected = selected)
            drawSeries(cur, ::x, ::y, colors.current, dashed = false, dots = n <= 14, selected = selected)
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

/** 分野別の横棒。正答率のときは 0〜100% の割合で描く。 */
@Composable
fun CategoryBars(stats: List<CategoryStat>, metric: Metric, modifier: Modifier = Modifier) {
    val colors = LocalChartColors.current
    val values = stats.map { it.totals.value(metric) }
    val maxV = if (metric == Metric.ACCURACY) 100.0 else (values.filterNotNull().maxOrNull() ?: 0.0)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        stats.forEachIndexed { i, s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.category.label, Modifier.width(104.dp), style = MaterialTheme.typography.bodySmall)
                Box(Modifier.weight(1f).height(12.dp)) {
                    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                        drawRoundRect(colors.grid, size = size, cornerRadius = CornerRadius(4.dp.toPx()))
                        val v = values[i] ?: 0.0
                        if (maxV > 0 && v > 0) {
                            drawRoundRect(
                                colors.bar,
                                size = Size((size.width * (v / maxV)).toFloat().coerceAtLeast(4.dp.toPx()), size.height),
                                cornerRadius = CornerRadius(4.dp.toPx()),
                            )
                        }
                    }
                }
                Text(
                    formatMetricValue(metric, values[i]),
                    Modifier.width(80.dp).padding(start = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
