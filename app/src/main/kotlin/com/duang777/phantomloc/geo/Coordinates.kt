package com.duang777.phantomloc.geo

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** 系统定位坐标。注入系统、存储、模拟计算都只用它。 */
@Serializable
data class Wgs84(val lat: Double, val lng: Double) {
    init {
        require(lat in -90.0..90.0 && lng in -180.0..180.0) { "坐标越界: $lat, $lng" }
    }
}

/** 高德地图坐标。只在 map/ 和 search/ 边界出现，进来后立刻转成 [Wgs84]。 */
data class Gcj02(val lat: Double, val lng: Double) {
    init {
        require(lat in -90.0..90.0 && lng in -180.0..180.0) { "坐标越界: $lat, $lng" }
    }
}

private const val SEMI_MAJOR = 6378245.0
private const val ECCENTRICITY_SQ = 0.00669342162296594323

private fun outsideChina(lat: Double, lng: Double): Boolean =
    lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271

private fun transformLat(x: Double, y: Double): Double {
    var r = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
    r += (20.0 * sin(6.0 * x * Math.PI) + 20.0 * sin(2.0 * x * Math.PI)) * 2.0 / 3.0
    r += (20.0 * sin(y * Math.PI) + 40.0 * sin(y / 3.0 * Math.PI)) * 2.0 / 3.0
    r += (160.0 * sin(y / 12.0 * Math.PI) + 320.0 * sin(y * Math.PI / 30.0)) * 2.0 / 3.0
    return r
}

private fun transformLng(x: Double, y: Double): Double {
    var r = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
    r += (20.0 * sin(6.0 * x * Math.PI) + 20.0 * sin(2.0 * x * Math.PI)) * 2.0 / 3.0
    r += (20.0 * sin(x * Math.PI) + 40.0 * sin(x / 3.0 * Math.PI)) * 2.0 / 3.0
    r += (150.0 * sin(x / 12.0 * Math.PI) + 300.0 * sin(x / 30.0 * Math.PI)) * 2.0 / 3.0
    return r
}

/** WGS-84 → GCJ-02 的偏移量（度）。 */
private fun offsetAt(lat: Double, lng: Double): Pair<Double, Double> {
    val dLat0 = transformLat(lng - 105.0, lat - 35.0)
    val dLng0 = transformLng(lng - 105.0, lat - 35.0)
    val radLat = lat / 180.0 * Math.PI
    var magic = sin(radLat)
    magic = 1 - ECCENTRICITY_SQ * magic * magic
    val sqrtMagic = sqrt(magic)
    val dLat = dLat0 * 180.0 / (SEMI_MAJOR * (1 - ECCENTRICITY_SQ) / (magic * sqrtMagic) * Math.PI)
    val dLng = dLng0 * 180.0 / (SEMI_MAJOR / sqrtMagic * cos(radLat) * Math.PI)
    return dLat to dLng
}

/** 中国境外原样返回。 */
fun Wgs84.toGcj02(): Gcj02 {
    if (outsideChina(lat, lng)) return Gcj02(lat, lng)
    val (dLat, dLng) = offsetAt(lat, lng)
    return Gcj02((lat + dLat).coerceIn(-90.0, 90.0), (lng + dLng).coerceIn(-180.0, 180.0))
}

/** 迭代反解：每步用当前猜测的正向偏移修正，收敛后误差远小于 0.5m。 */
fun Gcj02.toWgs84(): Wgs84 {
    if (outsideChina(lat, lng)) return Wgs84(lat, lng)
    var guessLat = lat
    var guessLng = lng
    repeat(MAX_INVERSE_ITERATIONS) {
        val (dLat, dLng) = offsetAt(guessLat, guessLng)
        val nextLat = lat - dLat
        val nextLng = lng - dLng
        val converged = abs(nextLat - guessLat) < INVERSE_EPSILON_DEG && abs(nextLng - guessLng) < INVERSE_EPSILON_DEG
        guessLat = nextLat
        guessLng = nextLng
        if (converged) return Wgs84(guessLat, guessLng)
    }
    return Wgs84(guessLat.coerceIn(-90.0, 90.0), guessLng.coerceIn(-180.0, 180.0))
}

private const val MAX_INVERSE_ITERATIONS = 30
private const val INVERSE_EPSILON_DEG = 1e-10
