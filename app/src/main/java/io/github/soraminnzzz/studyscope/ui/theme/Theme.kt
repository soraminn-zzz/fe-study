package io.github.soraminnzzz.studyscope.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** グラフの色。今の期間は青、前の期間は灰色の点線（dataviz の参照パレットのスロット1）。 */
@Immutable
data class ChartColors(val current: Color, val previous: Color, val grid: Color, val bar: Color)

private val LightChart = ChartColors(
    current = Color(0xFF257DE0), previous = Color(0xFF8A8A8A), grid = Color(0xFFE3E3E3), bar = Color(0xFF257DE0),
)
private val DarkChart = ChartColors(
    current = Color(0xFF338CED), previous = Color(0xFF8A8A8A), grid = Color(0xFF333333), bar = Color(0xFF338CED),
)

val LocalChartColors = staticCompositionLocalOf { LightChart }

@Composable
fun StudyScopeTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalChartColors provides if (dark) DarkChart else LightChart) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
