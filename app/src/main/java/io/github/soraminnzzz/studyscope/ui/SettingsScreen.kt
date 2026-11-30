package io.github.soraminnzzz.studyscope.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

@Composable
fun SettingsScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val examDate by vm.examDate.collectAsStateWithLifecycle()
    var input by remember(examDate) { mutableStateOf(examDate?.toString() ?: "") }
    val parsed = runCatching { LocalDate.parse(input.trim()) }.getOrNull()

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("設定", style = MaterialTheme.typography.headlineSmall)
        Text("試験日", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            input, { input = it },
            label = { Text("例: 2027-01-20") },
            singleLine = true,
            isError = input.isNotBlank() && parsed == null,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = parsed != null, onClick = { vm.setExamDate(parsed) }) { Text("保存") }
            OutlinedButton(enabled = examDate != null, onClick = { vm.setExamDate(null) }) { Text("消す") }
        }
        Text("アナリティクスの画面に「試験まで あと◯日」が出ます。", style = MaterialTheme.typography.bodySmall)
        Text(
            "記録は今はこの端末の中だけに保存しています。サーバーとの同期は今後追加します。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
