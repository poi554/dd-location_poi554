package com.duang777.phantomloc.ui

import com.duang777.phantomloc.geo.Wgs84
import java.util.Locale

fun formatCoordinate(p: Wgs84): String = String.format(Locale.US, "%.6f, %.6f", p.lat, p.lng)

fun formatDistance(meters: Double): String =
    if (meters < 1000) String.format(Locale.US, "%d 米", meters.toInt()) else String.format(Locale.US, "%.2f 公里", meters / 1000.0)

fun formatElapsed(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60)
}

/** 「12 分 30 秒」「1 小时 5 分」。 */
fun formatDuration(seconds: Double): String {
    val s = seconds.toLong().coerceAtLeast(0)
    return when {
        s < 60 -> "$s 秒"
        s < 3600 -> "${s / 60} 分 ${s % 60} 秒"
        else -> "${s / 3600} 小时 ${s % 3600 / 60} 分"
    }
}

fun mpsToKmh(mps: Float): Float = mps * 3.6f

fun kmhToMps(kmh: Float): Float = kmh / 3.6f

fun formatKmh(mps: Float): String = String.format(Locale.US, "%.1f km/h", mpsToKmh(mps))
