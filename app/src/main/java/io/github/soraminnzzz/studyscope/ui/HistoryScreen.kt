package io.github.soraminnzzz.studyscope.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.soraminnzzz.studyscope.data.Category
import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.StudySession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private sealed interface Entry {
    val at: Long
    data class S(val s: StudySession) : Entry { override val at get() = s.startedAt }
    data class P(val p: ProblemLog) : Entry { override val at get() = p.recordedAt }
}

private val dayFormat = DateTimeFormatter.ofPattern("M月d日（E）", Locale.JAPANESE)

@Composable
fun HistoryScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val logs by vm.problemLogs.collectAsStateWithLifecycle()
    var editSession by remember { mutableStateOf<StudySession?>(null) }
    var editLog by remember { mutableStateOf<ProblemLog?>(null) }
    val zone = ZoneId.systemDefault()

    val grouped: Map<LocalDate, List<Entry>> = remember(sessions, logs) {
        (sessions.map { Entry.S(it) } + logs.map { Entry.P(it) })
            .sortedByDescending { it.at }
            .groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }
    }

    Column(modifier.fillMaxSize()) {
        Text("履歴", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(16.dp))
        if (grouped.isEmpty()) {
            Text("まだ記録がありません。", Modifier.padding(16.dp))
        }
        LazyColumn(Modifier.fillMaxSize()) {
            grouped.forEach { (day, entries) ->
                item(key = day.toString()) {
                    Text(
                        day.format(dayFormat),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
                items(entries, key = { e -> if (e is Entry.S) "s" + e.s.id else "p" + (e as Entry.P).p.id }) { e ->
                    when (e) {
                        is Entry.S -> ListItem(
                            modifier = Modifier.fillMaxWidth().clickable { editSession = e.s },
                            supportingContent = {
                                Text("${formatTime(e.s.startedAt)}〜${formatTime(e.s.endedAt)}" +
                                    if (e.s.note.isNotBlank()) "  ${e.s.note}" else "")
                            },
                        ) { Text("${formatDuration(e.s.durationMs)}  ${Category.fromCode(e.s.category).label}") }
                        is Entry.P -> ListItem(
                            modifier = Modifier.fillMaxWidth().clickable { editLog = e.p },
                            supportingContent = {
                                Text(formatTime(e.p.recordedAt) + if (e.p.source.isNotBlank()) "  ${e.p.source}" else "")
                            },
                        ) {
                            Text("${e.p.solved}問中${e.p.correct}問正解（${formatAccuracy(e.p.correct.toDouble() / e.p.solved)}）  ${Category.fromCode(e.p.category).label}")
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    editSession?.let { s ->
        SessionEditDialog(
            initial = s, now = vm.now(),
            onSave = { start, end, c, note -> vm.saveSession(s.id, start, end, c, note); editSession = null },
            onDelete = { vm.deleteSession(s.id); editSession = null },
            onDismiss = { editSession = null },
        )
    }
    editLog?.let { l ->
        ProblemEditDialog(
            initial = l, now = vm.now(),
            onSave = { at, c, solved, correct, src -> vm.saveProblemLog(l.id, l.sessionId, at, c, solved, correct, src); editLog = null },
            onDelete = { vm.deleteProblemLog(l.id); editLog = null },
            onDismiss = { editLog = null },
        )
    }
}
