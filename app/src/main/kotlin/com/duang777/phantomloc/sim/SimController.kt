package com.duang777.phantomloc.sim

import com.duang777.phantomloc.geo.Wgs84
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 模拟启动失败的原因，UI 据此引导到设置向导。 */
enum class SimFailure(val message: String) {
    NOT_MOCK_APP("还没把DD定位选为「模拟位置信息应用」。开发者选项里找不到这一项，说明系统不支持虚拟定位（如鸿蒙 5 及以上）"),
    NO_LOCATION_PERMISSION("缺少定位权限，无法启动前台服务"),
    NO_PROVIDER("系统拒绝了所有模拟定位源，这台手机可能不支持虚拟定位（如鸿蒙 5 及以上）"),
    CANNOT_START_SERVICE("系统不允许在后台启动服务，请回到应用里再试"),
}

/** 启动前台服务的出口，由 Application 在启动时装上。 */
fun interface ServiceLauncher {
    fun launch()
}

/**
 * 进程内单例。UI、悬浮窗、前台服务都只通过它读写模拟状态。
 * 状态迁移只走 [SimEngine]，这里不含移动逻辑。
 */
object SimController {
    private val _state = MutableStateFlow<SimState>(SimState.Idle)
    val state: StateFlow<SimState> = _state.asStateFlow()

    private val _joystick = MutableStateFlow(JoystickInput.NONE)
    val joystick: StateFlow<JoystickInput> = _joystick.asStateFlow()

    /** 摇杆芯片当前选中的速度档，只在定点模式下有意义。 */
    private val _speedMode = MutableStateFlow(SpeedMode.WALK)
    val speedMode: StateFlow<SpeedMode> = _speedMode.asStateFlow()

    /** 本次模拟的开始时刻（毫秒），Idle 时为 null。 */
    private val _startedAtMillis = MutableStateFlow<Long?>(null)
    val startedAtMillis: StateFlow<Long?> = _startedAtMillis.asStateFlow()

    private val _failure = MutableStateFlow<SimFailure?>(null)
    val failure: StateFlow<SimFailure?> = _failure.asStateFlow()

    private var launcher: ServiceLauncher = ServiceLauncher { }

    fun install(launcher: ServiceLauncher) {
        this.launcher = launcher
    }

    fun startHold(position: Wgs84, speedMode: SpeedMode = _speedMode.value, speedMps: Float = speedMode.mps) {
        _speedMode.value = speedMode
        begin(SimState.Running(position, bearing = 0f, speedMps = 0f, mode = SimMode.Hold(speedMps)))
    }

    fun startRoute(plan: RoutePlan) {
        begin(SimEngine.startRoute(plan))
    }

    /** 跳到新位置。路线中调用会结束路线并转为定点。Idle 时无效。 */
    fun teleport(position: Wgs84) {
        _state.update { current ->
            if (current !is SimState.Running) return@update current
            val hold = (current.mode as? SimMode.Hold) ?: SimMode.Hold(_speedMode.value.mps)
            current.copy(position = position, speedMps = 0f, mode = hold)
        }
    }

    fun pauseRoute() = setPaused(true)

    fun resumeRoute() = setPaused(false)

    fun toggleRoutePause() {
        val mode = (_state.value as? SimState.Running)?.mode as? SimMode.Route ?: return
        setPaused(!mode.paused)
    }

    /** 重新开始已走完的路线。 */
    fun restartRoute() {
        val mode = (_state.value as? SimState.Running)?.mode as? SimMode.Route ?: return
        _state.value = SimEngine.startRoute(mode.plan)
    }

    fun stop() {
        _state.value = SimState.Idle
        _joystick.value = JoystickInput.NONE
        _startedAtMillis.value = null
    }

    fun setJoystick(input: JoystickInput) {
        _joystick.value = input
    }

    /** 切换摇杆速度档。路线模式下只记录选择，不影响路线速度。 */
    fun setSpeedMode(mode: SpeedMode, speedMps: Float = mode.mps) {
        _speedMode.value = mode
        _state.update { current ->
            if (current is SimState.Running && current.mode is SimMode.Hold) {
                current.copy(mode = SimMode.Hold(speedMps))
            } else {
                current
            }
        }
    }

    /** 服务的 tick 循环调用。 */
    fun tick(dtSec: Double) {
        val input = _joystick.value
        _state.update { SimEngine.step(it, input, dtSec) }
    }

    fun reportFailure(failure: SimFailure) {
        _failure.value = failure
        stop()
    }

    fun clearFailure() {
        _failure.value = null
    }

    private fun begin(initial: SimState.Running) {
        val wasIdle = _state.value is SimState.Idle
        _failure.value = null
        _joystick.value = JoystickInput.NONE
        _state.value = initial
        if (wasIdle) {
            _startedAtMillis.value = System.currentTimeMillis()
            launcher.launch()
        }
    }

    private fun setPaused(paused: Boolean) {
        _state.update { current ->
            val mode = (current as? SimState.Running)?.mode as? SimMode.Route ?: return@update current
            current.copy(speedMps = if (paused) 0f else mode.plan.speedMps, mode = mode.copy(paused = paused))
        }
    }
}
