package io.github.soraminnzzz.studyscope.data

import kotlinx.coroutines.flow.Flow
import java.util.UUID

class StudyRepository(
    private val db: AppDatabase,
    val prefs: Prefs,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    val sessions: Flow<List<StudySession>> = db.sessions().observeAll()
    val problemLogs: Flow<List<ProblemLog>> = db.problems().observeAll()
    val runningTimer: Flow<RunningTimer?> = prefs.runningTimer

    fun now(): Long = clock()

    suspend fun startTimer(category: Category) {
        if (prefs.currentTimer() != null) return
        prefs.setTimer(RunningTimer(clock(), category))
    }

    /** 計測を捨てる（記録しない）。 */
    suspend fun discardTimer() = prefs.setTimer(null)

    /**
     * 計測を終えて記録する。[solved] が 1 以上なら問題の記録も同じセッションに付けて保存する。
     * 計測中でなければ何もしない。
     */
    suspend fun finishTimer(endedAt: Long, category: Category, solved: Int, correct: Int, note: String) {
        val timer = prefs.currentTimer() ?: return
        val sessionId = saveSession(null, timer.startedAt, endedAt, category, note)
        if (solved > 0) saveProblemLog(null, sessionId, endedAt, category, solved, correct, "")
        prefs.setTimer(null)
    }

    /** [id] が null なら新規。戻り値は保存した id。 */
    suspend fun saveSession(id: String?, startedAt: Long, endedAt: Long, category: Category, note: String): String {
        val newId = id ?: UUID.randomUUID().toString()
        db.sessions().upsert(
            StudySession(
                id = newId, startedAt = startedAt, endedAt = endedAt, category = category.code,
                note = note, updatedAt = clock(),
            )
        )
        return newId
    }

    suspend fun saveProblemLog(
        id: String?, sessionId: String?, recordedAt: Long, category: Category,
        solved: Int, correct: Int, source: String,
    ): String {
        require(solved >= 0 && correct in 0..solved) { "正解数は 0 以上・解いた数以下" }
        val newId = id ?: UUID.randomUUID().toString()
        db.problems().upsert(
            ProblemLog(
                id = newId, sessionId = sessionId, recordedAt = recordedAt, category = category.code,
                solved = solved, correct = correct, source = source, updatedAt = clock(),
            )
        )
        return newId
    }

    suspend fun deleteSession(id: String) {
        val s = db.sessions().get(id) ?: return
        db.sessions().upsert(s.copy(deleted = true, updatedAt = clock()))
    }

    suspend fun deleteProblemLog(id: String) {
        val l = db.problems().get(id) ?: return
        db.problems().upsert(l.copy(deleted = true, updatedAt = clock()))
    }
}
