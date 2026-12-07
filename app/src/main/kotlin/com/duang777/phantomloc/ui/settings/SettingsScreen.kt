package com.duang777.phantomloc.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.duang777.phantomloc.BuildConfig
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.data.Settings
import com.duang777.phantomloc.sim.SpeedMode
import com.duang777.phantomloc.ui.components.ScreenScaffold
import com.duang777.phantomloc.ui.components.SectionCard
import com.duang777.phantomloc.ui.components.TonalPill
import com.duang777.phantomloc.ui.formatKmh
import com.duang777.phantomloc.ui.kmhToMps
import com.duang777.phantomloc.ui.mpsToKmh
import java.util.Locale

@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenSetup: () -> Unit) {
    val repo = PhantomApp.graph.settings
    val settings by repo.flow.collectAsState()

    ScreenScaffold(title = "设置", onBack = onBack) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionCard(title = "各档速度") {
                for (mode in SpeedMode.entries) {
                    SliderRow(
                        label = mode.label,
                        valueText = formatKmh(settings.speedOf(mode)),
                        value = mpsToKmh(settings.speedOf(mode)),
                        range = 1f..40f,
                        onChange = { kmh -> repo.update { it.withSpeed(mode, (kmhToMps(kmh) * 10).toInt() / 10f) } },
                    )
                }
                Hint("摇杆满推时按这个速度走；路线页的预设芯片也用它。")
            }

            SectionCard(title = "定位参数") {
                SliderRow(
                    label = "更新间隔",
                    valueText = "${settings.updateIntervalMs} ms",
                    value = settings.updateIntervalMs.toFloat(),
                    range = 100f..1000f,
                    steps = 8,
                    onChange = { v -> repo.update { it.copy(updateIntervalMs = (v / 50).toInt() * 50) } },
                )
                SliderRow(
                    label = "精度",
                    valueText = String.format(Locale.US, "%.0f 米", settings.accuracyMeters),
                    value = settings.accuracyMeters,
                    range = 1f..50f,
                    onChange = { v -> repo.update { it.copy(accuracyMeters = v.toInt().toFloat()) } },
                )
                SliderRow(
                    label = "海拔",
                    valueText = String.format(Locale.US, "%.0f 米", settings.altitudeMeters),
                    value = settings.altitudeMeters.toFloat(),
                    range = 0f..1000f,
                    onChange = { v -> repo.update { it.copy(altitudeMeters = v.toInt().toDouble()) } },
                )
                Hint("默认 200 ms、5 米。定点模式会在 ±0.5 米内加微抖动，看起来更像真实 GPS。")
            }

            SectionCard(title = "摇杆") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("模拟时自动开启摇杆", style = MaterialTheme.typography.titleSmall)
                        Text("开始模拟后自动弹出悬浮摇杆，需要悬浮窗权限", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.autoStartJoystick,
                        onCheckedChange = { v -> repo.update { it.copy(autoStartJoystick = v) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                    )
                }
            }

            SectionCard(title = "其他") {
                TonalPill("重新检查就绪清单", onClick = onOpenSetup, icon = Icons.Rounded.Checklist, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                TonalPill("恢复默认设置", onClick = { repo.update { Settings() } }, icon = Icons.Rounded.RestartAlt, modifier = Modifier.fillMaxWidth())
            }

            SectionCard(title = "关于") {
                Text("幻影定位 ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                Hint("免 Root 虚拟定位，只使用系统「模拟位置信息应用」机制，不依赖 Google 服务。仅供开发调试和隐私保护等合法用途，请遵守当地法律与各应用的服务条款。")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    steps: Int = 0,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            modifier = Modifier.height(32.dp),
        )
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
}
