package io.github.soraminnzzz.studyscope.analytics

import io.github.soraminnzzz.studyscope.data.Category
import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.StudySession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** アナリティクスの期間。今の期間は「今日を含む直近 [days] 日」、前の期間はその直前の同じ日数。 */
enum class Period(val days: Int, val label: String) {
    TODAY(1, "今日"),
    DAYS_3(3, "3日"),
    DAYS_7(7, "7日"),
    DAYS_14(14, "14日"),
}

enum class Metric(val label: String) {
    STUDY_TIME("学習時間"),
    SOLVED("問題数"),
    ACCURACY("正答率"),
}

data class Totals(val studyMs: Long, val solved: Int, val correct: Int) {
    /** 0.0〜1.0。1問も解いていなければ null。 */
    val accuracy: Double? get() = if (solved == 0) null else correct.toDouble() / solved

    operator fun plus(o: Totals) = Totals(studyMs + o.studyMs, solved + o.solved, correct + o.correct)

    fun value(metric: Metric): Double? = when (metric) {
        Metric.STUDY_TIME -> studyMs / 60_000.0
        Metric.SOLVED -> solved.toDouble()
        Metric.ACCURACY -> accuracy?.times(100)
    }

    companion object {
        val ZERO = Totals(0, 0, 0)
    }
}

/** グラフの1区間（今日は1時間、それ以外は1日）。[label] は横軸の表示。 */
data class Bucket(val startMs: Long, val endMs: Long, val label: String, val totals: Totals)

data class CategoryStat(val category: Category, val totals: Totals)

data class AnalyticsResult(
    val period: Period,
    val current: Totals,
    val previous: Totals,
    val currentBuckets: List<Bucket>,
    val previousBuckets: List<Bucket>,
    val byCategory: List<CategoryStat>,
)

/** 前の期間との比較の表示用。 */
sealed interface Change {
    /** 増減率（0.25 = +25%）。 */
    data class Ratio(val value: Double) : Change
    /** 正答率の差（ポイント。5.0 = +5pt）。 */
    data class Points(val value: Double) : Change
    /** 前の期間が 0 などで比べられない。 */
    data object None : Change
}

fun change(metric: Metric, current: Totals, previous: Totals): Change = when (metric) {
    Metric.ACCURACY -> {
        val c = current.accuracy
        val p = previous.accuracy
        if (c == null || p == null) Change.None else Change.Points((c - p) * 100)
    }
    else -> {
        val c = current.value(metric) ?: 0.0
        val p = previous.value(metric) ?: 0.0
        if (p == 0.0) Change.None else Change.Ratio((c - p) / p)
    }
}

/**
 * 記録を期間で集計する。
 * - 学習時間は区間と重なった分だけ数える（日をまたぐ記録は両方の日に分かれる）。
 * - 問題の記録は [ProblemLog.recordedAt] の区間に入れる。
 * - deleted の記録は無視する。
 */
fun analyze(
    sessions: List<StudySession>,
    logs: List<ProblemLog>,
    period: Period,
    now: Instant,
    zone: ZoneId,
): AnalyticsResult {
    val today = now.atZone(zone).toLocalDate()
    val currentStartDay = today.minusDays(period.days - 1L)
    val previousStartDay = currentStartDay.minusDays(period.days.toLong())

    val liveSessions = sessions.filter { !it.deleted }
    val liveLogs = logs.filter { !it.deleted }

    fun buckets(startDay: LocalDate): List<Bucket> {
        val ranges: List<Triple<Long, Long, String>> = if (period == Period.TODAY) {
            val start = startDay.atStartOfDay(zone)
            (0 until 24).map { h ->
                Triple(start.plusHours(h.toLong()).toInstant().toEpochMilli(), start.plusHours(h + 1L).toInstant().toEpochMilli(), "$h")
            }
        } else {
            (0 until period.days).map { d ->
                val day = startDay.plusDays(d.toLong())
                Triple(
                    day.atStartOfDay(zone).toInstant().toEpochMilli(),
                    day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                    "${day.monthValue}/${day.dayOfMonth}",
                )
            }
        }
        return ranges.map { (s, e, label) -> Bucket(s, e, label, totalsIn(liveSessions, liveLogs, s, e)) }
    }

    val currentBuckets = buckets(currentStartDay)
    val previousBuckets = buckets(previousStartDay)
    val curStart = currentBuckets.first().startMs
    val curEnd = currentBuckets.last().endMs

    val byCategory = Category.entries.map { cat ->
        CategoryStat(
            cat,
            totalsIn(
                liveSessions.filter { it.category == cat.code },
                liveLogs.filter { it.category == cat.code },
                curStart, curEnd,
            ),
        )
    }

    return AnalyticsResult(
        period = period,
        current = currentBuckets.fold(Totals.ZERO) { a, b -> a + b.totals },
        previous = previousBuckets.fold(Totals.ZERO) { a, b -> a + b.totals },
        currentBuckets = currentBuckets,
        previousBuckets = previousBuckets,
        byCategory = byCategory,
    )
}

private fun totalsIn(sessions: List<StudySession>, logs: List<ProblemLog>, start: Long, end: Long): Totals {
    var ms = 0L
    for (s in sessions) {
        val overlap = minOf(end, s.endedAt) - maxOf(start, s.startedAt)
        if (overlap > 0) ms += overlap
    }
    var solved = 0
    var correct = 0
    for (l in logs) {
        if (l.recordedAt in start until end) {
            solved += l.solved
            correct += l.correct
        }
    }
    return Totals(ms, solved, correct)
}
