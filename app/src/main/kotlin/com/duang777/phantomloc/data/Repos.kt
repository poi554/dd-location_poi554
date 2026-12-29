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

internal fun List<Place>.favoriteAt(position: Wgs84): Place? =
    firstOrNull { it.position.distanceTo(position) < SAME_PLACE_METERS }

class FavoritesRepo(private val store: JsonStore<List<Place>>) {
    val items: StateFlow<List<Place>> get() = store.flow

    // 新增与取消分开处理，重复提交不会把之前的收藏删除。
    fun add(place: Place) {
        val name = place.name.trim().ifEmpty { return }
        store.update { list ->
            if (list.favoriteAt(place.position) != null) list else listOf(place.copy(name = name)) + list
        }
    }

    fun rename(id: String, name: String) {
        val trimmed = name.trim().ifEmpty { return }
        store.update { list -> list.map { if (it.id == id) it.copy(name = trimmed) else it } }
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
