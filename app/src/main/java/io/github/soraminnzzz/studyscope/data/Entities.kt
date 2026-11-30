package io.github.soraminnzzz.studyscope.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 勉強した時間の記録。時刻はすべて epoch ミリ秒。
 * id は端末で振る UUID（後でサーバーと同期するときにそのまま使う）。
 * 削除は [deleted] を立てるだけ（同期で削除を伝えるため）。
 */
@Entity(tableName = "study_sessions", indices = [Index("startedAt")])
data class StudySession(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val endedAt: Long,
    val category: String,
    val note: String = "",
    val updatedAt: Long,
    val deleted: Boolean = false,
) {
    val durationMs: Long get() = (endedAt - startedAt).coerceAtLeast(0)
}

/** 解いた問題数と正解数の記録。[sessionId] はストップウォッチの記録と一緒に付けたときだけ入る。 */
@Entity(tableName = "problem_logs", indices = [Index("recordedAt")])
data class ProblemLog(
    @PrimaryKey val id: String,
    val sessionId: String? = null,
    val recordedAt: Long,
    val category: String,
    val solved: Int,
    val correct: Int,
    val source: String = "",
    val updatedAt: Long,
    val deleted: Boolean = false,
)
