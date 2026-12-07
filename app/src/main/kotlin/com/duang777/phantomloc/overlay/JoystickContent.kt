package com.duang777.phantomloc.overlay

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.sim.JoystickInput
import com.duang777.phantomloc.sim.SimController
import com.duang777.phantomloc.sim.SimMode
import com.duang777.phantomloc.sim.SimState
import com.duang777.phantomloc.sim.SpeedMode
import com.duang777.phantomloc.ui.components.ConnectedChoice
import com.duang777.phantomloc.ui.formatKmh
import com.duang777.phantomloc.ui.components.DdPin
import com.duang777.phantomloc.ui.theme.NumberStyles
import com.duang777.phantomloc.ui.theme.OnAccent
import com.duang777.phantomloc.ui.theme.StopDark
import com.duang777.phantomloc.ui.theme.Volt
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 悬浮摇杆是浮在别的 App 上面的，背景不可知，所以不跟主题翻转：始终是不透明的 Ink（#111318），
 * 白字，Volt 做强调。
 */
private val PanelInk = Color(0xFF111318)
private val BubbleInk = Color(0xFF111318)
private val OnPanel = Color(0xFFF2F3EE)

@Composable
internal fun JoystickContent(onStop: () -> Unit) {
    DisposableEffect(Unit) {
        onDispose { SimController.setJoystick(JoystickInput.NONE) }
    }
    if (JoystickOverlay.expanded) {
        ExpandedPanel(onCollapse = { JoystickOverlay.setExpanded(false) }, onStop = onStop)
    } else {
        Bubble(onExpand = { JoystickOverlay.setExpanded(true) })
    }
}

/** 按触点的屏幕坐标拖动整个悬浮窗。点按（位移很小）回调 [onTap]，抬手回调 [onDragEnd]。 */
@Composable
private fun Modifier.dragOverlay(onTap: (() -> Unit)? = null, onDragEnd: (() -> Unit)? = null): Modifier {
    val slop = with(LocalDensity.current) { 8.dp.toPx() }
    return pointerInput(onTap, onDragEnd) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = JoystickOverlay.pointerOnScreen()
            var last = start
            var moved = false
            drag(down.id) { change ->
                val now = JoystickOverlay.pointerOnScreen()
                if (hypot(now.x - start.x, now.y - start.y) > slop) moved = true
                if (moved) JoystickOverlay.moveBy(now.x - last.x, now.y - last.y)
                last = now
                change.consume()
            }
            if (!moved) onTap?.invoke() else onDragEnd?.invoke()
        }
    }
}

/** 收起态：52dp 的 Ink 圆形小球，中心白色 ic_dd_pin，运行时外沿一圈细 Volt 环。 */
@Composable
private fun Bubble(onExpand: () -> Unit) {
    val state by SimController.state.collectAsState()
    val ring = if (state is SimState.Running) Volt else OnPanel.copy(alpha = 0.3f)
    Box(
        Modifier
            .size(52.dp)
            .background(BubbleInk, CircleShape)
            .border(2.dp, ring, CircleShape)
            .dragOverlay(onTap = onExpand, onDragEnd = JoystickOverlay::snapToEdge),
        contentAlignment = Alignment.Center,
    ) {
        DdPin(height = 26.dp, tint = Color.White)
    }
}

@Composable
private fun ExpandedPanel(onCollapse: () -> Unit, onStop: () -> Unit) {
    val state by SimController.state.collectAsState()
    val speedMode by SimController.speedMode.collectAsState()
    val settings by PhantomApp.graph.settings.flow.collectAsState()
    val running = state as? SimState.Running
    val routeMode = running?.mode is SimMode.Route
    val speedText = running?.let { formatKmh(it.speedMps) } ?: "--"

    Column(
        Modifier
            .width(240.dp)
            .background(PanelInk, RoundedCornerShape(32.dp))
            // 深色界面或深色游戏画面上，纯黑面板会和背景糊成一片；细描边把轮廓勾出来。
            .border(1.dp, OnPanel.copy(alpha = 0.16f), RoundedCornerShape(32.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 抓手：整行都能拖动窗口。
        Row(
            Modifier
                .fillMaxWidth()
                .dragOverlay()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(if (running != null) Volt else OnPanel.copy(alpha = 0.4f), CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(if (routeMode) "路线中" else "摇杆", color = OnPanel, style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
            Spacer(Modifier.weight(1f))
            PanelIconButton(Icons.Rounded.Remove, "收起", onCollapse, tint = OnPanel)
            Spacer(Modifier.width(6.dp))
            PanelIconButton(Icons.Rounded.Stop, "停止", onStop, tint = StopDark)
        }

        JoystickPad(enabled = running != null && !routeMode)

        Spacer(Modifier.height(8.dp))
        Text(
            text = if (routeMode) "路线模拟中，摇杆暂停" else speedText,
            color = OnPanel.copy(alpha = 0.8f),
            style = if (routeMode) androidx.compose.material3.MaterialTheme.typography.bodySmall else NumberStyles.Value,
        )
        Spacer(Modifier.height(8.dp))
        ConnectedChoice(
            options = SpeedMode.entries.map { it to it.label },
            selected = speedMode,
            onSelect = { SimController.setSpeedMode(it, settings.speedOf(it)) },
            enabled = !routeMode,
            colors = ToggleButtonDefaults.colors(
                containerColor = OnPanel.copy(alpha = 0.12f),
                contentColor = OnPanel,
                checkedContainerColor = Volt,
                checkedContentColor = OnAccent,
                disabledContainerColor = OnPanel.copy(alpha = 0.06f),
                disabledContentColor = OnPanel.copy(alpha = 0.4f),
            ),
        )
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun PanelIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(36.dp),
        colors = IconButtonDefaults.iconButtonColors(containerColor = OnPanel.copy(alpha = 0.14f), contentColor = tint),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun JoystickPad(enabled: Boolean) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var knob by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val knobRadius = with(density) { 28.dp.toPx() }
    val shown by animateOffsetAsState(
        targetValue = knob,
        animationSpec = if (dragging) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "knob",
    )
    val glow by animateFloatAsState(if (dragging) 1f else 0f, label = "glow")

    Box(
        Modifier
            .size(176.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .onSizeChanged { size = it }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val reach = min(size.width, size.height) / 2f - knobRadius
                    fun push(position: Offset) {
                        val v = position - center
                        val dist = hypot(v.x, v.y)
                        val clamped = if (dist > reach && dist > 0f) v * (reach / dist) else v
                        knob = clamped
                        val magnitude = (min(dist, reach) / reach).coerceIn(0f, 1f)
                        val angle = Math.toDegrees(atan2(v.x.toDouble(), -v.y.toDouble())).toFloat()
                        SimController.setJoystick(JoystickInput(angle, magnitude))
                    }
                    dragging = true
                    push(down.position)
                    drag(down.id) { change ->
                        push(change.position)
                        change.consume()
                    }
                    dragging = false
                    knob = Offset.Zero
                    SimController.setJoystick(JoystickInput.NONE)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // 底盘：一圈外沿、细刻度环、内圈，推动时透出一层 Volt。
        Canvas(Modifier.size(176.dp)) {
            val r = this.size.minDimension / 2f
            drawCircle(color = OnPanel.copy(alpha = 0.07f), radius = r)
            if (glow > 0f) drawCircle(color = Volt.copy(alpha = 0.16f * glow), radius = r)
            drawCircle(color = OnPanel.copy(alpha = 0.35f), radius = r - 1.dp.toPx(), style = Stroke(width = 1.5.dp.toPx()))
            drawCircle(color = OnPanel.copy(alpha = 0.12f), radius = r * 0.5f, style = Stroke(width = 1.dp.toPx()))
            val ticks = 24
            for (i in 0 until ticks) {
                val a = 2 * PI * i / ticks
                val major = i % 6 == 0
                val outer = r - 8.dp.toPx()
                val inner = outer - if (major) 8.dp.toPx() else 4.dp.toPx()
                drawLine(
                    color = OnPanel.copy(alpha = if (major) 0.7f else 0.3f),
                    start = Offset(center.x + (outer * sin(a)).toFloat(), center.y - (outer * cos(a)).toFloat()),
                    end = Offset(center.x + (inner * sin(a)).toFloat(), center.y - (inner * cos(a)).toFloat()),
                    strokeWidth = if (major) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        Box(
            Modifier
                .offset { IntOffset(shown.x.roundToInt(), shown.y.roundToInt()) }
                .size(56.dp)
                .shadow(6.dp, CircleShape)
                .background(Volt, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            DdPin(height = 28.dp, tint = OnAccent)
        }
    }
}
