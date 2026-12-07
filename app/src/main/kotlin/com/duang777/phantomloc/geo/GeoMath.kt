package com.duang777.phantomloc.geo

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

const val EARTH_RADIUS_M = 6_371_008.8

fun normalizeDegrees(deg: Double): Double {
    val r = deg % 360.0
    return if (r < 0) r + 360.0 else r
}

fun normalizeLongitude(lng: Double): Double {
    val r = ((lng + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
    return if (r == -180.0 && lng > 0) 180.0 else r
}

/** 大圆距离（米）。 */
fun Wgs84.distanceTo(other: Wgs84): Double {
    val p1 = Math.toRadians(lat)
    val p2 = Math.toRadians(other.lat)
    val dp = p2 - p1
    val dl = Math.toRadians(other.lng - lng)
    val h = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
    return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

/** 初始方位角，0 = 正北，顺时针，范围 [0, 360)。 */
fun Wgs84.bearingTo(other: Wgs84): Double {
    val p1 = Math.toRadians(lat)
    val p2 = Math.toRadians(other.lat)
    val dl = Math.toRadians(other.lng - lng)
    val y = sin(dl) * cos(p2)
    val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
    return normalizeDegrees(Math.toDegrees(atan2(y, x)))
}

/** 沿 [bearingDeg] 方向走 [meters] 米后的位置。 */
fun Wgs84.offset(bearingDeg: Double, meters: Double): Wgs84 {
    if (meters == 0.0) return this
    val delta = meters / EARTH_RADIUS_M
    val theta = Math.toRadians(bearingDeg)
    val p1 = Math.toRadians(lat)
    val l1 = Math.toRadians(lng)
    val p2 = asin((sin(p1) * cos(delta) + cos(p1) * sin(delta) * cos(theta)).coerceIn(-1.0, 1.0))
    val l2 = l1 + atan2(sin(theta) * sin(delta) * cos(p1), cos(delta) - sin(p1) * sin(p2))
    return Wgs84(Math.toDegrees(p2).coerceIn(-90.0, 90.0), normalizeLongitude(Math.toDegrees(l2)))
}

/** 两点间的线性插值，t 在 [0, 1]。路线段通常很短，线性插值与大圆的差别可以忽略。 */
fun lerp(a: Wgs84, b: Wgs84, t: Double): Wgs84 =
    Wgs84(a.lat + (b.lat - a.lat) * t, a.lng + (b.lng - a.lng) * t)

data class PathPoint(val position: Wgs84, val bearingDeg: Float)

/**
 * 路线的度量：按累计里程取点。[loop] 为真时把最后一点接回起点，首尾相连，
 * 这样循环时不会出现瞬移。
 */
class RoutePath(points: List<Wgs84>, loop: Boolean) {
    private val nodes: List<Wgs84> = if (loop && points.size >= 2) points + points.first() else points
    private val cumulative = DoubleArray(nodes.size)

    init {
        for (i in 1 until nodes.size) cumulative[i] = cumulative[i - 1] + nodes[i - 1].distanceTo(nodes[i])
    }

    val totalMeters: Double get() = if (nodes.isEmpty()) 0.0 else cumulative.last()

    val start: Wgs84 get() = nodes.first()
    val end: Wgs84 get() = nodes.last()

    fun pointAt(distanceMeters: Double): PathPoint {
        if (nodes.size < 2) return PathPoint(start, 0f)
        val d = distanceMeters.coerceIn(0.0, totalMeters)
        var seg = segmentIndexFor(d)
        val a = nodes[seg]
        val b = nodes[seg + 1]
        val segLen = cumulative[seg + 1] - cumulative[seg]
        val t = if (segLen <= 0.0) 0.0 else (d - cumulative[seg]) / segLen
        return PathPoint(lerp(a, b, t), a.bearingTo(b).toFloat())
    }

    /** 落在 d 所在的路段；零长度路段跳过，d 恰好等于总长时取最后一个有长度的路段。 */
    private fun segmentIndexFor(d: Double): Int {
        var lo = 0
        var hi = nodes.size - 2
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (cumulative[mid + 1] < d) lo = mid + 1 else hi = mid
        }
        var seg = lo
        while (seg < nodes.size - 2 && cumulative[seg + 1] - cumulative[seg] <= 0.0) seg++
        while (seg > 0 && cumulative[seg + 1] - cumulative[seg] <= 0.0) seg--
        return seg
    }
}

/** 在 [maxMeters] 半径的圆盘内随机偏一点，模拟真实 GPS 的微小抖动。 */
fun Wgs84.jittered(random: kotlin.random.Random, maxMeters: Double): Wgs84 =
    offset(random.nextDouble(0.0, 360.0), maxMeters * kotlin.math.sqrt(random.nextDouble()))
