package com.duang777.phantomloc.data

import com.duang777.phantomloc.geo.Wgs84
import com.duang777.phantomloc.geo.distanceTo
import kotlinx.coroutines.flow.StateFlow

/** 两个点相距不到这个距离就视为同一个地点。 */
private const val SAME_PLACE_METERS = 2.0

/** 历史记录的纯逻辑：最新在前，同一地点只留一条，最多 [CAPACITY] 条。 */
object HistoryLog {
    const val CAPACITY = 50

    fun record(log: List<Place>, place: Place): List<Place> =
        (listOf(place) + log.filterNot { it.position.distanceTo(place.position) < SAME_PLACE_METERS }).take(CAPACITY)
}

class FavoritesRepo(private val store: JsonStore<List<Place>>) {
    val items: StateFlow<List<Place>> get() = store.flow

    fun isFavorite(position: Wgs84): Boolean = store.value.any { it.position.distanceTo(position) < SAME_PLACE_METERS }

    /** 已收藏就取消，否则加入。返回操作后是否处于收藏状态。 */
    fun toggle(place: Place): Boolean {
        val exists = isFavorite(place.position)
        store.update { list ->
            if (exists) list.filterNot { it.position.distanceTo(place.position) < SAME_PLACE_METERS } else listOf(place) + list
        }
        return !exists
    }

    fun remove(id: String) = store.update { list -> list.filterNot { it.id == id } }
}

class HistoryRepo(private val store: JsonStore<List<Place>>) {
    val items: StateFlow<List<Place>> get() = store.flow

    fun record(place: Place) = store.update { HistoryLog.record(it, place) }

    fun remove(id: String) = store.update { list -> list.filterNot { it.id == id } }

    fun clear() = store.update { emptyList() }
}

class RoutesRepo(private val store: JsonStore<List<SavedRoute>>) {
    val items: StateFlow<List<SavedRoute>> get() = store.flow

    fun save(route: SavedRoute) = store.update { listOf(route) + it }

    fun remove(id: String) = store.update { list -> list.filterNot { it.id == id } }
}
