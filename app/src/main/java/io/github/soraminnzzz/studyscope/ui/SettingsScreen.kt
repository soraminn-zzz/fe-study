package io.github.soraminnzzz.studyscope.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.soraminnzzz.studyscope.data.SyncConfig
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val syncTimeFormat = DateTimeFormatter.ofPattern("M/d H:mm")

@Composable
fun SettingsScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val examDate by vm.examDate.collectAsStateWithLifecycle()
    val config by vm.syncConfig.collectAsStateWithLifecycle()
    val status by vm.syncStatus.collectAsStateWithLifecycle()
    val dirty by vm.dirtyCount.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()

    var dateInput by remember(examDate) { mutableStateOf(examDate?.toString() ?: "") }
    val parsedDate = runCatching { LocalDate.parse(dateInput.trim()) }.getOrNull()
    var url by remember(config) { mutableStateOf(config?.serverUrl ?: "") }
    val tokenState = rememberTextFieldState(config?.token ?: "")
    LaunchedEffect(config) { tokenState.setTextAndPlaceCursorAtEnd(config?.token ?: "") }
    val token = tokenState.text.toString()
    val urlOk = url.trim().let { it.startsWith("https://") || it.startsWith("http://") }
    var confirmResend by remember { mutableStateOf(false) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("設定", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            dateInput, { dateInput = it },
            label = { Text("試験日（例: 2027-01-20）") },
            singleLine = true,
            isError = dateInput.isNotBlank() && parsedDate == null,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = parsedDate != null, onClick = { vm.setExamDate(parsedDate) }) { Text("保存") }
            OutlinedButton(enabled = examDate != null, onClick = { vm.setExamDate(null) }) { Text("消す") }
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))

        Text("同期", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            url, { url = it },
            label = { Text("サーバー（例: https://my-pc.tailxxxx.ts.net）") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedSecureTextField(
            state = tokenState,
            label = { Text("トークン") },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = urlOk && token.isNotBlank(),
                onClick = { vm.setSyncConfig(SyncConfig(url, token)) },
            ) { Text("保存して同期") }
            OutlinedButton(enabled = config != null && !syncing, onClick = { vm.syncNow() }) {
                Text(if (syncing) "同期中…" else "今すぐ同期")
            }
        }
        val s = status
        val statusText = when {
            config == null -> "未設定（記録はこの端末だけに保存）"
            s == null -> "まだ同期していません"
            s.error != null -> "同期できませんでした: ${s.error}"
            else -> "最終同期 " + Instant.ofEpochMilli(s.at).atZone(ZoneId.systemDefault()).format(syncTimeFormat)
        } + if (config != null && dirty > 0) "・未送信 ${dirty}件" else ""
        Text(
            statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (s?.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (config != null) {
            TextButton(onClick = { confirmResend = true }) { Text("この端末の記録を全部送り直す") }
        }
    }

    if (confirmResend) {
        AlertDialog(
            onDismissRequest = { confirmResend = false },
            title = { Text("全部送り直しますか？") },
            text = { Text("サーバーのデータを作り直したときに使います。端末の記録は消えません。") },
            confirmButton = { TextButton(onClick = { vm.resendAll(); confirmResend = false }) { Text("送り直す") } },
            dismissButton = { TextButton(onClick = { confirmResend = false }) { Text("やめる") } },
        )
    }
}
