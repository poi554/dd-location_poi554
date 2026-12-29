package com.duang777.phantomloc.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.data.favoriteAt
import com.duang777.phantomloc.ui.components.FavoriteNameDialog
import com.duang777.phantomloc.geo.distanceTo
import com.duang777.phantomloc.overlay.JoystickOverlay
import com.duang777.phantomloc.sim.SimController
import com.duang777.phantomloc.sim.SimMode
import com.duang777.phantomloc.sim.SimState
import com.duang777.phantomloc.sim.SpeedMode
import com.duang777.phantomloc.ui.components.ConnectedChoice
import com.duang777.phantomloc.ui.components.FloatingSurface
import com.duang777.phantomloc.ui.components.InfoChip
import com.duang777.phantomloc.ui.components.PhantomSlider
import com.duang777.phantomloc.ui.components.SoftIconButton
import com.duang777.phantomloc.ui.components.TonalButton
import com.duang777.phantomloc.ui.components.phantomSwitchColors
import com.duang777.phantomloc.ui.formatCoordinate
import com.duang777.phantomloc.ui.formatDistance
import com.duang777.phantomloc.ui.formatDuration
import com.duang777.phantomloc.ui.formatElapsed
import com.duang777.phantomloc.ui.formatKmh
import com.duang777.phantomloc.ui.kmhToMps
import com.duang777.phantomloc.ui.mpsToKmh
import com.duang777.phantomloc.ui.theme.NumberStyles
import com.duang777.phantomloc.ui.theme.phantom
import kotlinx.coroutines.delay
import kotlin.math.abs

/** 工具栏上方的情境卡片，同一时刻最多一张；没内容时不出现。 */
private enum class Panel { PICKED, EDIT_ROUTE, RUN }

@Composable
fun ContextCard(vm: HomeViewModel, ui: HomeUiState, runKind: RunKind, modifier: Modifier = Modifier) {
    val panel: Panel? = when (runKind) {
        RunKind.HOLD, RunKind.ROUTE -> Panel.RUN
        RunKind.IDLE -> when {
            ui.tab == HomeTab.ROUTE -> Panel.EDIT_ROUTE
            ui.picked != null -> Panel.PICKED
            else -> null
        }
    }
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val sizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    AnimatedContent(
        targetState = panel,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            (fadeIn(effects) togetherWith fadeOut(effects)).using(SizeTransform(clip = false) { _, _ -> sizeSpec })
        },
        label = "contextCard",
    ) { target ->
        if (target != null) {
            FloatingSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    when (target) {
                        Panel.PICKED -> PickedPanel(vm, ui)
                        Panel.EDIT_ROUTE -> EditRoutePanel(vm, ui)
                        Panel.RUN -> RunPanel(vm, ui)
                    }
                }
            }
        } else {
            Spacer(Modifier.height(0.dp))
        }
    }
}

@Composable
private fun PickedPanel(vm: HomeViewModel, ui: HomeUiState) {
    val favorites by PhantomApp.graph.favorites.items.collectAsState()
    val picked = ui.picked ?: return
    val favorite = favorites.favoriteAt(picked.position)
    var naming by rememberSaveable(picked) { mutableStateOf(false) }
    if (naming) {
        FavoriteNameDialog(
            title = "收藏地点",
            initialName = HomeViewModel.editableName(picked.name, picked.position),
            onDismiss = { naming = false },
            onSave = { name -> naming = false; vm.saveFavorite(picked, name) },
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(favorite?.name ?: picked.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (picked.address != null) {
                Text(
                    picked.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                formatCoordinate(picked.position),
                style = NumberStyles.Small,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        SoftIconButton(
            if (favorite != null) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            if (favorite != null) "取消收藏" else "收藏",
            onClick = { if (favorite == null) naming = true else vm.removeFavorite(favorite) },
        )
    }
}

@Composable
private fun EditRoutePanel(vm: HomeViewModel, ui: HomeUiState) {
    val settings by PhantomApp.graph.settings.flow.collectAsState()
    var saving by remember { mutableStateOf(false) }
    val count = ui.routePoints.size
    val meters = ui.routeMeters
    val hasPoints = Modifier.alpha(if (count > 0) 1f else 0.38f)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                if (count == 0) "点击地图添加途经点" else "$count 个点 · ${formatDistance(meters)}",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (count >= 2) "预计 ${formatDuration(meters / ui.routeSpeedMps)}" else "至少 2 个点才能开始",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SoftIconButton(Icons.AutoMirrored.Rounded.Undo, "撤销上一个点", onClick = vm::undoRoutePoint, modifier = hasPoints)
        SoftIconButton(Icons.Rounded.Delete, "清空路线", onClick = vm::clearRoute, modifier = hasPoints)
        SoftIconButton(
            Icons.Rounded.Save, "保存路线",
            onClick = { if (count >= 2) saving = true else vm.requestMoreRoutePoints() },
            modifier = Modifier.alpha(if (count >= 2) 1f else 0.38f),
        )
    }
    Spacer(Modifier.height(12.dp))
    val selected = SpeedMode.entries.firstOrNull { abs(ui.routeSpeedMps - settings.speedOf(it)) < 0.05f }
    ConnectedChoice(
        options = SpeedMode.entries.map { it to it.label },
        selected = selected,
        onSelect = { vm.setRouteSpeed(settings.speedOf(it)) },
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        PhantomSlider(
            value = mpsToKmh(ui.routeSpeedMps),
            onValueChange = { vm.setRouteSpeed(kmhToMps(it)) },
            valueRange = 1f..40f,
            modifier = Modifier.weight(1f),
        )
        Text(
            formatKmh(ui.routeSpeedMps),
            style = NumberStyles.Value,
            maxLines = 1,
            modifier = Modifier.padding(start = 12.dp).width(84.dp),
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("循环往返", style = MaterialTheme.typography.titleSmall)
            Text(
                "走到终点后接回起点",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = ui.routeLoop, onCheckedChange = vm::setRouteLoop, colors = phantomSwitchColors())
    }

    if (saving) SaveRouteDialog(onDismiss = { saving = false }, onSave = { name -> saving = false; vm.saveRoute(name) })
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun RunPanel(vm: HomeViewModel, ui: HomeUiState) {
    val state by SimController.state.collectAsState()
    val running = state as? SimState.Running ?: return
    val route = running.mode as? SimMode.Route
    val overlayShowing by JoystickOverlay.showing.collectAsState()
    val context = LocalContext.current
    val picked = ui.picked
    val pickedDiffers = route == null && picked != null && picked.position.distanceTo(running.position) > 2.0
    val live = route == null || (!route.paused && !route.finished)

    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusPill(
            label = when {
                route == null -> "模拟中"
                route.finished -> "已到达终点"
                route.paused -> "已暂停"
                else -> "模拟中"
            },
            live = live,
        )
        Spacer(Modifier.weight(1f))
        InfoChip(if (route == null) "定点" else "路线")
    }
    Spacer(Modifier.height(8.dp))
    ElapsedTimer()
    Text(
        formatCoordinate(running.position),
        style = NumberStyles.Coordinate,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
    )
    Spacer(Modifier.height(10.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InfoChip(formatKmh(running.speedMps), numeric = true)
        InfoChip("航向 ${running.bearing.toInt()}°", numeric = true)
        InfoChip("WGS-84")
    }

    if (route != null) {
        Spacer(Modifier.height(14.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.phantom.stage, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            val remaining = (route.totalMeters - route.traveledMeters).coerceAtLeast(0.0)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${(route.progress * 100).toInt()}%",
                    style = NumberStyles.Coordinate,
                    color = MaterialTheme.phantom.onStage,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (route.plan.loop) "循环中" else if (route.finished) "已走完" else "剩余 ${formatDuration(remaining / route.plan.speedMps)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.phantom.onStage.copy(alpha = 0.8f),
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearWavyProgressIndicator(
                progress = { route.progress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.phantom.volt,
                trackColor = MaterialTheme.phantom.onStage.copy(alpha = 0.22f),
                amplitude = { if (route.paused || route.finished) 0f else WavyProgressIndicatorDefaults.indicatorAmplitude(it) },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "已走 ${formatDistance(route.traveledMeters)} / 共 ${formatDistance(route.totalMeters)}",
                style = NumberStyles.Small,
                color = MaterialTheme.phantom.onStage.copy(alpha = 0.8f),
            )
        }
    }

    if (pickedDiffers) {
        Spacer(Modifier.height(12.dp))
        TonalButton("传送到地图上选的点", onClick = vm::teleportToPicked, icon = Icons.Rounded.NearMe, modifier = Modifier.fillMaxWidth())
    }
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (route != null) {
            if (route.finished) {
                TonalButton("重新开始", onClick = SimController::restartRoute, icon = Icons.Rounded.Replay, modifier = Modifier.weight(1f))
            } else {
                TonalButton(
                    if (route.paused) "继续" else "暂停",
                    onClick = SimController::toggleRoutePause,
                    icon = if (route.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        TonalButton(
            if (overlayShowing) "隐藏摇杆" else "摇杆",
            onClick = { if (JoystickOverlay.canShow(context)) JoystickOverlay.toggle(context) else vm.requestOverlayPermission() },
            icon = Icons.Rounded.Gamepad,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Volt 小色块加状态文字；不在模拟（暂停、到终点）时退成中性色，Volt 只表示正在模拟。 */
@Composable
private fun StatusPill(label: String, live: Boolean) {
    val volt = MaterialTheme.phantom.volt
    val container = if (live) volt else MaterialTheme.colorScheme.surfaceContainerHigh
    val content = if (live) MaterialTheme.phantom.onVolt else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.background(container, CircleShape).padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PulseDot(active = live, color = content)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = content)
    }
}

@Composable
private fun PulseDot(active: Boolean, color: androidx.compose.ui.graphics.Color) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val ring by transition.animateFloat(1f, 2.2f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "ring")
    val fade by transition.animateFloat(0.45f, 0f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "fade")
    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        if (active) Box(Modifier.size(8.dp).scale(ring).alpha(fade).background(color, CircleShape))
        Box(Modifier.size(8.dp).background(color, CircleShape))
    }
}

@Composable
private fun ElapsedTimer() {
    val startedAt by SimController.startedAtMillis.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) {
        while (startedAt != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val elapsed = startedAt?.let { (now - it) / 1000 } ?: 0L
    Text(formatElapsed(elapsed), style = NumberStyles.Timer, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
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
                shape = MaterialTheme.shapes.medium,
            )
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim()) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
