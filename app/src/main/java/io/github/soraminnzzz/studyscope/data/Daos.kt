package io.github.soraminnzzz.studyscope.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StudySessionDao {
    @Query("SELECT * FROM study_sessions WHERE deleted = 0 ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<StudySession>>

    /** 削除済みも含めて返す（同期で使う）。 */
    @Query("SELECT * FROM study_sessions WHERE id = :id")
    suspend fun get(id: String): StudySession?

    @Upsert
    suspend fun upsert(session: StudySession)

    @Query("SELECT * FROM study_sessions WHERE dirty = 1")
    suspend fun dirty(): List<StudySession>

    @Query("SELECT count(*) FROM study_sessions WHERE dirty = 1")
    fun observeDirtyCount(): Flow<Int>

    /** 送った後に書き換えられていなければ、送信済みにする。 */
    @Query("UPDATE study_sessions SET dirty = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markClean(id: String, updatedAt: Long)

    @Query("UPDATE study_sessions SET dirty = 1")
    suspend fun markAllDirty()
}

@Dao
interface ProblemLogDao {
    @Query("SELECT * FROM problem_logs WHERE deleted = 0 ORDER BY recordedAt DESC")
    fun observeAll(): Flow<List<ProblemLog>>

    @Query("SELECT * FROM problem_logs WHERE id = :id")
    suspend fun get(id: String): ProblemLog?

    @Upsert
    suspend fun upsert(log: ProblemLog)

    @Query("SELECT * FROM problem_logs WHERE dirty = 1")
    suspend fun dirty(): List<ProblemLog>

    @Query("SELECT count(*) FROM problem_logs WHERE dirty = 1")
    fun observeDirtyCount(): Flow<Int>

    @Query("UPDATE problem_logs SET dirty = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markClean(id: String, updatedAt: Long)

    @Query("UPDATE problem_logs SET dirty = 1")
    suspend fun markAllDirty()
}
