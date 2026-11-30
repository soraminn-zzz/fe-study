package io.github.soraminnzzz.studyscope.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.soraminnzzz.studyscope.analytics.AnalyticsResult
import io.github.soraminnzzz.studyscope.analytics.Metric
import io.github.soraminnzzz.studyscope.analytics.Period
import io.github.soraminnzzz.studyscope.analytics.change
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 最初は3つの指標を小さいグラフで並べ、タップした1つを大きく見る。 */
@Composable
fun AnalyticsScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val result by vm.analytics.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val focused by vm.focusedMetric.collectAsStateWithLifecycle()
    val examDate by vm.examDate.collectAsStateWithLifecycle()

    BackHandler(enabled = focused != null) { vm.focusedMetric.value = null }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (focused != null) {
                TextButton(onClick = { vm.focusedMetric.value = null }) { Text("← すべて") }
            } else {
                Text("分析", style = MaterialTheme.typography.headlineSmall)
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                examDate?.let { d ->
                    val days = ChronoUnit.DAYS.between(LocalDate.now(), d)
                    if (days >= 0) Text("試験まで${days}日", style = MaterialTheme.typography.titleSmall)
                }
            }
        }

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Period.entries.forEachIndexed { i, p ->
                SegmentedButton(
                    selected = p == period,
                    onClick = { vm.period.value = p },
                    shape = SegmentedButtonDefaults.itemShape(i, Period.entries.size),
                    icon = {},
                ) { Text(p.label) }
            }
        }

        val r = result ?: return@Column
        val f = focused
        if (f == null) {
            ChartLegend()
            Metric.entries.forEach { m ->
                Card(onClick = { vm.focusedMetric.value = m }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricHeader(m, r)
                        ComparisonChart(r.currentBuckets, r.previousBuckets, m, compact = true)
                    }
                }
            }
        } else {
            MetricHeader(f, r)
            ChartLegend()
            ComparisonChart(r.currentBuckets, r.previousBuckets, f)
        }
    }
}

@Composable
private fun MetricHeader(metric: Metric, r: AnalyticsResult) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(metric.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatMetric(metric, r.current), style = MaterialTheme.typography.headlineMedium)
        }
        Text(
            formatChange(change(metric, r.current, r.previous)),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
