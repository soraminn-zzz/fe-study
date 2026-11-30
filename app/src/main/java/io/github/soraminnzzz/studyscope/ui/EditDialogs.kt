package io.github.soraminnzzz.studyscope.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import io.github.soraminnzzz.studyscope.data.ProblemLog
import io.github.soraminnzzz.studyscope.data.StudySession
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val zone: ZoneId get() = ZoneId.systemDefault()
private val hm = DateTimeFormatter.ofPattern("H:mm")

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
private fun ProblemFields(solved: String, onSolved: (String) -> Unit, correct: String, onCorrect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("解いた数", solved, onSolved, Modifier.weight(1f))
        NumberField("正解数", correct, onCorrect, Modifier.weight(1f))
    }
}

@Composable
private fun DateTimeFields(date: String, onDate: (String) -> Unit, time: String, onTime: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(date, onDate, label = { Text("日付") }, singleLine = true, modifier = Modifier.weight(1.4f))
        OutlinedTextField(time, onTime, label = { Text("時刻") }, singleLine = true, modifier = Modifier.weight(1f))
    }
}

private fun parseDateTime(date: String, time: String): Long? = runCatching {
    LocalDate.parse(date.trim()).atTime(LocalTime.parse(time.trim(), hm)).atZone(zone).toInstant().toEpochMilli()
}.getOrNull()

/** 解いた数が1以上で、正解数が解いた数以下なら (解いた数, 正解数)。 */
private fun parseProblems(solved: String, correct: String): Pair<Int, Int>? {
    val s = solved.toIntOrNull() ?: return null
    val c = correct.ifBlank { "0" }.toIntOrNull() ?: return null
    return if (s >= 1 && c in 0..s) s to c else null
}

/** ストップウォッチを止めた直後。時間はもう保存済みで、問題数は入れても入れなくてもよい。 */
@Composable
fun AfterStopDialog(durationMs: Long, onSave: (solved: Int, correct: Int) -> Unit, onSkip: () -> Unit) {
    var solved by remember { mutableStateOf("") }
    var correct by remember { mutableStateOf("") }
    val problems = parseProblems(solved, correct)
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("${formatDuration(durationMs)} 記録しました") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("問題を解いたら入力してください。", style = MaterialTheme.typography.bodyMedium)
                ProblemFields(solved, { solved = it }, correct, { correct = it })
            }
        },
        confirmButton = {
            TextButton(enabled = problems != null, onClick = { problems?.let { onSave(it.first, it.second) } }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onSkip) { Text("なし") } },
    )
}

/** 時間の記録の追加・修正。[initial] が null なら追加。 */
@Composable
fun SessionEditDialog(
    initial: StudySession?,
    now: Long,
    onSave: (startedAt: Long, endedAt: Long) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val start0 = Instant.ofEpochMilli(initial?.startedAt ?: (now - 30 * 60_000)).atZone(zone)
    var date by remember { mutableStateOf(start0.toLocalDate().toString()) }
    var time by remember { mutableStateOf(start0.format(hm)) }
    var minutes by remember { mutableStateOf(((initial?.durationMs ?: (30 * 60_000L)) / 60_000).toString()) }
    val start = parseDateTime(date, time)
    val min = minutes.toIntOrNull()
    val valid = start != null && min != null && min in 1..(24 * 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "勉強時間を追加" else "勉強時間を修正") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateTimeFields(date, { date = it }, time, { time = it })
                NumberField("時間（分）", minutes, { minutes = it }, Modifier.fillMaxWidth())
                onDelete?.let { TextButton(onClick = it) { Text("削除", color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(start!!, start + min!! * 60_000L) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("やめる") } },
    )
}

/** 問題数の記録の追加・修正。 */
@Composable
fun ProblemEditDialog(
    initial: ProblemLog?,
    now: Long,
    onSave: (recordedAt: Long, solved: Int, correct: Int) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val at0 = Instant.ofEpochMilli(initial?.recordedAt ?: now).atZone(zone)
    var date by remember { mutableStateOf(at0.toLocalDate().toString()) }
    var time by remember { mutableStateOf(at0.format(hm)) }
    var solved by remember { mutableStateOf(initial?.solved?.toString() ?: "") }
    var correct by remember { mutableStateOf(initial?.correct?.toString() ?: "") }
    val at = parseDateTime(date, time)
    val problems = parseProblems(solved, correct)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "問題数を記録" else "問題数を修正") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateTimeFields(date, { date = it }, time, { time = it })
                ProblemFields(solved, { solved = it }, correct, { correct = it })
                onDelete?.let { TextButton(onClick = it) { Text("削除", color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = {
            TextButton(enabled = at != null && problems != null, onClick = { onSave(at!!, problems!!.first, problems.second) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("やめる") } },
    )
}
