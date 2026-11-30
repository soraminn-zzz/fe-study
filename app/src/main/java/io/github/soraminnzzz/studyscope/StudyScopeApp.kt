package io.github.soraminnzzz.studyscope

import android.app.Application
import androidx.glance.appwidget.updateAll
import io.github.soraminnzzz.studyscope.data.AppDatabase
import io.github.soraminnzzz.studyscope.data.Prefs
import io.github.soraminnzzz.studyscope.data.StudyRepository
import io.github.soraminnzzz.studyscope.sync.SyncWorker
import io.github.soraminnzzz.studyscope.sync.Syncer
import io.github.soraminnzzz.studyscope.timer.TimerNotifier
import io.github.soraminnzzz.studyscope.widget.StudyWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class StudyScopeApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository: StudyRepository by lazy {
        StudyRepository(AppDatabase.create(this), Prefs(this))
    }

    val syncer: Syncer by lazy { Syncer(repository) }

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        // 計測の状態に通知を合わせる（アプリを開き直したときも出し直す）。
        appScope.launch {
            repository.runningTimer.collect { timer ->
                if (timer == null) TimerNotifier.cancel(this@StudyScopeApp)
                else TimerNotifier.show(this@StudyScopeApp, timer)
            }
        }
        // 起動時と、記録が変わったときにウィジェットを描き直す（起動時も描き直すのは、アプリの外でデータが変わることがあるため）。
        appScope.launch {
            combine(repository.sessions, repository.problemLogs, repository.runningTimer) { _, _, _ -> }
                .debounce(500)
                .collect { StudyWidget().updateAll(this@StudyScopeApp) }
        }
        // 同期: 設定されていれば15分ごと＋未送信の記録ができたらすぐ。
        appScope.launch {
            combine(repository.prefs.syncConfig, repository.dirtyCount) { config, dirty -> config to dirty }
                .debounce(2_000)
                .distinctUntilChanged()
                .collect { (config, dirty) ->
                    if (config == null) return@collect
                    SyncWorker.schedulePeriodic(this@StudyScopeApp)
                    if (dirty > 0) SyncWorker.requestNow(this@StudyScopeApp)
                }
        }
    }
}
