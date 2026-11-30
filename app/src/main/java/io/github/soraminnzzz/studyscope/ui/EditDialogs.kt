package io.github.soraminnzzz.studyscope.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.soraminnzzz.studyscope.data.Category
import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.StudySession
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val zone: ZoneId get() = ZoneId.systemDefault()
private val hm = DateTimeFormatter.ofPattern("H:mm")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryPicker(selected: Category, onSelect: (Category) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Category.entries.forEach { c ->
            FilterChip(
                selected = c == selected,
                onClick = { onSelect(c) },
                label = { Text("${c.label}（${c.subject}）") },
            )
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(5)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun DateTimeFields(date: String, onDate: (String) -> Unit, time: String, onTime: (String) -> Unit, timeLabel: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(date, onDate, label = { Text("日付 (2026-11-30)") }, singleLine = true, modifier = Modifier.weight(1.4f))
        OutlinedTextField(time, onTime, label = { Text(timeLabel) }, singleLine = true, modifier = Modifier.weight(1f))
    }
}

private fun parseDateTime(date: String, time: String): Long? = runCatching {
    LocalDate.parse(date.trim()).atTime(LocalTime.parse(time.trim(), hm)).atZone(zone).toInstant().toEpochMilli()
}.getOrNull()

/** 解いた数・正解数の入力チェック。両方空なら (0, 0)。おかしければ null。 */
private fun parseProblems(solved: String, correct: String): Pair<Int, Int>? {
    if (solved.isBlank() && correct.isBlank()) return 0 to 0
    val s = solved.toIntOrNull() ?: return null
    val c = correct.ifBlank { "0" }.toIntOrNull() ?: return null
    return if (c in 0..s) s to c else null
}

/** ストップウォッチを止めたときの記録ダイアログ。 */
@Composable
fun FinishDialog(
    initialCategory: Category,
    durationMs: Long,
    onSave: (Category, Int, Int, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var category by remember { mutableStateOf(initialCategory) }
    var solved by remember { mutableStateOf("") }
    var correct by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val problems = parseProblems(solved, correct)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("記録する（${formatDuration(durationMs)}）") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryPicker(category, { category = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("解いた数", solved, { solved = it }, Modifier.weight(1f))
                    NumberField("正解数", correct, { correct = it }, Modifier.weight(1f))
                }
                if (problems == null) ErrorText("正解数は解いた数以下にしてください")
                OutlinedTextField(note, { note = it }, label = { Text("メモ（任意）") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = problems != null, onClick = { problems?.let { onSave(category, it.first, it.second, note) } }) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("計測を続ける") } },
    )
}

/** 時間の記録の追加・修正。[initial] が null なら追加。 */
@Composable
fun SessionEditDialog(
    initial: StudySession?,
    now: Long,
    onSave: (startedAt: Long, endedAt: Long, Category, String) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val start0 = Instant.ofEpochMilli(initial?.startedAt ?: (now - 30 * 60_000)).atZone(zone)
    var category by remember { mutableStateOf(initial?.let { Category.fromCode(it.category) } ?: Category.TECHNOLOGY) }
    var date by remember { mutableStateOf(start0.toLocalDate().toString()) }
    var time by remember { mutableStateOf(start0.format(hm)) }
    var minutes by remember { mutableStateOf(((initial?.durationMs ?: (30 * 60_000L)) / 60_000).toString()) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    val start = parseDateTime(date, time)
    val min = minutes.toIntOrNull()
    val valid = start != null && min != null && min in 1..(24 * 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "勉強時間を追加" else "勉強時間を修正") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryPicker(category, { category = it })
                DateTimeFields(date, { date = it }, time, { time = it }, "開始 (9:30)")
                NumberField("時間（分）", minutes, { minutes = it }, Modifier.fillMaxWidth())
                if (!valid) ErrorText("日付・時刻・時間（1〜1440分）を確認してください")
                OutlinedTextField(note, { note = it }, label = { Text("メモ（任意）") }, modifier = Modifier.fillMaxWidth())
                onDelete?.let { TextButton(onClick = it) { Text("この記録を削除", color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(start!!, start + min!! * 60_000L, category, note) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("やめる") } },
    )
}

/** 問題数の記録の追加・修正。 */
@Composable
fun ProblemEditDialog(
    initial: ProblemLog?,
    now: Long,
    onSave: (recordedAt: Long, Category, solved: Int, correct: Int, source: String) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val at0 = Instant.ofEpochMilli(initial?.recordedAt ?: now).atZone(zone)
    var category by remember { mutableStateOf(initial?.let { Category.fromCode(it.category) } ?: Category.TECHNOLOGY) }
    var date by remember { mutableStateOf(at0.toLocalDate().toString()) }
    var time by remember { mutableStateOf(at0.format(hm)) }
    var solved by remember { mutableStateOf(initial?.solved?.toString() ?: "") }
    var correct by remember { mutableStateOf(initial?.correct?.toString() ?: "") }
    var source by remember { mutableStateOf(initial?.source ?: "") }
    val at = parseDateTime(date, time)
    val problems = parseProblems(solved, correct)
    val valid = at != null && problems != null && problems.first > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "問題数を記録" else "問題数の記録を修正") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryPicker(category, { category = it })
                DateTimeFields(date, { date = it }, time, { time = it }, "時刻 (21:00)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("解いた数", solved, { solved = it }, Modifier.weight(1f))
                    NumberField("正解数", correct, { correct = it }, Modifier.weight(1f))
                }
                if (!valid) ErrorText("解いた数は1以上、正解数は解いた数以下にしてください")
                OutlinedTextField(source, { source = it }, label = { Text("問題の出どころ（任意。例: 過去問道場）") }, modifier = Modifier.fillMaxWidth())
                onDelete?.let { TextButton(onClick = it) { Text("この記録を削除", color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(at!!, category, problems!!.first, problems.second, source) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("やめる") } },
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}
