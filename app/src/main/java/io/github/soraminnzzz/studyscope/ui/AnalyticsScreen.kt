package io.github.soraminnzzz.studyscope.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.soraminnzzz.studyscope.analytics.Metric
import io.github.soraminnzzz.studyscope.analytics.Period
import io.github.soraminnzzz.studyscope.analytics.change
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun AnalyticsScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val result by vm.analytics.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val metric by vm.metric.collectAsStateWithLifecycle()
    val examDate by vm.examDate.collectAsStateWithLifecycle()

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("アナリティクス", style = MaterialTheme.typography.headlineSmall)
            examDate?.let { d ->
                val days = ChronoUnit.DAYS.between(LocalDate.now(), d)
                if (days >= 0) Text("試験まで あと${days}日", style = MaterialTheme.typography.titleSmall)
            }
        }

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Period.entries.forEachIndexed { i, p ->
                SegmentedButton(
                    selected = p == period,
                    onClick = { vm.period.value = p },
                    shape = SegmentedButtonDefaults.itemShape(i, Period.entries.size),
                ) { Text(p.label) }
            }
        }

        val r = result ?: return@Column

        // 指標カード。タップしたものがグラフに出る。
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric.entries.forEach { m ->
                val selected = m == metric
                OutlinedCard(
                    onClick = { vm.metric.value = m },
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(if (selected) 2.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(m.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatMetric(m, r.current), style = MaterialTheme.typography.titleMedium)
                        Text(formatChange(change(m, r.current, r.previous)), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${metric.label}・${if (period == Period.TODAY) "時間ごと（昨日と比較）" else "日ごと（前の${period.label}と比較）"}",
                    style = MaterialTheme.typography.titleSmall,
                )
                ComparisonChart(r.currentBuckets, r.previousBuckets, metric)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("分野別の${metric.label}（${period.label}）", style = MaterialTheme.typography.titleSmall)
                CategoryBars(r.byCategory, metric)
            }
        }
    }
}
