package io.github.soraminnzzz.studyscope.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.soraminnzzz.studyscope.data.Category
import kotlinx.coroutines.delay

@Composable
fun RecordScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val timer by vm.timer.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    var category by rememberSaveable { mutableStateOf(Category.TECHNOLOGY) }
    var stoppedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var addSession by remember { mutableStateOf(false) }
    var addProblems by remember { mutableStateOf(false) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("記録", style = MaterialTheme.typography.headlineSmall)

        val t = timer
        if (t == null) {
            Text("分野", style = MaterialTheme.typography.titleSmall)
            CategoryPicker(category, { category = it })
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    vm.startTimer(category)
                },
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) { Text("開始", style = MaterialTheme.typography.titleLarge) }
        } else {
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(t.startedAt) {
                while (true) {
                    now = System.currentTimeMillis()
                    delay(1_000)
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("計測中: ${t.category.label}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        formatElapsed(now - t.startedAt),
                        style = MaterialTheme.typography.displayMedium.copy(fontFamily = FontFamily.Monospace),
                    )
                }
            }
            Button(onClick = { stoppedAt = vm.now() }, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("停止して記録", style = MaterialTheme.typography.titleLarge)
            }
            TextButton(onClick = { confirmDiscard = true }) { Text("計測を取り消す（記録しない）") }

            stoppedAt?.let { end ->
                FinishDialog(
                    initialCategory = t.category,
                    durationMs = end - t.startedAt,
                    onSave = { cat, solved, correct, note ->
                        vm.finishTimer(end, cat, solved, correct, note)
                        stoppedAt = null
                    },
                    onDismiss = { stoppedAt = null },
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("今日", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("学習時間", formatDuration(today.studyMs))
                    Stat("問題数", "${today.solved}問")
                    Stat("正答率", formatAccuracy(today.accuracy))
                }
            }
        }

        Text("あとから入力", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { addSession = true }, Modifier.weight(1f)) { Text("勉強時間を追加") }
            OutlinedButton(onClick = { addProblems = true }, Modifier.weight(1f)) { Text("問題数を記録") }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("計測を取り消しますか？") },
            text = { Text("この計測の時間は記録されません。") },
            confirmButton = {
                TextButton(onClick = { vm.discardTimer(); confirmDiscard = false }) { Text("取り消す") }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("続ける") } },
        )
    }
    if (addSession) {
        SessionEditDialog(
            initial = null, now = vm.now(),
            onSave = { s, e, c, note -> vm.saveSession(null, s, e, c, note); addSession = false },
            onDelete = null, onDismiss = { addSession = false },
        )
    }
    if (addProblems) {
        ProblemEditDialog(
            initial = null, now = vm.now(),
            onSave = { at, c, solved, correct, src -> vm.saveProblemLog(null, null, at, c, solved, correct, src); addProblems = false },
            onDelete = null, onDismiss = { addProblems = false },
        )
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}
