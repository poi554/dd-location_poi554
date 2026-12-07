package com.duang777.phantomloc.geo

/** 用户输入坐标时选择的坐标系。 */
enum class CoordSystem(val label: String) {
    WGS84("WGS-84"),
    GCJ02("GCJ-02"),
}

private val SEPARATORS = Regex("[,，;；\\s]+")

/**
 * 解析「纬度,经度」文本，返回统一的 WGS-84。无法解析或越界返回 null。
 * 高德拾取器给的是「经度,纬度」，第一个数超过 90 时自动对调。
 */
fun parseCoordinate(text: String, system: CoordSystem): Wgs84? {
    val parts = text.trim().split(SEPARATORS).filter { it.isNotEmpty() }
    if (parts.size != 2) return null
    var first = parts[0].toDoubleOrNull() ?: return null
    var second = parts[1].toDoubleOrNull() ?: return null
    if (!first.isFinite() || !second.isFinite()) return null
    if (kotlin.math.abs(first) > 90.0 && kotlin.math.abs(second) <= 90.0) {
        val t = first; first = second; second = t
    }
    if (first !in -90.0..90.0 || second !in -180.0..180.0) return null
    return when (system) {
        CoordSystem.WGS84 -> Wgs84(first, second)
        CoordSystem.GCJ02 -> Gcj02(first, second).toWgs84()
    }
}
