package io.github.soraminnzzz.studyscope.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.soraminnzzz.studyscope.StudyScopeApp
import io.github.soraminnzzz.studyscope.analytics.AnalyticsResult
import io.github.soraminnzzz.studyscope.analytics.Metric
import io.github.soraminnzzz.studyscope.analytics.Period
import io.github.soraminnzzz.studyscope.analytics.Totals
import io.github.soraminnzzz.studyscope.analytics.analyze
import io.github.soraminnzzz.studyscope.data.Category
import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.RunningTimer
import io.github.soraminnzzz.studyscope.data.StudySession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as StudyScopeApp).repository
    private val sharing = SharingStarted.WhileSubscribed(5_000)

    val period = MutableStateFlow(Period.DAYS_7)
    val metric = MutableStateFlow(Metric.STUDY_TIME)

    val timer: StateFlow<RunningTimer?> = repo.runningTimer.stateIn(viewModelScope, sharing, null)
    val sessions: StateFlow<List<StudySession>> = repo.sessions.stateIn(viewModelScope, sharing, emptyList())
    val problemLogs: StateFlow<List<ProblemLog>> = repo.problemLogs.stateIn(viewModelScope, sharing, emptyList())
    val examDate: StateFlow<LocalDate?> = repo.prefs.examDate.stateIn(viewModelScope, sharing, null)

    private val ticker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000)
        }
    }

    private data class Snapshot(val sessions: List<StudySession>, val logs: List<ProblemLog>, val now: Long)

    /** 計測中の時間も「今まで分」として集計に含める。 */
    private val snapshot = combine(repo.sessions, repo.problemLogs, repo.runningTimer, ticker) { s, l, t, now ->
        val withRunning = if (t == null) s else s + StudySession(
            id = "running", startedAt = t.startedAt, endedAt = maxOf(now, t.startedAt),
            category = t.category.code, updatedAt = now,
        )
        Snapshot(withRunning, l, now)
    }

    val analytics: StateFlow<AnalyticsResult?> = combine(snapshot, period) { snap, p ->
        analyze(snap.sessions, snap.logs, p, Instant.ofEpochMilli(snap.now), ZoneId.systemDefault())
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, sharing, null)

    val today: StateFlow<Totals> = snapshot.map { snap ->
        analyze(snap.sessions, snap.logs, Period.TODAY, Instant.ofEpochMilli(snap.now), ZoneId.systemDefault()).current
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, sharing, Totals.ZERO)

    fun now(): Long = repo.now()

    fun startTimer(category: Category) = viewModelScope.launch { repo.startTimer(category) }
    fun discardTimer() = viewModelScope.launch { repo.discardTimer() }
    fun finishTimer(endedAt: Long, category: Category, solved: Int, correct: Int, note: String) =
        viewModelScope.launch { repo.finishTimer(endedAt, category, solved, correct, note) }

    fun saveSession(id: String?, startedAt: Long, endedAt: Long, category: Category, note: String) =
        viewModelScope.launch { repo.saveSession(id, startedAt, endedAt, category, note) }

    fun saveProblemLog(id: String?, sessionId: String?, recordedAt: Long, category: Category, solved: Int, correct: Int, source: String) =
        viewModelScope.launch { repo.saveProblemLog(id, sessionId, recordedAt, category, solved, correct, source) }

    fun deleteSession(id: String) = viewModelScope.launch { repo.deleteSession(id) }
    fun deleteProblemLog(id: String) = viewModelScope.launch { repo.deleteProblemLog(id) }
    fun setExamDate(date: LocalDate?) = viewModelScope.launch { repo.prefs.setExamDate(date) }
}
