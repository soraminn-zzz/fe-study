package io.github.soraminnzzz.studyscope.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

@Composable
fun RecordScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val timer by vm.timer.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val stopped by vm.justStopped.collectAsStateWithLifecycle()
    var addSession by remember { mutableStateOf(false) }
    var addProblems by remember { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer) {
        while (timer != null) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    Column(
        modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Text("今日", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val t = timer
        Text(
            if (t == null) formatDuration(today.studyMs) else formatElapsed(now - t.startedAt),
            style = MaterialTheme.typography.displayLarge.copy(fontFamily = if (t == null) null else FontFamily.Monospace),
        )
        Text(
            if (t == null) "${today.solved}問・正答率 ${formatAccuracy(today.accuracy)}" else "計測中",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        if (t == null) {
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    vm.startTimer()
                },
                modifier = Modifier.fillMaxWidth().height(72.dp),
            ) { Text("開始", style = MaterialTheme.typography.titleLarge) }
        } else {
            Button(
                onClick = { vm.stopTimer() },
                modifier = Modifier.fillMaxWidth().height(72.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text("停止", style = MaterialTheme.typography.titleLarge) }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { addSession = true }) { Text("時間を手入力") }
            TextButton(onClick = { addProblems = true }) { Text("問題数を手入力") }
        }
    }

    stopped?.let { s ->
        AfterStopDialog(
            durationMs = s.durationMs,
            onSave = { solved, correct ->
                vm.saveProblemLog(null, s.id, s.endedAt, solved, correct)
                vm.justStopped.value = null
            },
            onSkip = { vm.justStopped.value = null },
        )
    }
    if (addSession) {
        SessionEditDialog(
            initial = null, now = vm.now(),
            onSave = { s, e -> vm.saveSession(null, s, e); addSession = false },
            onDelete = null, onDismiss = { addSession = false },
        )
    }
    if (addProblems) {
        ProblemEditDialog(
            initial = null, now = vm.now(),
            onSave = { at, solved, correct -> vm.saveProblemLog(null, null, at, solved, correct); addProblems = false },
            onDelete = null, onDismiss = { addProblems = false },
        )
    }
}
