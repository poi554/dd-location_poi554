package com.duang777.phantomloc.data

import com.duang777.phantomloc.sim.SpeedMode
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

@Serializable
data class Settings(
    val walkMps: Float = SpeedMode.WALK.mps,
    val runMps: Float = SpeedMode.RUN.mps,
    val bikeMps: Float = SpeedMode.BIKE.mps,
    val updateIntervalMs: Int = 200,
    val accuracyMeters: Float = 5f,
    val altitudeMeters: Double = 30.0,
    val autoStartJoystick: Boolean = true,
) {
    fun speedOf(mode: SpeedMode): Float = when (mode) {
        SpeedMode.WALK -> walkMps
        SpeedMode.RUN -> runMps
        SpeedMode.BIKE -> bikeMps
    }

    fun withSpeed(mode: SpeedMode, mps: Float): Settings = when (mode) {
        SpeedMode.WALK -> copy(walkMps = mps)
        SpeedMode.RUN -> copy(runMps = mps)
        SpeedMode.BIKE -> copy(bikeMps = mps)
    }
}

/** 应用级一次性标记，和用户设置分开存。 */
@Serializable
data class AppFlags(
    val privacyAgreed: Boolean = false,
    val setupSeen: Boolean = false,
    val keyBannerDismissed: Boolean = false,
)

class SettingsRepo(private val store: JsonStore<Settings>) {
    val flow: StateFlow<Settings> get() = store.flow
    val value: Settings get() = store.value
    fun update(transform: (Settings) -> Settings) = store.update(transform)
}

class FlagsRepo(private val store: JsonStore<AppFlags>) {
    val flow: StateFlow<AppFlags> get() = store.flow
    val value: AppFlags get() = store.value
    fun update(transform: (AppFlags) -> AppFlags) = store.update(transform)
}
