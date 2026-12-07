package com.duang777.phantomloc.search

import android.content.Context
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.core.PoiItem
import com.amap.api.services.help.Inputtips
import com.amap.api.services.help.InputtipsQuery
import com.amap.api.services.help.Tip
import com.amap.api.services.poisearch.PoiResult
import com.amap.api.services.poisearch.PoiSearch
import com.duang777.phantomloc.BuildConfig
import com.duang777.phantomloc.data.Place
import com.duang777.phantomloc.geo.Gcj02
import com.duang777.phantomloc.geo.toWgs84
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

sealed interface SearchOutcome {
    data class Hits(val places: List<Place>) : SearchOutcome
    data object MissingKey : SearchOutcome
    data class Failed(val code: Int) : SearchOutcome
}

/**
 * 高德搜索。GCJ-02 在这一层就转成 [Place]（WGS-84），外面看不到。
 * 调用方必须先完成隐私同意；没有 Key 时不创建任何搜索对象，直接返回 [SearchOutcome.MissingKey]。
 */
class PlaceSearch(context: Context) {
    private val appContext = context.applicationContext

    /** 输入联想：Inputtips。没有坐标的联想词（例如分类词）会被过滤。 */
    suspend fun suggest(keyword: String, city: String = ""): SearchOutcome {
        if (BuildConfig.AMAP_KEY.isBlank()) return SearchOutcome.MissingKey
        return suspendCancellableCoroutine { cont ->
            try {
                val query = InputtipsQuery(keyword, city).apply { cityLimit = false }
                val tips = Inputtips(appContext, query)
                tips.setInputtipsListener { list, code ->
                    if (!cont.isActive) return@setInputtipsListener
                    cont.resume(if (code == OK) SearchOutcome.Hits(list.orEmpty().mapNotNull(::tipToPlace)) else SearchOutcome.Failed(code))
                }
                tips.requestInputtipsAsyn()
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(SearchOutcome.Failed(-1))
            }
        }
    }

    /** 回车搜索：PoiSearch，取第一页。 */
    suspend fun search(keyword: String, city: String = ""): SearchOutcome {
        if (BuildConfig.AMAP_KEY.isBlank()) return SearchOutcome.MissingKey
        return suspendCancellableCoroutine { cont ->
            try {
                val query = PoiSearch.Query(keyword, "", city).apply {
                    pageSize = 20
                    pageNum = 1
                }
                val poi = PoiSearch(appContext, query)
                poi.setOnPoiSearchListener(object : PoiSearch.OnPoiSearchListener {
                    override fun onPoiSearched(result: PoiResult?, code: Int) {
                        if (!cont.isActive) return
                        cont.resume(
                            if (code == OK) SearchOutcome.Hits(result?.pois.orEmpty().mapNotNull(::poiToPlace)) else SearchOutcome.Failed(code),
                        )
                    }

                    override fun onPoiItemSearched(item: PoiItem?, code: Int) = Unit
                })
                poi.searchPOIAsyn()
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(SearchOutcome.Failed(-1))
            }
        }
    }

    private fun tipToPlace(tip: Tip): Place? {
        val point = tip.point.validOrNull() ?: return null
        return Place.create(
            name = tip.name.orEmpty().ifBlank { return null },
            position = point,
            address = listOf(tip.district, tip.address).filter { !it.isNullOrBlank() }.joinToString(" ").ifBlank { null },
        )
    }

    private fun poiToPlace(item: PoiItem): Place? {
        val point = item.latLonPoint.validOrNull() ?: return null
        return Place.create(
            name = item.title.orEmpty().ifBlank { return null },
            position = point,
            address = listOf(item.cityName, item.adName, item.snippet).filter { !it.isNullOrBlank() }.joinToString(" ").ifBlank { null },
        )
    }

    private fun LatLonPoint?.validOrNull(): com.duang777.phantomloc.geo.Wgs84? {
        if (this == null || (latitude == 0.0 && longitude == 0.0)) return null
        return try {
            Gcj02(latitude, longitude).toWgs84()
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private companion object {
        const val OK = 1000
    }
}
