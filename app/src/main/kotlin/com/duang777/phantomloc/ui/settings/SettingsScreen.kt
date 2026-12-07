package com.duang777.phantomloc.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import com.duang777.phantomloc.BuildConfig
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.data.Settings
import com.duang777.phantomloc.sim.SpeedMode
import com.duang777.phantomloc.ui.components.PhantomSlider
import com.duang777.phantomloc.ui.components.ScreenScaffold
import com.duang777.phantomloc.ui.components.SegmentedGroup
import com.duang777.phantomloc.ui.components.SegmentedItem
import com.duang777.phantomloc.ui.components.ShapeBadge
import com.duang777.phantomloc.ui.components.phantomSwitchColors
import com.duang777.phantomloc.ui.formatKmh
import com.duang777.phantomloc.ui.kmhToMps
import com.duang777.phantomloc.ui.mpsToKmh
import com.duang777.phantomloc.ui.theme.NumberStyles
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column {
                SegmentedGroup(title = "各档速度") {
                    for (mode in SpeedMode.entries) {
                        row { shape ->
                            SliderRow(
                                shape = shape,
                                label = mode.label,
                                valueText = formatKmh(settings.speedOf(mode)),
                                value = mpsToKmh(settings.speedOf(mode)),
                                range = 1f..40f,
                                onChange = { kmh -> repo.update { it.withSpeed(mode, (kmhToMps(kmh) * 10).toInt() / 10f) } },
                            )
                        }
                    }
                }
                Hint("摇杆满推时按这个速度走；路线页的预设也用它。")
            }

            Column {
                SegmentedGroup(title = "定位参数") {
                    row { shape ->
                        SliderRow(
                            shape = shape,
                            label = "更新间隔",
                            valueText = "${settings.updateIntervalMs} ms",
                            value = settings.updateIntervalMs.toFloat(),
                            range = 100f..1000f,
                            steps = 8,
                            onChange = { v -> repo.update { it.copy(updateIntervalMs = (v / 50).toInt() * 50) } },
                        )
                    }
                    row { shape ->
                        SliderRow(
                            shape = shape,
                            label = "精度",
                            valueText = String.format(Locale.US, "%.0f 米", settings.accuracyMeters),
                            value = settings.accuracyMeters,
                            range = 1f..50f,
                            onChange = { v -> repo.update { it.copy(accuracyMeters = v.toInt().toFloat()) } },
                        )
                    }
                    row { shape ->
                        SliderRow(
                            shape = shape,
                            label = "海拔",
                            valueText = String.format(Locale.US, "%.0f 米", settings.altitudeMeters),
                            value = settings.altitudeMeters.toFloat(),
                            range = 0f..1000f,
                            onChange = { v -> repo.update { it.copy(altitudeMeters = v.toInt().toDouble()) } },
                        )
                    }
                }
                Hint("默认 200 ms、5 米。定点模式会在 ±0.5 米内加微抖动，看起来更像真实 GPS。")
            }

            SegmentedGroup(title = "摇杆") {
                row { shape ->
                    SegmentedItem(shape) {
                        Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("模拟时自动弹出摇杆", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "开始后在屏幕右侧出现小球，需要悬浮窗权限",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = settings.autoStartJoystick,
                                onCheckedChange = { v -> repo.update { it.copy(autoStartJoystick = v) } },
                                colors = phantomSwitchColors(),
                            )
                        }
                    }
                }
            }

            SegmentedGroup(title = "其他") {
                row { shape -> ActionRow(shape, MaterialShapes.Cookie9Sided, Icons.Rounded.Checklist, "重新检查就绪清单", onOpenSetup) }
                row { shape -> ActionRow(shape, MaterialShapes.Clover4Leaf, Icons.Rounded.RestartAlt, "恢复默认设置") { repo.update { Settings() } } }
            }

            SegmentedGroup(title = "关于") {
                row { shape ->
                    SegmentedItem(shape) {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("DD定位", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.width(8.dp))
                                Text(BuildConfig.VERSION_NAME, style = NumberStyles.Small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "免 Root 虚拟定位，只使用系统「模拟位置信息应用」机制，不依赖 Google 服务。仅供开发调试和隐私保护等合法用途，请遵守当地法律与各应用的服务条款。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SliderRow(
    shape: androidx.compose.ui.graphics.Shape,
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    steps: Int = 0,
) {
    SegmentedItem(shape) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(valueText, style = NumberStyles.Value)
            }
            PhantomSlider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
        }
    }
}

@Composable
private fun ActionRow(
    shape: androidx.compose.ui.graphics.Shape,
    polygon: RoundedPolygon,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    SegmentedItem(shape, onClick = onClick) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ShapeBadge(polygon, icon, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
    )
}
