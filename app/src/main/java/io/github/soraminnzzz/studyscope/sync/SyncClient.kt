package io.github.soraminnzzz.studyscope.sync

import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.StudySession
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** サーバーから返ってきた変更と、次に使う cursor。 */
data class SyncResult(val cursor: Long, val sessions: List<StudySession>, val problemLogs: List<ProblemLog>)

/** サーバーが 2xx 以外を返した。[status] が 401 ならトークン違い。 */
class SyncHttpException(val status: Int, message: String) : IOException(message)

/**
 * POST /v1/sync を呼ぶ（server/internal/api と同じ形の JSON）。通信はブロックするので IO スレッドで呼ぶ。
 */
class SyncClient(private val serverUrl: String, private val token: String) {

    fun sync(since: Long, sessions: List<StudySession>, problemLogs: List<ProblemLog>): SyncResult {
        val body = encodeRequest(since, sessions, problemLogs).toByteArray(Charsets.UTF_8)
        val conn = URL("${serverUrl.trimEnd('/')}/v1/sync").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setFixedLengthStreamingMode(body.size)
            conn.outputStream.use { it.write(body) }
            val status = conn.responseCode
            if (status !in 200..299) {
                val msg = conn.errorStream?.bufferedReader()?.use { it.readText() }?.trim().orEmpty()
                throw SyncHttpException(status, "HTTP $status $msg".trim())
            }
            return decodeResponse(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        fun encodeRequest(since: Long, sessions: List<StudySession>, problemLogs: List<ProblemLog>): String =
            JSONObject()
                .put("since", since)
                .put("sessions", JSONArray(sessions.map { s ->
                    JSONObject()
                        .put("id", s.id).put("startedAt", s.startedAt).put("endedAt", s.endedAt)
                        .put("updatedAt", s.updatedAt).put("deleted", s.deleted)
                }))
                .put("problemLogs", JSONArray(problemLogs.map { l ->
                    JSONObject()
                        .put("id", l.id).put("sessionId", l.sessionId ?: JSONObject.NULL)
                        .put("recordedAt", l.recordedAt).put("solved", l.solved).put("correct", l.correct)
                        .put("updatedAt", l.updatedAt).put("deleted", l.deleted)
                }))
                .toString()

        fun decodeResponse(json: String): SyncResult {
            val o = JSONObject(json)
            val sessions = o.getJSONArray("sessions").objects().map { s ->
                StudySession(
                    id = s.getString("id"), startedAt = s.getLong("startedAt"), endedAt = s.getLong("endedAt"),
                    updatedAt = s.getLong("updatedAt"), deleted = s.getBoolean("deleted"), dirty = false,
                )
            }
            val logs = o.getJSONArray("problemLogs").objects().map { l ->
                ProblemLog(
                    id = l.getString("id"),
                    sessionId = if (l.isNull("sessionId")) null else l.getString("sessionId"),
                    recordedAt = l.getLong("recordedAt"), solved = l.getInt("solved"), correct = l.getInt("correct"),
                    updatedAt = l.getLong("updatedAt"), deleted = l.getBoolean("deleted"), dirty = false,
                )
            }
            return SyncResult(o.getLong("cursor"), sessions, logs)
        }

        private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    }
}
