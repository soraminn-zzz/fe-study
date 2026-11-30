package io.github.soraminnzzz.studyscope

import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.viewmodel.compose.viewModel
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StudyScopeTheme {
                val vm: MainViewModel = viewModel()
                var tab by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            Tab.entries.forEachIndexed { i, t ->
                                NavigationBarItem(
                                    selected = tab == i,
                                    onClick = { tab = i },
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
}
