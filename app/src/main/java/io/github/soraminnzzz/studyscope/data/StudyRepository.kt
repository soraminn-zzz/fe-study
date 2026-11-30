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

    suspend fun startTimer() {
        if (prefs.currentTimer() != null) return
        prefs.setTimer(RunningTimer(clock()))
    }

    /** 計測を止めてすぐ記録する。戻り値は保存したセッション（計測中でなければ null）。 */
    suspend fun stopTimer(): StudySession? {
        val timer = prefs.currentTimer() ?: return null
        val now = clock()
        val session = StudySession(UUID.randomUUID().toString(), timer.startedAt, maxOf(now, timer.startedAt), now)
        db.sessions().upsert(session)
        prefs.setTimer(null)
        return session
    }

    /** [id] が null なら新規。 */
    suspend fun saveSession(id: String?, startedAt: Long, endedAt: Long) {
        db.sessions().upsert(StudySession(id ?: UUID.randomUUID().toString(), startedAt, endedAt, clock()))
    }

    suspend fun saveProblemLog(id: String?, sessionId: String?, recordedAt: Long, solved: Int, correct: Int) {
        require(solved >= 0 && correct in 0..solved) { "正解数は 0 以上・解いた数以下" }
        db.problems().upsert(
            ProblemLog(
                id = id ?: UUID.randomUUID().toString(), sessionId = sessionId, recordedAt = recordedAt,
                solved = solved, correct = correct, updatedAt = clock(),
            )
        )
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
