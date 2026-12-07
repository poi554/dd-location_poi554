package com.duang777.phantomloc.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.sim.JoystickInput
import com.duang777.phantomloc.sim.SimController
import com.duang777.phantomloc.sim.SimMode
import com.duang777.phantomloc.sim.SimState
import com.duang777.phantomloc.sim.SpeedMode
import com.duang777.phantomloc.ui.theme.Mint
import com.duang777.phantomloc.ui.theme.Brand
import com.duang777.phantomloc.ui.theme.BrandSoft
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private val GlassBase = Color(0xEB161830)
private val GlassStroke = Color(0x33FFFFFF)

@Composable
internal fun JoystickContent(onStop: () -> Unit) {
    DisposableEffect(Unit) {
        onDispose { SimController.setJoystick(JoystickInput.NONE) }
    }
    if (JoystickOverlay.expanded) {
        ExpandedPanel(onCollapse = { JoystickOverlay.expanded = false }, onStop = onStop)
    } else {
        Bubble(onExpand = { JoystickOverlay.expanded = true })
    }
}

/** 通过屏幕坐标拖动整个悬浮窗。点按（位移很小）回调 [onTap]。 */
@Composable
private fun Modifier.dragOverlay(onTap: (() -> Unit)? = null): Modifier {
    val view = LocalView.current
    val slop = with(LocalDensity.current) { 8.dp.toPx() }
    return pointerInput(onTap) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val origin = IntArray(2)
            view.getLocationOnScreen(origin)
            var lastX = origin[0] + down.position.x
            var lastY = origin[1] + down.position.y
            val startX = lastX
            val startY = lastY
            var moved = false
            drag(down.id) { change ->
                view.getLocationOnScreen(origin)
                val x = origin[0] + change.position.x
                val y = origin[1] + change.position.y
                if (hypot(x - startX, y - startY) > slop) moved = true
                if (moved) JoystickOverlay.moveBy(x - lastX, y - lastY)
                lastX = x
                lastY = y
                change.consume()
            }
            if (!moved) onTap?.invoke()
        }
    }
}

@Composable
private fun Bubble(onExpand: () -> Unit) {
    val state by SimController.state.collectAsState()
    val accent = if (state is SimState.Running) Mint else BrandSoft
    Box(
        Modifier
            .size(56.dp)
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Brand, Color(0xFF7C6CFF))))
            .border(2.dp, accent.copy(alpha = 0.9f), CircleShape)
            .dragOverlay(onTap = onExpand),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Gamepad, contentDescription = "展开摇杆", tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun ExpandedPanel(onCollapse: () -> Unit, onStop: () -> Unit) {
    val state by SimController.state.collectAsState()
    val speedMode by SimController.speedMode.collectAsState()
    val settings by PhantomApp.graph.settings.flow.collectAsState()
    val running = state as? SimState.Running
    val routeMode = running?.mode is SimMode.Route
    val speedText = running?.let { "%.1f m/s".format(it.speedMps) } ?: "--"

    Column(
        Modifier
            .width(212.dp)
            .shadow(14.dp, RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp))
            .background(GlassBase)
            .border(1.dp, GlassStroke, RoundedCornerShape(28.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 抓手：整行都能拖动窗口。
        Row(
            Modifier
                .fillMaxWidth()
                .dragOverlay()
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(if (running != null) Mint else Color(0x66FFFFFF), CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(
                if (routeMode) "路线中" else "摇杆",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            RoundIconButton(Icons.Rounded.Remove, "收起", onCollapse)
            Spacer(Modifier.width(6.dp))
            RoundIconButton(Icons.Rounded.Stop, "停止", onStop, tint = Color(0xFFFF8A8F))
        }

        JoystickPad(enabled = running != null && !routeMode)

        Spacer(Modifier.height(8.dp))
        Text(
            text = if (routeMode) "路线模拟中，摇杆暂停" else speedText,
            color = Color(0xCCFFFFFF),
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (mode in SpeedMode.entries) {
                SpeedChip(
                    label = mode.label,
                    selected = mode == speedMode,
                    enabled = !routeMode,
                    onClick = { SimController.setSpeedMode(mode, settings.speedOf(mode)) },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun RoundIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(0x26FFFFFF))
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun SpeedChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Brand else Color(0x26FFFFFF), label = "chipBg")
    val scale by animateFloatAsState(if (selected) 1f else 0.96f, label = "chipScale")
    Box(
        Modifier
            .scale(scale)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun JoystickPad(enabled: Boolean) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var knob by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val knobRadius = with(density) { 26.dp.toPx() }
    val shown by animateOffsetAsState(
        targetValue = knob,
        animationSpec = if (dragging) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "knob",
    )
    val glow by animateFloatAsState(if (dragging) 1f else 0f, label = "glow")

    Box(
        Modifier
            .size(148.dp)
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
        // 底盘：半透明径向渐变 + 内外两圈描边，看起来像磨砂玻璃。
        Canvas(Modifier.size(148.dp)) {
            val r = this.size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x40FFFFFF), Color(0x14FFFFFF), Color(0x26FFFFFF)),
                    center = center,
                    radius = r,
                ),
                radius = r,
            )
            drawCircle(color = Color(0x40FFFFFF), radius = r - 1.dp.toPx(), style = Stroke(width = 1.5.dp.toPx()))
            drawCircle(color = Color(0x1AFFFFFF), radius = r * 0.55f, style = Stroke(width = 1.dp.toPx()))
            if (glow > 0f) {
                drawCircle(color = Mint.copy(alpha = 0.18f * glow), radius = r)
            }
            // 四个方向刻度
            val tick = 5.dp.toPx()
            val inset = 9.dp.toPx()
            val c = Color(0x66FFFFFF)
            drawLine(c, Offset(center.x, inset), Offset(center.x, inset + tick), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawLine(c, Offset(center.x, this.size.height - inset), Offset(center.x, this.size.height - inset - tick), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawLine(c, Offset(inset, center.y), Offset(inset + tick, center.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawLine(c, Offset(this.size.width - inset, center.y), Offset(this.size.width - inset - tick, center.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }
        // 摇杆头
        Box(
            Modifier
                .offset { IntOffset(shown.x.roundToInt(), shown.y.roundToInt()) }
                .size(52.dp)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF8B8BFF), Brand)))
                .border(1.5.dp, Color(0x66FFFFFF), CircleShape),
        )
    }
}
