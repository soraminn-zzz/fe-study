package io.github.soraminnzzz.studyscope.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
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
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.soraminnzzz.studyscope.MainActivity
import io.github.soraminnzzz.studyscope.R
import io.github.soraminnzzz.studyscope.StudyScopeApp
import io.github.soraminnzzz.studyscope.analytics.AnalyticsResult
import io.github.soraminnzzz.studyscope.analytics.Metric
import io.github.soraminnzzz.studyscope.analytics.Period
import io.github.soraminnzzz.studyscope.analytics.Totals
import io.github.soraminnzzz.studyscope.analytics.analyze
import io.github.soraminnzzz.studyscope.analytics.change
import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.RunningTimer
import io.github.soraminnzzz.studyscope.data.StudySession
import kotlinx.coroutines.flow.combine
import io.github.soraminnzzz.studyscope.ui.formatAccuracy
import io.github.soraminnzzz.studyscope.ui.formatChange
import io.github.soraminnzzz.studyscope.ui.formatDuration
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

private data class WidgetData(val today: Totals, val timer: RunningTimer?, val week: AnalyticsResult)

/** 線の色（dataviz 参照パレットの先頭3色。明るい背景用／暗い背景用）。 */
private class LineColor(val day: Color, val night: Color)

private val LINE_COLORS = mapOf(
    Metric.STUDY_TIME to LineColor(Color(0xFF257DE0), Color(0xFF338CED)),
    Metric.SOLVED to LineColor(Color(0xFFF47230), Color(0xFFE76624)),
    Metric.ACCURACY to LineColor(Color(0xFF00B894), Color(0xFF00A888)),
)

private val LABEL_WIDTH = 150.dp

/** 4×2 のウィジェット。直近7日の学習時間・問題数・正答率を1つのグラフに重ね、右に色の説明を置く。 */
class StudyWidget : GlanceAppWidget() {
    // 4×2 の実際の大きさは端末で違うので、候補から入る一番大きいものを選ばせる（LocalSize がその大きさになる）。
    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(250.dp, 110.dp),
            DpSize(280.dp, 130.dp),
            DpSize(310.dp, 150.dp),
            DpSize(340.dp, 170.dp),
            DpSize(380.dp, 190.dp),
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as StudyScopeApp).repository
        val flow = combine(repo.sessions, repo.problemLogs, repo.runningTimer) { s, l, t -> compute(repo.now(), s, l, t) }
        val initial = flow.first()
        provideContent {
            // 表示している間に記録が変わったら、その場で描き直す
            val data by flow.collectAsState(initial)
            GlanceTheme { Content(data) }
        }
    }

    private fun compute(nowMs: Long, sessions: List<StudySession>, logs: List<ProblemLog>, timer: RunningTimer?): WidgetData {
        val now = Instant.ofEpochMilli(nowMs)
        val zone = ZoneId.systemDefault()
        return WidgetData(
            today = analyze(sessions, logs, Period.TODAY, now, zone).current,
            timer = timer,
            week = analyze(sessions, logs, Period.DAYS_7, now, zone),
        )
    }

    @Composable
    private fun Content(data: WidgetData) {
        val context = LocalContext.current
        Column(
            GlanceModifier.fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .cornerRadius(16.dp)
                .padding(12.dp)
                .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
        ) {
            Header(data)
            Spacer(GlanceModifier.height(6.dp))
            Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                Chart(data.week, GlanceModifier.defaultWeight())
                Spacer(GlanceModifier.width(10.dp))
                Legend(data.week)
            }
        }
    }

    /** 上の行: 今日の時間（計測中は開始時刻）と開始／停止。 */
    @Composable
    private fun Header(data: WidgetData) {
        val context = LocalContext.current
        val t = data.timer
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (t == null) {
                Text(
                    "今日 ${formatDuration(data.today.studyMs)}",
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
            } else {
                // 経過時間は Chronometer に任せる（ランチャー側で毎秒進むので、ウィジェットを描き直さなくてよい）
                val views = RemoteViews(context.packageName, R.layout.widget_chronometer).apply {
                    val base = SystemClock.elapsedRealtime() - (System.currentTimeMillis() - t.startedAt)
                    setChronometer(R.id.chronometer, base, "計測中 %s", true)
                }
                Box(GlanceModifier.defaultWeight()) { AndroidRemoteViews(views) }
            }
            val action: Action = if (t == null) {
                actionRunCallback<StartTimerAction>()
            } else {
                // 停止はアプリを開いて行う（止めたあとに問題数を入力するため）
                actionStartActivity(Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_STOP_TIMER, true))
            }
            Box(
                GlanceModifier
                    .background(if (t == null) GlanceTheme.colors.primary else GlanceTheme.colors.error)
                    .cornerRadius(16.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clickable(action),
            ) {
                Text(
                    if (t == null) "開始" else "停止",
                    style = TextStyle(
                        color = if (t == null) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onError,
                        fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }

    @Composable
    private fun Chart(week: AnalyticsResult, modifier: GlanceModifier) {
        val context = LocalContext.current
        val size = LocalSize.current
        val density = context.resources.displayMetrics.density
        val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        // ウィジェットの大きさから、見出しの行・説明の列・余白を引いた残り
        val widthDp = (size.width - 24.dp - LABEL_WIDTH - 10.dp).value.coerceAtLeast(40f)
        val heightDp = (size.height - 24.dp - 30.dp).value.coerceAtLeast(30f)
        val lines = Metric.entries.map { m ->
            val values = week.currentBuckets.map { it.totals.value(m) }
            val max = if (m == Metric.ACCURACY) 100.0 else (values.filterNotNull().maxOrNull() ?: 0.0)
            val c = LINE_COLORS.getValue(m)
            ChartLine(values, max, (if (dark) c.night else c.day).toArgb())
        }
        val bmp = renderLines(
            lines, (widthDp * density).toInt(), (heightDp * density).toInt(), density,
            gridColor = if (dark) 0xFF444444.toInt() else 0xFFE3E3E3.toInt(),
        )
        Image(
            provider = ImageProvider(bmp),
            contentDescription = "直近7日の学習時間・問題数・正答率",
            contentScale = ContentScale.Fit,
            modifier = modifier.height(heightDp.dp),
        )
    }

    /** 右の列: 色の説明。直近7日の合計と、前の7日との比較。 */
    @Composable
    private fun Legend(week: AnalyticsResult) {
        Column(GlanceModifier.width(LABEL_WIDTH)) {
            Text("直近7日", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp))
            Metric.entries.forEach { m ->
                val c = LINE_COLORS.getValue(m)
                Row(GlanceModifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(GlanceModifier.size(8.dp).cornerRadius(4.dp).background(ColorProvider(c.day, c.night))) {}
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        "${shortLabel(m)} ${shortValue(m, week.current)}  ${formatChange(change(m, week.current, week.previous))}",
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun shortLabel(m: Metric) = when (m) {
    Metric.STUDY_TIME -> "時間"
    Metric.SOLVED -> "問題"
    Metric.ACCURACY -> "正答率"
}

/** 説明の列は狭いので短く書く（例: 5.3時間、120問、72%）。 */
private fun shortValue(m: Metric, t: Totals): String = when (m) {
    Metric.STUDY_TIME -> {
        val min = t.studyMs / 60_000.0
        if (min < 60) "${min.roundToInt()}分" else "%.1f時間".format(min / 60)
    }
    Metric.SOLVED -> "${t.solved}問"
    Metric.ACCURACY -> formatAccuracy(t.accuracy)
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
