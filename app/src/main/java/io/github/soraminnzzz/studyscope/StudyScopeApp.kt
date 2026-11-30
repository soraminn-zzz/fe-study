package io.github.soraminnzzz.studyscope

import android.app.Application
import io.github.soraminnzzz.studyscope.data.AppDatabase
import io.github.soraminnzzz.studyscope.data.Prefs
import io.github.soraminnzzz.studyscope.data.StudyRepository
import io.github.soraminnzzz.studyscope.timer.TimerNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StudyScopeApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository: StudyRepository by lazy {
        StudyRepository(AppDatabase.create(this), Prefs(this))
    }

    override fun onCreate() {
        super.onCreate()
        // 計測の状態に通知を合わせる（アプリを開き直したときも出し直す）。
        appScope.launch {
            repository.runningTimer.collect { timer ->
                if (timer == null) TimerNotifier.cancel(this@StudyScopeApp)
                else TimerNotifier.show(this@StudyScopeApp, timer)
            }
        }
    }
}
