package io.github.soraminnzzz.studyscope.sync

import com.sun.net.httpserver.HttpServer
import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.StudySession
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

/** 偽のサーバーを立てて、送る JSON・トークン・応答の読み取りを確かめる。 */
class SyncClientTest {
    private lateinit var server: HttpServer
    private var receivedBody = ""
    private var receivedAuth: String? = null
    private var reply = 200 to """{"cursor":7,"sessions":[],"problemLogs":[]}"""

    @Before
    fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v1/sync") { ex ->
            receivedAuth = ex.requestHeaders.getFirst("Authorization")
            receivedBody = ex.requestBody.readBytes().toString(Charsets.UTF_8)
            val bytes = reply.second.toByteArray()
            ex.sendResponseHeaders(reply.first, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun stop() = server.stop(0)

    private fun client(token: String = "secret") = SyncClient("http://127.0.0.1:${server.address.port}/", token)

    @Test
    fun sendsDirtyRecordsWithTokenAndCursor() {
        client().sync(
            since = 3,
            sessions = listOf(StudySession("s1", 1000, 2000, 5)),
            problemLogs = listOf(ProblemLog(id = "p1", sessionId = null, recordedAt = 2000, solved = 4, correct = 3, updatedAt = 6)),
        )
        assertEquals("Bearer secret", receivedAuth)
        val body = JSONObject(receivedBody)
        assertEquals(3L, body.getLong("since"))
        val s = body.getJSONArray("sessions").getJSONObject(0)
        assertEquals("s1", s.getString("id"))
        assertEquals(2000L, s.getLong("endedAt"))
        assertFalse(s.has("dirty")) // サーバーは知らない項目を拒否するので送らない
        val p = body.getJSONArray("problemLogs").getJSONObject(0)
        assertTrue(p.isNull("sessionId"))
        assertEquals(3, p.getInt("correct"))
    }

    @Test
    fun readsServerChangesAsClean() {
        reply = 200 to """{"cursor":42,
            "sessions":[{"id":"s1","startedAt":1,"endedAt":2,"updatedAt":3,"deleted":true}],
            "problemLogs":[{"id":"p1","sessionId":"s1","recordedAt":2,"solved":5,"correct":5,"updatedAt":3,"deleted":false},
                           {"id":"p2","sessionId":null,"recordedAt":2,"solved":1,"correct":0,"updatedAt":3,"deleted":false}]}"""
        val r = client().sync(0, emptyList(), emptyList())
        assertEquals(42L, r.cursor)
        assertTrue(r.sessions.single().deleted)
        assertFalse(r.sessions.single().dirty)
        assertEquals("s1", r.problemLogs[0].sessionId)
        assertNull(r.problemLogs[1].sessionId)
    }

    @Test
    fun wrongTokenIs401() {
        reply = 401 to "unauthorized"
        try {
            client("bad").sync(0, emptyList(), emptyList())
            fail("expected SyncHttpException")
        } catch (e: SyncHttpException) {
            assertEquals(401, e.status)
        }
    }
}
