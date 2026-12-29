package com.duang777.phantomloc.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.duang777.phantomloc.BuildConfig
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.data.Place
import com.duang777.phantomloc.data.SavedRoute
import com.duang777.phantomloc.geo.FixResult
import com.duang777.phantomloc.geo.requestDeviceFix
import com.duang777.phantomloc.geo.Wgs84
import com.duang777.phantomloc.geo.distanceTo
import com.duang777.phantomloc.map.CameraCommand
import com.duang777.phantomloc.search.PlaceSearch
import com.duang777.phantomloc.search.SearchOutcome
import com.duang777.phantomloc.setup.SetupChecks
import com.duang777.phantomloc.sim.RoutePlan
import com.duang777.phantomloc.sim.SimController
import com.duang777.phantomloc.sim.SimMode
import com.duang777.phantomloc.sim.SimState
import com.duang777.phantomloc.sim.SpeedMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class HomeTab(val label: String) { POINT("定点"), ROUTE("路线") }

data class PickedPoint(val position: Wgs84, val name: String? = null, val address: String? = null) {
    val title: String get() = name ?: "已选位置"
}

sealed interface SearchStatus {
    data object Idle : SearchStatus
    data object Loading : SearchStatus
    data object Empty : SearchStatus
    data class Error(val message: String) : SearchStatus
}

data class HomeUiState(
    val tab: HomeTab = HomeTab.POINT,
    val picked: PickedPoint? = null,
    val routePoints: List<Wgs84> = emptyList(),
    val routeSpeedMps: Float = SpeedMode.WALK.mps,
    val routeLoop: Boolean = false,
    val query: String = "",
    val suggestions: List<Place> = emptyList(),
    val searchStatus: SearchStatus = SearchStatus.Idle,
    val camera: CameraCommand? = null,
    val realPosition: Wgs84? = null,
    val locating: Boolean = false,
    /** 定点模拟正停在这里；地图上选中点和它重合时不再画图钉，免得和模拟标记叠在一起。 */
    val heldAt: Wgs84? = null,
) {
    val routeMeters: Double
        get() = routePoints.zipWithNext { a, b -> a.distanceTo(b) }.sum()
}

sealed interface HomeEvent {
    data class Message(val text: String) : HomeEvent
    data class NeedSetup(val text: String) : HomeEvent
}

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val graph = PhantomApp.graph
    private val search = PlaceSearch(app)

    /** 等待真实定位时的底图中心，不代表设备位置。 */
    val initialCenter: Wgs84 = graph.history.items.value.firstOrNull()?.position ?: Wgs84(39.9042, 116.4074)

    private val _ui = MutableStateFlow(HomeUiState(routeSpeedMps = graph.settings.value.walkMps))
    val ui: StateFlow<HomeUiState> = _ui.asStateFlow()

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    private var searchJob: Job? = null
    private var locationJob: Job? = null
    private var needsInitialFix = true
    private var followFix = false

    /** 首次进入或从设置授予定位权限后再请求。后台、弹层和模拟期间不主动定位。 */
    fun onHomeVisible() {
        if (!SetupChecks.hasLocationPermission(getApplication())) {
            needsInitialFix = true
            _ui.update { it.copy(realPosition = null) }
            return
        }
        if (needsInitialFix && SimController.state.value is SimState.Idle) locate()
    }

    fun cancelLocation() {
        if (_ui.value.locating && followFix) needsInitialFix = true
        locationJob?.cancel()
        locationJob = null
        _ui.update { it.copy(locating = false) }
    }

    fun userMovedMap() {
        followFix = false
        needsInitialFix = false
    }

    fun locate() {
        if (SimController.state.value is SimState.Running) {
            val last = _ui.value.realPosition
            if (last != null) centerOn(last)
            emit(HomeEvent.Message(if (last != null) "蓝点为上次真实位置，停止模拟后可刷新"
                else "正在模拟，停止后才能获取真实位置"))
            return
        }
        locationJob?.cancel()
        needsInitialFix = false
        followFix = true
        _ui.update { it.copy(locating = true) }
        locationJob = viewModelScope.launch {
            val result = try {
                requestDeviceFix(getApplication())
            } catch (_: SecurityException) {
                FixResult.PermissionRequired
            } catch (_: RuntimeException) {
                FixResult.Failed("系统定位暂不可用，请稍后重试")
            }
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            _ui.update { it.copy(locating = false) }
            if (SimController.state.value is SimState.Running) return@launch
            when (result) {
                is FixResult.Success -> {
                    val fix = result.fix
                    _ui.update { state ->
                        state.copy(
                            realPosition = fix.position,
                            camera = if (followFix) CameraCommand.Center(fix.position, zoom = 16f) else state.camera,
                        )
                    }
                    if (followFix) {
                        val kind = if (fix.accuracy > 100f) "大致位置" else "已获取当前位置"
                        emit(HomeEvent.Message("$kind · 精度约 ${fix.accuracy.toInt().coerceAtLeast(1)} 米"))
                    }
                }
                FixResult.PermissionRequired -> {
                    needsInitialFix = true
                    _ui.update { it.copy(realPosition = null) }
                    emit(HomeEvent.NeedSetup("请允许 DD定位 访问位置信息"))
                }
                is FixResult.Failed -> if (followFix) {
                    val last = _ui.value.realPosition
                    centerOn(last ?: initialCenter)
                    val fallback = when {
                        last != null -> "显示上次定位"
                        graph.history.items.value.isNotEmpty() -> "显示历史位置"
                        else -> "显示默认地图"
                    }
                    emit(HomeEvent.Message("${result.message}，$fallback"))
                }
            }
        }
    }

    fun onMapTap(position: Wgs84) {
        val state = _ui.value
        val running = SimController.state.value as? SimState.Running
        when {
            running?.mode is SimMode.Route -> Unit
            state.tab == HomeTab.ROUTE && running == null -> _ui.update { it.copy(routePoints = it.routePoints + position) }
            else -> _ui.update { it.copy(picked = PickedPoint(position)) }
        }
    }

    fun pick(place: Place) {
        userMovedMap()
        searchJob?.cancel()
        _ui.update {
            it.copy(
                tab = HomeTab.POINT,
                picked = PickedPoint(place.position, place.name, place.address),
                query = "",
                suggestions = emptyList(),
                searchStatus = SearchStatus.Idle,
                camera = CameraCommand.Center(place.position, zoom = 16f),
            )
        }
    }

    fun pickPosition(position: Wgs84) {
        userMovedMap()
        _ui.update { it.copy(tab = HomeTab.POINT, picked = PickedPoint(position), camera = CameraCommand.Center(position, zoom = 16f)) }
    }

    fun centerOn(position: Wgs84) {
        _ui.update { it.copy(camera = CameraCommand.Center(position)) }
    }

    fun selectTab(tab: HomeTab) = _ui.update { it.copy(tab = tab) }

    fun onQueryChange(text: String) {
        searchJob?.cancel()
        _ui.update { it.copy(query = text, searchStatus = if (text.isBlank()) SearchStatus.Idle else it.searchStatus) }
        if (text.isBlank()) {
            _ui.update { it.copy(suggestions = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350)
            runSearch(text, deep = false)
        }
    }

    fun submitQuery() {
        val text = _ui.value.query.trim()
        if (text.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch { runSearch(text, deep = true) }
    }

    fun clearQuery() = onQueryChange("")

    private suspend fun runSearch(text: String, deep: Boolean) {
        _ui.update { it.copy(searchStatus = SearchStatus.Loading) }
        val outcome = if (deep) search.search(text) else search.suggest(text)
        _ui.update { state ->
            if (state.query.trim() != text.trim()) return@update state
            when (outcome) {
                is SearchOutcome.Hits ->
                    state.copy(suggestions = outcome.places, searchStatus = if (outcome.places.isEmpty()) SearchStatus.Empty else SearchStatus.Idle)
                SearchOutcome.MissingKey ->
                    state.copy(suggestions = emptyList(), searchStatus = SearchStatus.Error("未配置高德 Key，搜索不可用。可以用「输入坐标」定位"))
                is SearchOutcome.Failed ->
                    state.copy(suggestions = emptyList(), searchStatus = SearchStatus.Error("搜索失败（错误码 ${outcome.code}），请检查网络和高德 Key"))
            }
        }
    }

    fun saveFavorite(picked: PickedPoint, name: String) {
        val trimmed = name.trim().ifEmpty { return }
        graph.favorites.add(Place.create(trimmed, picked.position, picked.address))
        _ui.update { if (it.picked == picked) it.copy(picked = picked.copy(name = trimmed)) else it }
        emit(HomeEvent.Message("已加入收藏"))
    }

    fun removeFavorite(place: Place) {
        graph.favorites.remove(place.id)
        emit(HomeEvent.Message("已取消收藏"))
    }

    fun renameFavorite(place: Place, name: String) {
        val trimmed = name.trim().ifEmpty { return }
        graph.favorites.rename(place.id, trimmed)
        _ui.update { state ->
            val picked = state.picked
            if (picked != null && picked.position == place.position) state.copy(picked = picked.copy(name = trimmed))
            else state
        }
    }

    fun startHold() {
        val picked = _ui.value.picked ?: return emit(HomeEvent.Message("先在地图上点一个位置"))
        if (!ensureReady()) return
        graph.history.record(Place.create(picked.name ?: coordinateLabel(picked.position), picked.position, picked.address))
        val mode = SimController.speedMode.value
        userMovedMap()
        cancelLocation()
        SimController.startHold(picked.position, mode, graph.settings.value.speedOf(mode))
        _ui.update { it.copy(heldAt = picked.position) }
    }

    fun clearHeld() = _ui.update { it.copy(heldAt = null) }

    fun teleportToPicked() {
        val picked = _ui.value.picked ?: return
        graph.history.record(Place.create(picked.name ?: coordinateLabel(picked.position), picked.position, picked.address))
        SimController.teleport(picked.position)
        _ui.update { it.copy(heldAt = picked.position, camera = CameraCommand.Center(picked.position)) }
    }

    fun undoRoutePoint() = _ui.update { it.copy(routePoints = it.routePoints.dropLast(1)) }

    fun clearRoute() = _ui.update { it.copy(routePoints = emptyList()) }

    fun setRouteSpeed(mps: Float) = _ui.update { it.copy(routeSpeedMps = mps) }

    fun setRouteLoop(loop: Boolean) = _ui.update { it.copy(routeLoop = loop) }

    fun loadRoute(route: SavedRoute) {
        userMovedMap()
        _ui.update {
            it.copy(
                tab = HomeTab.ROUTE,
                routePoints = route.points,
                routeSpeedMps = route.speedMps,
                routeLoop = route.loop,
                camera = CameraCommand.Fit(route.points),
            )
        }
    }

    fun saveRoute(name: String) {
        val s = _ui.value
        if (s.routePoints.size < 2) return emit(HomeEvent.Message("路线至少需要两个点"))
        graph.routes.save(SavedRoute.create(name.ifBlank { "我的路线" }, s.routePoints, s.routeSpeedMps, s.routeLoop))
        emit(HomeEvent.Message("路线已保存"))
    }

    fun startRoute() {
        val s = _ui.value
        if (s.routePoints.size < 2) return emit(HomeEvent.Message("路线至少需要两个点，在地图上依次点选"))
        if (!ensureReady()) return
        val first = s.routePoints.first()
        graph.history.record(Place.create("路线起点", first))
        userMovedMap()
        cancelLocation()
        SimController.startRoute(RoutePlan(s.routePoints, s.routeSpeedMps, s.routeLoop))
    }

    fun requestMoreRoutePoints() = emit(HomeEvent.Message("路线至少需要两个点"))

    fun requestOverlayPermission() = emit(HomeEvent.NeedSetup("摇杆需要先开启悬浮窗权限"))

    private fun ensureReady(): Boolean {
        val missing = SetupChecks.missingRequired(getApplication())
        if (missing.isEmpty()) return true
        emit(HomeEvent.NeedSetup("还差「${missing.first().title}」，先完成设置"))
        return false
    }

    private fun emit(event: HomeEvent) {
        _events.tryEmit(event)
    }

    companion object {
        fun coordinateLabel(p: Wgs84): String = String.format(Locale.US, "%.5f, %.5f", p.lat, p.lng)

        // 旧版给地图选点自动生成五位小数的坐标标题，改名时无需手动删除它。
        fun editableName(name: String?, position: Wgs84): String =
            name.orEmpty().takeUnless { it == coordinateLabel(position) }.orEmpty()

        val hasAmapKey: Boolean get() = BuildConfig.AMAP_KEY.isNotBlank()
    }
}
