package io.github.soraminnzzz.studyscope.ui

import io.github.soraminnzzz.studyscope.analytics.Change
import io.github.soraminnzzz.studyscope.analytics.Metric
import io.github.soraminnzzz.studyscope.analytics.Totals
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

fun formatDuration(ms: Long): String {
    val totalMin = ms / 60_000
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}時間${m}分" else "${m}分"
}

fun formatElapsed(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60)
}

fun formatAccuracy(a: Double?): String = a?.let { "${(it * 100).roundToInt()}%" } ?: "—"

fun formatMetric(metric: Metric, totals: Totals): String = when (metric) {
    Metric.STUDY_TIME -> formatDuration(totals.studyMs)
    Metric.SOLVED -> "${totals.solved}問"
    Metric.ACCURACY -> formatAccuracy(totals.accuracy)
}

/** グラフの値（分・問・%）の表示。 */
fun formatMetricValue(metric: Metric, value: Double?): String {
    if (value == null) return "—"
    return when (metric) {
        Metric.STUDY_TIME -> formatDuration((value * 60_000).toLong())
        Metric.SOLVED -> "${value.roundToInt()}問"
        Metric.ACCURACY -> "${value.roundToInt()}%"
    }
}

fun formatAxis(metric: Metric, value: Double): String = when (metric) {
    Metric.STUDY_TIME -> if (value >= 60) "%.1fh".format(value / 60).replace(".0h", "h") else "${value.roundToInt()}m"
    Metric.SOLVED -> "${value.roundToInt()}"
    Metric.ACCURACY -> "${value.roundToInt()}%"
}

/** 前の期間との比較。色ではなく ▲▼ と文字で増減を示す。 */
fun formatChange(change: Change): String = when (change) {
    is Change.Ratio -> {
        val pct = (change.value * 100).roundToInt()
        when {
            pct > 0 -> "▲ ${pct}%"
            pct < 0 -> "▼ ${abs(pct)}%"
            else -> "± 0%"
        }
    }
    is Change.Points -> {
        val pt = change.value.roundToInt()
        when {
            pt > 0 -> "▲ ${pt}pt"
            pt < 0 -> "▼ ${abs(pt)}pt"
            else -> "± 0pt"
        }
    }
    Change.None -> "前の期間の記録なし"
}

private val timeFormat = DateTimeFormatter.ofPattern("H:mm")
fun formatTime(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(epochMs).atZone(zone).format(timeFormat)
