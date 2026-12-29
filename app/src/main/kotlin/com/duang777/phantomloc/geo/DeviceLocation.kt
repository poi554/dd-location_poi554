package com.duang777.phantomloc.geo

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.location.LocationCompat
import androidx.core.location.LocationManagerCompat
import com.duang777.phantomloc.setup.SetupChecks
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

/** 只保留本次前台请求的非模拟读数，不写入历史、收藏或日志。 */
internal data class DeviceFix(
    val position: Wgs84,
    val accuracy: Float,
    val elapsedMs: Long,
)

internal fun validFix(
    latitude: Double, longitude: Double, accuracy: Float, isMock: Boolean,
    measuredMs: Long, nowMs: Long, requestedMs: Long,
): DeviceFix? {
    if (isMock || !accuracy.isFinite() || accuracy <= 0f) return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    // 网络提供器的测量时间可能略早于回调。拒绝旧缓存、未来时间及无时间戳的读数。
    if (measuredMs <= 0L || measuredMs > nowMs || nowMs - measuredMs > 10_000L ||
        measuredMs < requestedMs - 2_000L) return null
    return DeviceFix(Wgs84(latitude, longitude), accuracy, measuredMs)
}

internal sealed interface FixResult {
    data class Success(val fix: DeviceFix) : FixResult
    data object PermissionRequired : FixResult
    data class Failed(val message: String) : FixResult
}

@SuppressLint("MissingPermission") // SetupChecks 同时支持精确和大致位置，授权撤销另行处理
internal suspend fun requestDeviceFix(context: Context): FixResult {
    if (!SetupChecks.hasLocationPermission(context)) return FixResult.PermissionRequired
    val manager = context.getSystemService(LocationManager::class.java)
        ?: return FixResult.Failed("系统定位服务不可用")
    if (!LocationManagerCompat.isLocationEnabled(manager)) {
        return FixResult.Failed("系统定位已关闭，请开启后重试")
    }
    val providers = buildList {
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
    }
    val start = SystemClock.elapsedRealtime()
    val updates = Channel<DeviceFix>(Channel.BUFFERED)
    var sawMock = false
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val mock = LocationCompat.isMock(location)
            if (mock) sawMock = true
            validFix(location.latitude, location.longitude, location.accuracy, mock,
                location.elapsedRealtimeNanos / 1_000_000L, SystemClock.elapsedRealtime(), start)
                ?.let { updates.trySend(it) }
        }

        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
        @Deprecated("Android 8/9 compatibility")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    var registered = false
    var denied = false
    try {
        for (provider in providers) {
            try {
                if (!manager.isProviderEnabled(provider)) continue
                manager.requestLocationUpdates(provider, 1000L, 0f, listener, Looper.getMainLooper())
                registered = true
            } catch (_: IllegalArgumentException) {
                // 部分 ROM 不提供 fused，仍可用 GPS 或网络。
            } catch (_: SecurityException) {
                denied = true
            }
        }
        if (!registered) return if (denied) FixResult.PermissionRequired
            else FixResult.Failed("没有可用的定位源，请检查系统定位设置")

        // 首个可用读数最多等 15 秒。网络粗定位先到时，再给 GPS 一个短暂的精度提升窗口。
        var best = withTimeoutOrNull(15_000L) { updates.receive() }
            ?: return FixResult.Failed(if (sawMock) "只收到模拟位置，请停止模拟后重试"
                else "定位超时，请检查信号或到开阔处重试")
        if (best.accuracy > 20f) {
            withTimeoutOrNull(1_500L) {
                while (best.accuracy > 20f) {
                    val next = updates.receive()
                    if (next.accuracy < best.accuracy) best = next
                }
            }
        }
        return FixResult.Success(best)
    } finally {
        updates.close()
        if (registered) manager.removeUpdates(listener)
    }
}
