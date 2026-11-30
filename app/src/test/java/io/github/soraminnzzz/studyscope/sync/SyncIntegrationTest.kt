package io.github.soraminnzzz.studyscope.sync

import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.StudySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import java.util.UUID

/**
 * 本物の Go サーバーとの結合テスト。テスト用のデータベースにつないだサーバーで動かす:
 *   server/ で: docker compose run --rm -p 127.0.0.1:8091:8080 -e ... app go run ./cmd/server
 *   scripts/gradlew.sh :app:testDebugUnitTest -PsyncTestUrl=http://127.0.0.1:8091 -PsyncTestToken=...
 * 指定がなければ飛ばす。
 */
class SyncIntegrationTest {
    private val url: String? = System.getProperty("syncTestUrl")
    private val token: String? = System.getProperty("syncTestToken")

    @Test
    fun pushPullAndResend() {
        assumeNotNull(url, token)
        val client = SyncClient(url!!, token!!)
        val sid = UUID.randomUUID().toString()
        val pid = UUID.randomUUID().toString()
        val session = StudySession(sid, 1_000, 61_000, 10)
        val log = ProblemLog(id = pid, sessionId = sid, recordedAt = 61_000, solved = 10, correct = 8, updatedAt = 10)

        val first = client.sync(0, listOf(session), listOf(log))
        assertTrue(first.sessions.any { it.id == sid && it.endedAt == 61_000L })
        assertTrue(first.problemLogs.any { it.id == pid && it.sessionId == sid && it.correct == 8 })

        // 同じものを送り直しても新しい変更にはならない
        val again = client.sync(first.cursor, listOf(session), listOf(log))
        assertEquals(first.cursor, again.cursor)
        assertTrue(again.sessions.isEmpty() && again.problemLogs.isEmpty())

        // 削除（新しい updatedAt）は届く
        val deleted = client.sync(again.cursor, listOf(session.copy(deleted = true, updatedAt = 20)), emptyList())
        assertTrue(deleted.sessions.single { it.id == sid }.deleted)
    }
}
