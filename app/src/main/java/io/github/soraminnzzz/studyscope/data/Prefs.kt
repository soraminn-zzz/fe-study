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

/** 計測中のストップウォッチ。開始時刻だけを保存するので、アプリが終了しても計測は続く。 */
data class RunningTimer(val startedAt: Long)

class Prefs(private val context: Context) {
    private val timerStart = longPreferencesKey("timer_started_at")
    private val examDateKey = stringPreferencesKey("exam_date")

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
