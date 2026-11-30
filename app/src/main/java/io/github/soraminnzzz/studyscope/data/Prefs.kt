package io.github.soraminnzzz.studyscope.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.dataStore by preferencesDataStore(name = "prefs")

/** 同期先。[serverUrl] は例えば https://my-pc.tailXXXX.ts.net */
data class SyncConfig(val serverUrl: String, val token: String)

/** 最後の同期の結果。[error] が null なら成功。 */
data class SyncStatus(val at: Long, val error: String?)

/** 計測中のストップウォッチ。開始時刻だけを保存するので、アプリが終了しても計測は続く。 */
data class RunningTimer(val startedAt: Long)

class Prefs(private val context: Context) {
    private val timerStart = longPreferencesKey("timer_started_at")
    private val examDateKey = stringPreferencesKey("exam_date")
    private val serverUrlKey = stringPreferencesKey("server_url")
    private val tokenKey = stringPreferencesKey("sync_token")
    private val cursorKey = longPreferencesKey("sync_cursor")
    private val lastSyncAtKey = longPreferencesKey("last_sync_at")
    private val lastSyncErrorKey = stringPreferencesKey("last_sync_error")

    val syncConfig: Flow<SyncConfig?> = context.dataStore.data.map { p ->
        val url = p[serverUrlKey]
        val token = p[tokenKey]
        if (url.isNullOrBlank() || token.isNullOrBlank()) null else SyncConfig(url, token)
    }

    val syncStatus: Flow<SyncStatus?> = context.dataStore.data.map { p ->
        p[lastSyncAtKey]?.let { SyncStatus(it, p[lastSyncErrorKey]) }
    }

    suspend fun cursor(): Long = context.dataStore.data.first()[cursorKey] ?: 0L

    suspend fun setSyncConfig(config: SyncConfig?) {
        context.dataStore.edit { p ->
            if (config == null) {
                p.remove(serverUrlKey); p.remove(tokenKey)
            } else {
                p[serverUrlKey] = config.serverUrl.trim().trimEnd('/')
                p[tokenKey] = config.token.trim()
            }
            // 同期先が変わったら最初から受け取り直す
            p.remove(cursorKey); p.remove(lastSyncAtKey); p.remove(lastSyncErrorKey)
        }
    }

    suspend fun setCursor(cursor: Long) {
        context.dataStore.edit { it[cursorKey] = cursor }
    }

    suspend fun setSyncStatus(status: SyncStatus) {
        context.dataStore.edit { p ->
            p[lastSyncAtKey] = status.at
            if (status.error == null) p.remove(lastSyncErrorKey) else p[lastSyncErrorKey] = status.error
        }
    }

    val runningTimer: Flow<RunningTimer?> = context.dataStore.data.map { p ->
        p[timerStart]?.let { RunningTimer(it) }
    }

    val examDate: Flow<LocalDate?> = context.dataStore.data.map { p ->
        p[examDateKey]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }

    suspend fun currentTimer(): RunningTimer? = runningTimer.first()

    suspend fun setTimer(timer: RunningTimer?) {
        context.dataStore.edit { p ->
            if (timer == null) p.remove(timerStart) else p[timerStart] = timer.startedAt
        }
    }

    suspend fun setExamDate(date: LocalDate?) {
        context.dataStore.edit { p ->
            if (date == null) p.remove(examDateKey) else p[examDateKey] = date.toString()
        }
    }
}
