package io.github.soraminnzzz.studyscope.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.soraminnzzz.studyscope.MainActivity
import io.github.soraminnzzz.studyscope.StudyScopeApp
import io.github.soraminnzzz.studyscope.analytics.Change
import io.github.soraminnzzz.studyscope.analytics.Metric
import io.github.soraminnzzz.studyscope.analytics.Period
import io.github.soraminnzzz.studyscope.analytics.analyze
import io.github.soraminnzzz.studyscope.analytics.change
import io.github.soraminnzzz.studyscope.data.RunningTimer
import io.github.soraminnzzz.studyscope.ui.formatChange
import io.github.soraminnzzz.studyscope.ui.formatDuration
import io.github.soraminnzzz.studyscope.ui.formatTime
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId

/** ウィジェットに出す値（描くたびに DB から計算する）。 */
private data class WidgetData(
    val todayMs: Long,
    val timer: RunningTimer?,
    val weekMs: Long,
    val weekChange: Change,
    val weekCurrent: List<Double>,
    val weekPrevious: List<Double>,
)

class StudyWidget : GlanceAppWidget() {
    companion object {
        private val SMALL = DpSize(110.dp, 110.dp)
        private val WIDE = DpSize(250.dp, 110.dp)
    }

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = load(context)
        provideContent { GlanceTheme { Content(data) } }
    }

    private suspend fun load(context: Context): WidgetData {
        val repo = (context.applicationContext as StudyScopeApp).repository
        val now = repo.now()
        val timer = repo.runningTimer.first()
        val sessions = repo.sessions.first()
        val logs = repo.problemLogs.first()
        val zone = ZoneId.systemDefault()
        val today = analyze(sessions, logs, Period.TODAY, Instant.ofEpochMilli(now), zone)
        val week = analyze(sessions, logs, Period.DAYS_7, Instant.ofEpochMilli(now), zone)
        return WidgetData(
            todayMs = today.current.studyMs,
            timer = timer,
            weekMs = week.current.studyMs,
            weekChange = change(Metric.STUDY_TIME, week.current, week.previous),
            weekCurrent = week.currentBuckets.map { it.totals.studyMs / 60_000.0 },
            weekPrevious = week.previousBuckets.map { it.totals.studyMs / 60_000.0 },
        )
    }

    @Composable
    private fun Content(data: WidgetData) {
        val context = LocalContext.current
        val size = LocalSize.current
        val wide = size.width >= WIDE.width
        val openApp = actionStartActivity(Intent(context, MainActivity::class.java))
        Row(
            GlanceModifier.fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .cornerRadius(16.dp)
                .padding(12.dp)
                .clickable(openApp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TodayColumn(data, if (wide) GlanceModifier.width(110.dp).fillMaxHeight() else GlanceModifier.fillMaxSize())
            if (wide) {
                Spacer(GlanceModifier.width(12.dp))
                WeekColumn(data, size.width - 110.dp - 12.dp - 24.dp, size.height - 24.dp)
            }
        }
    }

    @Composable
    private fun TodayColumn(data: WidgetData, modifier: GlanceModifier) {
        val context = LocalContext.current
        val muted = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp)
        Column(modifier, verticalAlignment = Alignment.CenterVertically) {
            val t = data.timer
            Text(if (t == null) "今日" else "計測中", style = muted)
            Text(
                if (t == null) formatDuration(data.todayMs) else "${formatTime(t.startedAt)}〜",
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            Spacer(GlanceModifier.height(8.dp))
            if (t == null) {
                Button("開始", onClick = actionRunCallback<StartTimerAction>(), modifier = GlanceModifier.fillMaxWidth())
            } else {
                // 停止はアプリを開いて行う（止めたあとに問題数を入力するため）
                val stop = Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_STOP_TIMER, true)
                Button("停止", onClick = actionStartActivity(stop), modifier = GlanceModifier.fillMaxWidth())
            }
        }
    }

    @Composable
    private fun WeekColumn(data: WidgetData, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp) {
        val context = LocalContext.current
        val density = context.resources.displayMetrics.density
        val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val chartHeight = (height - 36.dp).coerceAtLeast(24.dp)
        Column(GlanceModifier.fillMaxSize()) {
            Text("7日 ${formatDuration(data.weekMs)}", style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp), maxLines = 1)
            Text(formatChange(data.weekChange), style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp), maxLines = 1)
            Spacer(GlanceModifier.height(4.dp))
            val bmp = renderComparisonChart(
                data.weekCurrent, data.weekPrevious,
                (width.value * density).toInt(), (chartHeight.value * density).toInt(), density, dark,
            )
            Image(
                provider = ImageProvider(bmp),
                contentDescription = "直近7日の学習時間（点線は前の7日）",
                modifier = GlanceModifier.fillMaxWidth().height(chartHeight),
            )
        }
    }
}

class StartTimerAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        (context.applicationContext as StudyScopeApp).repository.startTimer()
        StudyWidget().updateAll(context)
    }
}

class StudyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StudyWidget()
}
