package io.github.soraminnzzz.studyscope

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.soraminnzzz.studyscope.ui.AnalyticsScreen
import io.github.soraminnzzz.studyscope.ui.HistoryScreen
import io.github.soraminnzzz.studyscope.ui.MainViewModel
import io.github.soraminnzzz.studyscope.ui.RecordScreen
import io.github.soraminnzzz.studyscope.ui.SettingsScreen
import io.github.soraminnzzz.studyscope.ui.theme.StudyScopeTheme

private enum class Tab(val label: String, @param:DrawableRes val icon: Int) {
    RECORD("記録", R.drawable.ic_timer),
    ANALYTICS("分析", R.drawable.ic_chart),
    HISTORY("履歴", R.drawable.ic_list),
    SETTINGS("設定", R.drawable.ic_tune),
}

class MainActivity : ComponentActivity() {
    companion object {
        /** ウィジェットの「停止」から開かれたとき true。 */
        const val EXTRA_STOP_TIMER = "stop_timer"
    }

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            StudyScopeTheme {
                val tab by vm.tab.collectAsStateWithLifecycle()
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            Tab.entries.forEachIndexed { i, t ->
                                NavigationBarItem(
                                    selected = tab == i,
                                    onClick = { vm.tab.value = i },
                                    icon = { Icon(painterResource(t.icon), contentDescription = null) },
                                    label = { Text(t.label) },
                                )
                            }
                        }
                    },
                ) { padding ->
                    val m = Modifier.padding(padding)
                    when (Tab.entries[tab]) {
                        Tab.RECORD -> RecordScreen(vm, m)
                        Tab.ANALYTICS -> AnalyticsScreen(vm, m)
                        Tab.HISTORY -> HistoryScreen(vm, m)
                        Tab.SETTINGS -> SettingsScreen(vm, m)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** ウィジェットの停止: すぐ止めて保存し、記録タブで問題数を聞く。 */
    private fun handleIntent(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_STOP_TIMER, false)) {
            intent.removeExtra(EXTRA_STOP_TIMER)
            vm.tab.value = 0
            vm.stopTimer()
        }
    }
}
