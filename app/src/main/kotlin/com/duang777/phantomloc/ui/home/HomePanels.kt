package com.duang777.phantomloc.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.geo.distanceTo
import com.duang777.phantomloc.overlay.JoystickOverlay
import com.duang777.phantomloc.sim.SimController
import com.duang777.phantomloc.sim.SimMode
import com.duang777.phantomloc.sim.SimState
import com.duang777.phantomloc.sim.SpeedMode
import com.duang777.phantomloc.ui.components.FloatingSurface
import com.duang777.phantomloc.ui.components.InfoChip
import com.duang777.phantomloc.ui.components.PillButton
import com.duang777.phantomloc.ui.components.SegmentedTabs
import com.duang777.phantomloc.ui.components.SelectChip
import com.duang777.phantomloc.ui.components.SoftIconButton
import com.duang777.phantomloc.ui.components.TonalPill
import com.duang777.phantomloc.ui.formatCoordinate
import com.duang777.phantomloc.ui.formatDistance
import com.duang777.phantomloc.ui.formatDuration
import com.duang777.phantomloc.ui.formatElapsed
import com.duang777.phantomloc.ui.formatKmh
import com.duang777.phantomloc.ui.kmhToMps
import com.duang777.phantomloc.ui.mpsToKmh
import com.duang777.phantomloc.ui.theme.phantom
import kotlinx.coroutines.delay
import kotlin.math.abs

/** 底部面板里同一时刻只显示其中一种。 */
private enum class Panel { IDLE_POINT, RUN_HOLD, EDIT_ROUTE, RUN_ROUTE }

@Composable
fun BottomPanel(vm: HomeViewModel, ui: HomeUiState, runKind: RunKind, modifier: Modifier = Modifier) {
    val shownTab = when (runKind) {
        RunKind.HOLD -> HomeTab.POINT
        RunKind.ROUTE -> HomeTab.ROUTE
        RunKind.IDLE -> ui.tab
    }
    val panel = when (runKind) {
        RunKind.HOLD -> Panel.RUN_HOLD
        RunKind.ROUTE -> Panel.RUN_ROUTE
        RunKind.IDLE -> if (ui.tab == HomeTab.POINT) Panel.IDLE_POINT else Panel.EDIT_ROUTE
    }
    FloatingSurface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), elevation = 16.dp) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp).animateContentSize()) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            Spacer(Modifier.height(10.dp))
            SegmentedTabs(
                options = HomeTab.entries.map { it to it.label },
                selected = shownTab,
                onSelect = vm::selectTab,
                enabled = runKind == RunKind.IDLE,
            )
            Spacer(Modifier.height(14.dp))
            AnimatedContent(
                targetState = panel,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "panel",
            ) { target ->
                when (target) {
                    Panel.IDLE_POINT -> IdlePointPanel(vm, ui)
                    Panel.RUN_HOLD -> RunningHoldPanel(vm, ui)
                    Panel.EDIT_ROUTE -> EditRoutePanel(vm, ui)
                    Panel.RUN_ROUTE -> RunningRoutePanel()
                }
            }
        }
    }
}

// 定点：未开始

@Composable
private fun IdlePointPanel(vm: HomeViewModel, ui: HomeUiState) {
    val favorites by PhantomApp.graph.favorites.items.collectAsState()
    val picked = ui.picked
    val isFavorite = picked != null && favorites.any { it.position.distanceTo(picked.position) < 2.0 }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Place, active = picked != null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(picked?.title ?: "还没有选择位置", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    text = when {
                        picked == null -> "点击地图，或搜索 / 输入坐标"
                        picked.address != null -> picked.address
                        else -> "WGS-84  " + formatCoordinate(picked.position)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (picked != null) {
                SoftIconButton(
                    if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    if (isFavorite) "取消收藏" else "收藏",
                    onClick = vm::toggleFavoriteOfPicked,
                    tint = if (isFavorite) MaterialTheme.phantom.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        PillButton("开始模拟", onClick = vm::startHold, icon = Icons.Rounded.PlayArrow, enabled = picked != null, modifier = Modifier.fillMaxWidth())
    }
}

// 定点：运行中

@Composable
private fun RunningHoldPanel(vm: HomeViewModel, ui: HomeUiState) {
    val state by SimController.state.collectAsState()
    val running = state as? SimState.Running ?: return
    val overlayShowing by JoystickOverlay.showing.collectAsState()
    val context = LocalContext.current
    val picked = ui.picked
    val pickedDiffers = picked != null && picked.position.distanceTo(running.position) > 2.0

    Column {
        RunningHeader(label = "正在模拟定点", running = true)
        Spacer(Modifier.height(10.dp))
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.phantom.runningContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    formatCoordinate(running.position),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.phantom.onRunningContainer,
                    maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoChip("WGS-84", container = MaterialTheme.phantom.running.copy(alpha = 0.22f), content = MaterialTheme.phantom.onRunningContainer)
                    InfoChip(formatKmh(running.speedMps), container = MaterialTheme.phantom.running.copy(alpha = 0.22f), content = MaterialTheme.phantom.onRunningContainer)
                    InfoChip("航向 ${running.bearing.toInt()}°", container = MaterialTheme.phantom.running.copy(alpha = 0.22f), content = MaterialTheme.phantom.onRunningContainer)
                }
            }
        }
        if (pickedDiffers) {
            Spacer(Modifier.height(10.dp))
            TonalPill("传送到地图上选的点", onClick = vm::teleportToPicked, icon = Icons.Rounded.NearMe, modifier = Modifier.fillMaxWidth(), container = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TonalPill(
                if (overlayShowing) "收起摇杆" else "显示摇杆",
                onClick = {
                    if (JoystickOverlay.canShow(context)) JoystickOverlay.toggle(context) else vm.requestOverlayPermission()
                },
                icon = Icons.Rounded.Gamepad,
                modifier = Modifier.weight(1f),
            )
            StopButton(Modifier.weight(1f))
        }
    }
}

// 路线：编辑

@Composable
private fun EditRoutePanel(vm: HomeViewModel, ui: HomeUiState) {
    val settings by PhantomApp.graph.settings.flow.collectAsState()
    var saving by remember { mutableStateOf(false) }
    val count = ui.routePoints.size
    val meters = ui.routeMeters

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Route, active = count >= 2)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (count == 0) "点击地图添加途经点" else "$count 个点 · ${formatDistance(meters)}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
                Text(
                    if (count >= 2) "约 ${formatDuration(meters / ui.routeSpeedMps)}" else "至少 2 个点才能开始",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SoftIconButton(Icons.Rounded.Undo, "撤销上一个点", onClick = vm::undoRoutePoint, modifier = Modifier.alpha(if (count > 0) 1f else 0.35f))
            SoftIconButton(Icons.Rounded.Delete, "清空路线", onClick = vm::clearRoute, modifier = Modifier.alpha(if (count > 0) 1f else 0.35f))
            SoftIconButton(Icons.Rounded.Save, "保存路线", onClick = { if (count >= 2) saving = true else vm.requestMoreRoutePoints() }, modifier = Modifier.alpha(if (count >= 2) 1f else 0.35f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            for (mode in SpeedMode.entries) {
                val mps = settings.speedOf(mode)
                SelectChip(mode.label, selected = abs(ui.routeSpeedMps - mps) < 0.05f, onClick = { vm.setRouteSpeed(mps) })
            }
            Spacer(Modifier.weight(1f))
            Text(formatKmh(ui.routeSpeedMps), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = mpsToKmh(ui.routeSpeedMps).coerceIn(1f, 40f),
            onValueChange = { vm.setRouteSpeed(kmhToMps(it)) },
            valueRange = 1f..40f,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            modifier = Modifier.fillMaxWidth().height(32.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("循环往返", style = MaterialTheme.typography.titleSmall)
                Text("走到终点后接回起点，一直走下去", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = ui.routeLoop,
                onCheckedChange = vm::setRouteLoop,
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
            )
        }
        Spacer(Modifier.height(12.dp))
        PillButton("开始路线模拟", onClick = vm::startRoute, icon = Icons.Rounded.PlayArrow, enabled = count >= 2, modifier = Modifier.fillMaxWidth())
    }

    if (saving) SaveRouteDialog(onDismiss = { saving = false }, onSave = { name -> saving = false; vm.saveRoute(name) })
}

// 路线：运行中

@Composable
private fun RunningRoutePanel() {
    val state by SimController.state.collectAsState()
    val running = state as? SimState.Running ?: return
    val route = running.mode as? SimMode.Route ?: return
    val context = LocalContext.current
    val overlayShowing by JoystickOverlay.showing.collectAsState()
    val remaining = (route.totalMeters - route.traveledMeters).coerceAtLeast(0.0)

    Column {
        RunningHeader(
            label = when {
                route.finished -> "已到达终点"
                route.paused -> "路线已暂停"
                else -> "路线模拟中"
            },
            running = !route.paused && !route.finished,
        )
        Spacer(Modifier.height(10.dp))
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.phantom.runningContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${(route.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.phantom.onRunningContainer,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (route.plan.loop) "循环中" else if (route.finished) "已走完" else "剩余 ${formatDuration(remaining / route.plan.speedMps)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.phantom.onRunningContainer,
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { route.progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = MaterialTheme.phantom.running,
                    trackColor = MaterialTheme.phantom.running.copy(alpha = 0.22f),
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "${formatDistance(route.traveledMeters)} / ${formatDistance(route.totalMeters)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.phantom.onRunningContainer,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    formatCoordinate(running.position),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.phantom.onRunningContainer.copy(alpha = 0.8f),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (route.finished) {
                TonalPill("重新开始", onClick = SimController::restartRoute, icon = Icons.Rounded.Replay, modifier = Modifier.weight(1f))
            } else {
                TonalPill(
                    if (route.paused) "继续" else "暂停",
                    onClick = SimController::toggleRoutePause,
                    icon = if (route.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    modifier = Modifier.weight(1f),
                )
            }
            StopButton(Modifier.weight(1f))
        }
        if (overlayShowing) {
            // 路线中摇杆只显示状态，留给用户随时收起。
            Spacer(Modifier.height(8.dp))
            TonalPill("收起摇杆", onClick = { JoystickOverlay.toggle(context) }, icon = Icons.Rounded.Gamepad, modifier = Modifier.fillMaxWidth())
        }
    }
}

// 共用

@Composable
private fun StopButton(modifier: Modifier = Modifier) {
    PillButton(
        "停止",
        onClick = SimController::stop,
        icon = Icons.Rounded.Stop,
        container = MaterialTheme.colorScheme.errorContainer,
        content = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier,
        height = 44.dp,
    )
}

@Composable
private fun RunningHeader(label: String, running: Boolean) {
    val startedAt by SimController.startedAtMillis.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) {
        while (startedAt != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val elapsed = startedAt?.let { (now - it) / 1000 } ?: 0L
    Row(verticalAlignment = Alignment.CenterVertically) {
        PulseDot(active = running)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        Text(
            formatElapsed(elapsed),
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PulseDot(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val ring by transition.animateFloat(1f, 2.4f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "ring")
    val fade by transition.animateFloat(0.5f, 0f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "fade")
    val color = if (active) MaterialTheme.phantom.running else MaterialTheme.colorScheme.outline
    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
        if (active) Box(Modifier.size(10.dp).scale(ring).alpha(fade).background(color, CircleShape))
        Box(Modifier.size(10.dp).background(color, CircleShape))
    }
}

@Composable
private fun IconBadge(icon: ImageVector, active: Boolean) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SaveRouteDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("保存路线") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("给路线起个名字") },
                shape = MaterialTheme.shapes.large,
            )
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim()) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
