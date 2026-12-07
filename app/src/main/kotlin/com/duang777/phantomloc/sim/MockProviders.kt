package com.duang777.phantomloc.sim

import android.content.Context
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import com.duang777.phantomloc.geo.Wgs84
import com.duang777.phantomloc.geo.jittered
import kotlin.random.Random

/** 一帧要推给系统的位置。 */
data class MockFrame(
    val position: Wgs84,
    val bearing: Float,
    val speedMps: Float,
    val accuracyMeters: Float,
    val altitudeMeters: Double,
    /** 定点模式下加 ±0.5m 的微抖动，让它看起来像真实 GPS。 */
    val jitter: Boolean,
)

sealed interface ProviderStart {
    data class Ok(val providers: List<String>) : ProviderStart
    data class Failed(val reason: SimFailure) : ProviderStart
}

/**
 * 管理 gps / network / fused（API 31+）三个测试定位源：注册、推送、移除。
 * 每个源单独 try/catch，缺哪个都不影响其他的。
 */
class MockProviders(context: Context) {
    private val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val active = mutableListOf<String>()
    private val random = Random.Default

    fun start(): ProviderStart {
        stop()
        var denied = false
        for (name in candidateProviders()) {
            try {
                runCatching { lm.removeTestProvider(name) }
                add(name)
                lm.setTestProviderEnabled(name, true)
                active += name
            } catch (_: SecurityException) {
                denied = true
            } catch (_: Exception) {
                // 这个源在本机不可用，跳过。
            }
        }
        return when {
            active.isNotEmpty() -> ProviderStart.Ok(active.toList())
            denied -> ProviderStart.Failed(SimFailure.NOT_MOCK_APP)
            else -> ProviderStart.Failed(SimFailure.NO_PROVIDER)
        }
    }

    fun push(frame: MockFrame) {
        val position = if (frame.jitter) frame.position.jittered(random, JITTER_METERS) else frame.position
        val altitude = if (frame.jitter) frame.altitudeMeters + random.nextDouble(-0.3, 0.3) else frame.altitudeMeters
        for (name in active.toList()) {
            try {
                lm.setTestProviderLocation(name, build(name, frame, position, altitude))
            } catch (_: Exception) {
                // 单个源失败（例如被系统移除）不影响其他源。
            }
        }
    }

    fun stop() {
        for (name in active) {
            runCatching { lm.setTestProviderEnabled(name, false) }
            runCatching { lm.removeTestProvider(name) }
        }
        active.clear()
    }

    private fun add(name: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val props = ProviderProperties.Builder()
                .setHasNetworkRequirement(false)
                .setHasSatelliteRequirement(false)
                .setHasCellRequirement(false)
                .setHasMonetaryCost(false)
                .setHasAltitudeSupport(true)
                .setHasSpeedSupport(true)
                .setHasBearingSupport(true)
                .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
                .setAccuracy(ProviderProperties.ACCURACY_FINE)
                .build()
            lm.addTestProvider(name, props)
        } else {
            @Suppress("DEPRECATION")
            lm.addTestProvider(
                name, false, false, false, false, true, true, true,
                Criteria.POWER_LOW, Criteria.ACCURACY_FINE,
            )
        }
    }

    private fun build(provider: String, frame: MockFrame, position: Wgs84, altitude: Double): Location =
        Location(provider).apply {
            latitude = position.lat
            longitude = position.lng
            accuracy = frame.accuracyMeters
            this.altitude = altitude
            speed = frame.speedMps
            bearing = frame.bearing
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            verticalAccuracyMeters = frame.accuracyMeters
            speedAccuracyMetersPerSecond = 0.5f
            bearingAccuracyDegrees = 5f
            if (provider == LocationManager.GPS_PROVIDER) {
                extras = Bundle().apply { putInt("satellites", 12) }
            }
        }

    companion object {
        private const val JITTER_METERS = 0.5

        private fun candidateProviders(): List<String> = buildList {
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        }

        /**
         * 进程被杀或崩溃时，系统会保留测试定位源，并一直报最后那个位置。
         * 每次进程启动时先清掉，不再需要时位置才会回到真实值。
         */
        fun clearStale(context: Context) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            for (name in candidateProviders()) {
                runCatching { lm.removeTestProvider(name) }
            }
        }
    }
}
