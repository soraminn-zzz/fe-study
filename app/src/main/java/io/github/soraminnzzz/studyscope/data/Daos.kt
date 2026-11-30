package io.github.soraminnzzz.studyscope.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StudySessionDao {
    @Query("SELECT * FROM study_sessions WHERE deleted = 0 ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<StudySession>>

    @Query("SELECT * FROM study_sessions WHERE id = :id")
    suspend fun get(id: String): StudySession?

    @Upsert
    suspend fun upsert(session: StudySession)
}

@Dao
interface ProblemLogDao {
    @Query("SELECT * FROM problem_logs WHERE deleted = 0 ORDER BY recordedAt DESC")
    fun observeAll(): Flow<List<ProblemLog>>

    @Query("SELECT * FROM problem_logs WHERE id = :id")
    suspend fun get(id: String): ProblemLog?

    @Upsert
    suspend fun upsert(log: ProblemLog)
}
