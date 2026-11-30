package io.github.soraminnzzz.studyscope

import android.app.Application
import androidx.glance.appwidget.updateAll
import io.github.soraminnzzz.studyscope.data.AppDatabase
import io.github.soraminnzzz.studyscope.data.Prefs
import io.github.soraminnzzz.studyscope.data.StudyRepository
import io.github.soraminnzzz.studyscope.timer.TimerNotifier
import io.github.soraminnzzz.studyscope.widget.StudyWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class StudyScopeApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository: StudyRepository by lazy {
        StudyRepository(AppDatabase.create(this), Prefs(this))
    }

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
        // 記録が変わったらウィジェットを描き直す（最初の1回は起動時の読み込みなので飛ばす）。
        appScope.launch {
            combine(repository.sessions, repository.problemLogs, repository.runningTimer) { _, _, _ -> }
                .drop(1)
                .debounce(500)
                .collect { StudyWidget().updateAll(this@StudyScopeApp) }
        }
    }
}
