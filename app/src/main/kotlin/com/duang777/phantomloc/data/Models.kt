package com.duang777.phantomloc.data

import com.duang777.phantomloc.geo.Wgs84
import kotlinx.serialization.Serializable
import java.util.UUID

/** 收藏、历史、搜索结果共用的地点。坐标一律是 WGS-84。 */
@Serializable
data class Place(
    val id: String,
    val name: String,
    val position: Wgs84,
    val address: String? = null,
    val savedAtMillis: Long = 0L,
) {
    companion object {
        fun create(name: String, position: Wgs84, address: String? = null, now: Long = System.currentTimeMillis()) =
            Place(UUID.randomUUID().toString(), name, position, address, now)
    }
}

@Serializable
data class SavedRoute(
    val id: String,
    val name: String,
    val points: List<Wgs84>,
    val speedMps: Float,
    val loop: Boolean,
    val savedAtMillis: Long = 0L,
) {
    companion object {
        fun create(name: String, points: List<Wgs84>, speedMps: Float, loop: Boolean, now: Long = System.currentTimeMillis()) =
            SavedRoute(UUID.randomUUID().toString(), name, points, speedMps, loop, now)
    }
}
