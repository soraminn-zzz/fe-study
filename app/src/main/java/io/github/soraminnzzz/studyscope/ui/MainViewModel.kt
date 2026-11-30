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
import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.RunningTimer
import io.github.soraminnzzz.studyscope.data.StudySession
import io.github.soraminnzzz.studyscope.data.SyncConfig
import io.github.soraminnzzz.studyscope.data.SyncStatus
import io.github.soraminnzzz.studyscope.sync.Syncer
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
    private val syncer = (app as StudyScopeApp).syncer
    private val sharing = SharingStarted.WhileSubscribed(5_000)

    val period = MutableStateFlow(Period.DAYS_7)

    /** 下のタブ（0=記録）。ウィジェットの停止で記録タブに切り替えるため ViewModel に置く。 */
    val tab = MutableStateFlow(0)

    /** 分析で1つだけ大きく見ている指標。null なら全部を並べる。 */
    val focusedMetric = MutableStateFlow<Metric?>(null)

    /** 止めた直後のセッション。問題数の入力に使う。 */
    val justStopped = MutableStateFlow<StudySession?>(null)

    val timer: StateFlow<RunningTimer?> = repo.runningTimer.stateIn(viewModelScope, sharing, null)
    val sessions: StateFlow<List<StudySession>> = repo.sessions.stateIn(viewModelScope, sharing, emptyList())
    val problemLogs: StateFlow<List<ProblemLog>> = repo.problemLogs.stateIn(viewModelScope, sharing, emptyList())
    val examDate: StateFlow<LocalDate?> = repo.prefs.examDate.stateIn(viewModelScope, sharing, null)
    val syncConfig: StateFlow<SyncConfig?> = repo.prefs.syncConfig.stateIn(viewModelScope, sharing, null)
    val syncStatus: StateFlow<SyncStatus?> = repo.prefs.syncStatus.stateIn(viewModelScope, sharing, null)
    val dirtyCount: StateFlow<Int> = repo.dirtyCount.stateIn(viewModelScope, sharing, 0)
    val syncing = MutableStateFlow(false)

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
            id = "running", startedAt = t.startedAt, endedAt = maxOf(now, t.startedAt), updatedAt = now,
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

    fun startTimer() = viewModelScope.launch { repo.startTimer() }

    /** 押したらすぐ止めて記録する。そのあと問題数を聞く。 */
    fun stopTimer() = viewModelScope.launch { justStopped.value = repo.stopTimer() }

    fun saveSession(id: String?, startedAt: Long, endedAt: Long) =
        viewModelScope.launch { repo.saveSession(id, startedAt, endedAt) }

    fun saveProblemLog(id: String?, sessionId: String?, recordedAt: Long, solved: Int, correct: Int) =
        viewModelScope.launch { repo.saveProblemLog(id, sessionId, recordedAt, solved, correct) }

    fun deleteSession(id: String) = viewModelScope.launch { repo.deleteSession(id) }
    fun deleteProblemLog(id: String) = viewModelScope.launch { repo.deleteProblemLog(id) }
    fun setExamDate(date: LocalDate?) = viewModelScope.launch { repo.prefs.setExamDate(date) }

    fun setSyncConfig(config: SyncConfig?) = viewModelScope.launch {
        repo.prefs.setSyncConfig(config)
        if (config != null) syncNow()
    }

    fun syncNow() = viewModelScope.launch {
        if (syncing.value) return@launch
        syncing.value = true
        try {
            syncer.syncOnce()
        } finally {
            syncing.value = false
        }
    }

    fun resendAll() = viewModelScope.launch {
        repo.resendAll()
        syncNow()
    }
}
