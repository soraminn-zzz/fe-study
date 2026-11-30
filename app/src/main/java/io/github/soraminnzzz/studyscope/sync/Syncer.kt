package io.github.soraminnzzz.studyscope.sync

import io.github.soraminnzzz.studyscope.data.StudyRepository
import io.github.soraminnzzz.studyscope.data.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * 1回の同期: 未送信の記録を送り、サーバー側の新しい変更を受け取って取り込む。
 * 同時に2つ走らないようにする（WorkManager とボタンが重なっても大丈夫なように）。
 */
class Syncer(private val repo: StudyRepository) {
    private val mutex = Mutex()

    sealed interface Outcome {
        data object NotConfigured : Outcome
        data object Done : Outcome
        /** 通信の失敗など、あとでやり直せば通るかもしれないもの。 */
        data class Retryable(val message: String) : Outcome
        /** トークン違いなど、設定を直さないと通らないもの。 */
        data class Failed(val message: String) : Outcome
    }

    suspend fun syncOnce(): Outcome = mutex.withLock {
        val config = repo.prefs.syncConfig.first() ?: return Outcome.NotConfigured
        val sessions = repo.dirtySessions()
        val logs = repo.dirtyProblemLogs()
        val since = repo.prefs.cursor()
        val outcome = try {
            val result = withContext(Dispatchers.IO) { SyncClient(config.serverUrl, config.token).sync(since, sessions, logs) }
            repo.markSent(sessions, logs)
            repo.applyRemote(result.sessions, result.problemLogs)
            repo.prefs.setCursor(result.cursor)
            Outcome.Done
        } catch (e: SyncHttpException) {
            if (e.status == 401) Outcome.Failed("トークンが違います")
            else if (e.status in 400..499) Outcome.Failed("サーバーが受け付けませんでした（${e.message}）")
            else Outcome.Retryable("サーバーのエラー（${e.message}）")
        } catch (e: IOException) {
            Outcome.Retryable("つながりません（${e.javaClass.simpleName}）")
        } catch (e: org.json.JSONException) {
            Outcome.Failed("サーバーの応答が読めません")
        }
        repo.prefs.setSyncStatus(
            SyncStatus(
                at = repo.now(),
                error = when (outcome) {
                    is Outcome.Retryable -> outcome.message
                    is Outcome.Failed -> outcome.message
                    else -> null
                },
            )
        )
        outcome
    }
}
