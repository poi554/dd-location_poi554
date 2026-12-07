package com.duang777.phantomloc.sim

import com.duang777.phantomloc.geo.RoutePath
import com.duang777.phantomloc.geo.Wgs84

sealed interface SimState {
    data object Idle : SimState

    data class Running(
        val position: Wgs84,
        val bearing: Float,
        /** 当前速度，静止为 0。 */
        val speedMps: Float,
        val mode: SimMode,
    ) : SimState
}

sealed interface SimMode {
    /** 定点；摇杆输入会移动 position，最大速度由 [maxSpeedMps] 决定。 */
    data class Hold(val maxSpeedMps: Float = SpeedMode.WALK.mps) : SimMode

    data class Route(
        val plan: RoutePlan,
        val traveledMeters: Double,
        val paused: Boolean,
    ) : SimMode {
        val totalMeters: Double get() = plan.path.totalMeters

        /** 非循环路线走到终点后停住，状态保持 Route，由此判断。 */
        val finished: Boolean get() = !plan.loop && traveledMeters >= totalMeters

        val progress: Float
            get() = if (totalMeters <= 0.0) 1f else (traveledMeters / totalMeters).coerceIn(0.0, 1.0).toFloat()
    }
}

/**
 * 至少两个点。[loop] 为真时终点接回起点，首尾相连。
 */
data class RoutePlan(val points: List<Wgs84>, val speedMps: Float, val loop: Boolean) {
    init {
        require(points.size >= 2) { "路线至少需要两个点" }
        require(speedMps > 0f) { "速度必须大于 0" }
    }

    val path: RoutePath by lazy(LazyThreadSafetyMode.PUBLICATION) { RoutePath(points, loop) }
}

/** 摇杆输入。[angleDeg] 为方位角（0 = 正北，顺时针），[magnitude] 取 0..1。 */
data class JoystickInput(val angleDeg: Float, val magnitude: Float) {
    companion object {
        val NONE = JoystickInput(0f, 0f)
    }
}

enum class SpeedMode(val mps: Float, val label: String) {
    WALK(1.4f, "步行"),
    RUN(3.5f, "跑步"),
    BIKE(6.0f, "骑行"),
}
