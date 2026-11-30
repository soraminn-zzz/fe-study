package io.github.soraminnzzz.studyscope.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

class StudyRepository(
    private val db: AppDatabase,
    val prefs: Prefs,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    val sessions: Flow<List<StudySession>> = db.sessions().observeAll()
    val problemLogs: Flow<List<ProblemLog>> = db.problems().observeAll()
    val runningTimer: Flow<RunningTimer?> = prefs.runningTimer

    /** サーバーにまだ送っていない記録の数。 */
    val dirtyCount: Flow<Int> = combine(db.sessions().observeDirtyCount(), db.problems().observeDirtyCount()) { a, b -> a + b }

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
        db.sessions().upsert(s.copy(deleted = true, updatedAt = clock(), dirty = true))
    }

    suspend fun deleteProblemLog(id: String) {
        val l = db.problems().get(id) ?: return
        db.problems().upsert(l.copy(deleted = true, updatedAt = clock(), dirty = true))
    }

    // ---- 同期 ----

    suspend fun dirtySessions(): List<StudySession> = db.sessions().dirty()
    suspend fun dirtyProblemLogs(): List<ProblemLog> = db.problems().dirty()

    /** 送れた記録を送信済みにする（送っている間に書き換えられたものは未送信のまま）。 */
    suspend fun markSent(sessions: List<StudySession>, logs: List<ProblemLog>) = db.withTransaction {
        sessions.forEach { db.sessions().markClean(it.id, it.updatedAt) }
        logs.forEach { db.problems().markClean(it.id, it.updatedAt) }
    }

    /** サーバーから来た記録を取り込む。端末の方が新しい（updatedAt が大きい・同じ）ものはそのまま。 */
    suspend fun applyRemote(sessions: List<StudySession>, logs: List<ProblemLog>) = db.withTransaction {
        for (r in sessions) {
            val local = db.sessions().get(r.id)
            if (local == null || r.updatedAt > local.updatedAt) db.sessions().upsert(r.copy(dirty = false))
        }
        for (r in logs) {
            val local = db.problems().get(r.id)
            if (local == null || r.updatedAt > local.updatedAt) db.problems().upsert(r.copy(dirty = false))
        }
    }

    /** サーバーのデータが消えたときなどに、端末の記録を全部送り直す。 */
    suspend fun resendAll() {
        db.withTransaction {
            db.sessions().markAllDirty()
            db.problems().markAllDirty()
        }
        prefs.setCursor(0)
    }
}
