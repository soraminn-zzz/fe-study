package io.github.soraminnzzz.studyscope.timer

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import io.github.soraminnzzz.studyscope.MainActivity
import io.github.soraminnzzz.studyscope.R
import io.github.soraminnzzz.studyscope.data.RunningTimer

/**
 * 計測中であることを通知に出す。経過時間は通知のクロノメーターが表示するので、
 * 常駐サービスは使わない（計測の正本は保存した開始時刻）。
 */
object TimerNotifier {
    private const val CHANNEL_ID = "timer"
    private const val NOTIFICATION_ID = 1

    fun show(context: Context, timer: RunningTimer) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.timer_channel_name), NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle("計測中: ${timer.category.label}")
            .setContentText("タップして停止・記録")
            .setWhen(timer.startedAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }
}
