package io.github.soraminnzzz.studyscope.analytics

import io.github.soraminnzzz.studyscope.data.Category
import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.StudySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class AnalyticsTest {
    private val zone = ZoneId.of("Asia/Tokyo")
    private fun t(s: String): Long = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private val now = LocalDateTime.parse("2026-11-30T15:00").atZone(zone).toInstant()

    private fun session(start: String, end: String, cat: Category = Category.TECHNOLOGY, deleted: Boolean = false) =
        StudySession(id = start, startedAt = t(start), endedAt = t(end), category = cat.code, updatedAt = 0, deleted = deleted)

    private fun log(at: String, solved: Int, correct: Int, cat: Category = Category.TECHNOLOGY) =
        ProblemLog(id = at, recordedAt = t(at), category = cat.code, solved = solved, correct = correct, updatedAt = 0)

    @Test
    fun todayIsSplitIntoHoursAndComparedWithYesterday() {
        val r = analyze(
            sessions = listOf(
                session("2026-11-30T09:30", "2026-11-30T10:30"),
                session("2026-11-29T20:00", "2026-11-29T20:30"),
            ),
            logs = listOf(log("2026-11-30T10:30", 10, 7), log("2026-11-29T20:30", 10, 5)),
            period = Period.TODAY, now = now, zone = zone,
        )
        assertEquals(24, r.currentBuckets.size)
        assertEquals(30 * 60_000L, r.currentBuckets[9].totals.studyMs)
        assertEquals(30 * 60_000L, r.currentBuckets[10].totals.studyMs)
        assertEquals(60 * 60_000L, r.current.studyMs)
        assertEquals(30 * 60_000L, r.previous.studyMs)
        assertEquals(10, r.currentBuckets[10].totals.solved)
        assertEquals(0.7, r.current.accuracy!!, 1e-9)
        assertEquals(0.5, r.previous.accuracy!!, 1e-9)
    }

    @Test
    fun sessionAcrossMidnightIsSplitBetweenDays() {
        val r = analyze(
            sessions = listOf(session("2026-11-29T23:30", "2026-11-30T00:15")),
            logs = emptyList(), period = Period.DAYS_3, now = now, zone = zone,
        )
        assertEquals(listOf("11/28", "11/29", "11/30"), r.currentBuckets.map { it.label })
        assertEquals(30 * 60_000L, r.currentBuckets[1].totals.studyMs)
        assertEquals(15 * 60_000L, r.currentBuckets[2].totals.studyMs)
        assertEquals(listOf("11/25", "11/26", "11/27"), r.previousBuckets.map { it.label })
    }

    @Test
    fun deletedRecordsAreIgnored() {
        val r = analyze(
            sessions = listOf(session("2026-11-30T09:00", "2026-11-30T10:00", deleted = true)),
            logs = listOf(log("2026-11-30T10:00", 5, 5).copy(deleted = true)),
            period = Period.DAYS_7, now = now, zone = zone,
        )
        assertEquals(Totals.ZERO, r.current)
        assertNull(r.current.accuracy)
    }

    @Test
    fun byCategoryCoversCurrentPeriodOnly() {
        val r = analyze(
            sessions = listOf(
                session("2026-11-30T09:00", "2026-11-30T10:00", Category.ALGORITHM),
                session("2026-11-20T09:00", "2026-11-20T10:00", Category.ALGORITHM),
            ),
            logs = listOf(log("2026-11-30T10:00", 4, 3, Category.SECURITY)),
            period = Period.DAYS_7, now = now, zone = zone,
        )
        val algo = r.byCategory.first { it.category == Category.ALGORITHM }.totals
        val sec = r.byCategory.first { it.category == Category.SECURITY }.totals
        assertEquals(60 * 60_000L, algo.studyMs)
        assertEquals(4, sec.solved)
        assertEquals(Category.entries.size, r.byCategory.size)
    }

    @Test
    fun changeIsRatioForAmountsAndPointsForAccuracy() {
        val cur = Totals(studyMs = 90 * 60_000L, solved = 20, correct = 16)
        val prev = Totals(studyMs = 60 * 60_000L, solved = 10, correct = 7)
        assertEquals(0.5, (change(Metric.STUDY_TIME, cur, prev) as Change.Ratio).value, 1e-9)
        assertEquals(1.0, (change(Metric.SOLVED, cur, prev) as Change.Ratio).value, 1e-9)
        assertEquals(10.0, (change(Metric.ACCURACY, cur, prev) as Change.Points).value, 1e-9)
    }

    @Test
    fun changeIsNoneWhenPreviousIsEmpty() {
        val cur = Totals(60_000L, 1, 1)
        assertTrue(change(Metric.STUDY_TIME, cur, Totals.ZERO) is Change.None)
        assertTrue(change(Metric.ACCURACY, cur, Totals.ZERO) is Change.None)
    }
}
