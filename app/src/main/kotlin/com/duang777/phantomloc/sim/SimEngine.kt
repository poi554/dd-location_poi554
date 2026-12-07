package com.duang777.phantomloc.sim

import com.duang777.phantomloc.geo.normalizeDegrees
import com.duang777.phantomloc.geo.offset

/** 全部移动逻辑都在这里，纯函数，不碰时钟、不碰 Android。 */
object SimEngine {
    /** 摇杆推到这个比例以下视为没推。 */
    const val JOYSTICK_DEADZONE = 0.05f

    fun step(state: SimState, input: JoystickInput, dtSec: Double): SimState = when (state) {
        SimState.Idle -> state
        is SimState.Running -> when (val mode = state.mode) {
            is SimMode.Hold -> stepHold(state, mode, input, dtSec)
            is SimMode.Route -> stepRoute(state, mode, dtSec)
        }
    }

    /** 起点处的初始状态。 */
    fun startRoute(plan: RoutePlan): SimState.Running {
        val first = plan.path.pointAt(0.0)
        return SimState.Running(
            position = first.position,
            bearing = first.bearingDeg,
            speedMps = plan.speedMps,
            mode = SimMode.Route(plan, traveledMeters = 0.0, paused = false),
        )
    }

    private fun stepHold(state: SimState.Running, mode: SimMode.Hold, input: JoystickInput, dtSec: Double): SimState {
        val magnitude = input.magnitude.coerceIn(0f, 1f)
        if (magnitude < JOYSTICK_DEADZONE || dtSec <= 0.0) return state.copy(speedMps = 0f)
        val speed = mode.maxSpeedMps * magnitude
        val bearing = normalizeDegrees(input.angleDeg.toDouble())
        return state.copy(
            position = state.position.offset(bearing, speed * dtSec),
            bearing = bearing.toFloat(),
            speedMps = speed,
        )
    }

    private fun stepRoute(state: SimState.Running, mode: SimMode.Route, dtSec: Double): SimState {
        if (mode.paused || mode.finished || dtSec <= 0.0) return state.copy(speedMps = 0f)
        val total = mode.totalMeters
        var traveled = mode.traveledMeters + mode.plan.speedMps * dtSec
        if (traveled >= total) {
            if (mode.plan.loop && total > 0.0) {
                traveled %= total
            } else {
                val end = mode.plan.path.pointAt(total)
                return state.copy(
                    position = end.position,
                    bearing = end.bearingDeg,
                    speedMps = 0f,
                    mode = mode.copy(traveledMeters = total),
                )
            }
        }
        val at = mode.plan.path.pointAt(traveled)
        return state.copy(
            position = at.position,
            bearing = at.bearingDeg,
            speedMps = mode.plan.speedMps,
            mode = mode.copy(traveledMeters = traveled),
        )
    }
}
