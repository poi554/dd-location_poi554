package com.duang777.phantomloc.map

import android.graphics.Point
import android.os.Bundle
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.amap.api.maps.AMap
import com.amap.api.maps.AMapOptions
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.MapView
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.Polyline
import com.amap.api.maps.model.PolylineOptions
import com.duang777.phantomloc.geo.Gcj02
import com.duang777.phantomloc.geo.Wgs84
import com.duang777.phantomloc.geo.toGcj02
import com.duang777.phantomloc.geo.toWgs84
import kotlin.math.hypot

/** 一次性的相机指令。[nonce] 让「再次居中到同一点」也能触发。 */
sealed interface CameraCommand {
    val nonce: Long

    data class Center(val target: Wgs84, val zoom: Float? = null, override val nonce: Long = System.nanoTime()) : CameraCommand
    data class Fit(val points: List<Wgs84>, override val nonce: Long = System.nanoTime()) : CameraCommand
}

private const val TAP_TIMEOUT_MS = 300L

private fun Wgs84.toLatLng(): LatLng = toGcj02().let { LatLng(it.lat, it.lng) }

/**
 * 高德 MapView 的 Compose 封装。GCJ-02 只在这里出现：
 * 传进来的都是 [Wgs84]，显示前转换；点击回调出去前转回 [Wgs84]。
 *
 * [simulated] 是 lambda 而不是值：模拟位置每秒变 5 次，只在 snapshotFlow 里读它，
 * 不会带着整个首页一起重组。
 */
@Composable
fun AmapView(
    modifier: Modifier = Modifier,
    initialCenter: Wgs84,
    realPosition: Wgs84?,
    picked: Wgs84?,
    route: List<Wgs84>,
    traveled: () -> List<Wgs84>,
    simulated: () -> Wgs84?,
    camera: CameraCommand?,
    logoBottomMarginPx: Int,
    onMapGesture: () -> Unit,
    onTap: (Wgs84) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val dark = isSystemInDarkTheme()
    val icons = remember(dark) { MarkerIcons(context, dark) }

    val mapView = remember {
        val start = initialCenter.toLatLng()
        MapView(context, AMapOptions().camera(CameraPosition(start, 15f, 0f, 0f))).apply { onCreate(Bundle()) }
    }
    val aMap: AMap = remember(mapView) { mapView.map }
    var mapLoaded by remember(aMap) { mutableStateOf(false) }
    var cancelledCamera by remember(aMap) { mutableStateOf<Long?>(null) }
    val currentCamera by rememberUpdatedState(camera)
    val currentOnMapGesture by rememberUpdatedState(onMapGesture)

    DisposableEffect(aMap) {
        val listener = AMap.OnMapLoadedListener { mapLoaded = true }
        aMap.addOnMapLoadedListener(listener)
        onDispose { aMap.removeOnMapLoadedListener(listener) }
    }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(aMap) {
        aMap.uiSettings.apply {
            isZoomControlsEnabled = false
            isCompassEnabled = false
            isMyLocationButtonEnabled = false
            isScaleControlsEnabled = true
            isTiltGesturesEnabled = false
        }
    }
    LaunchedEffect(aMap, logoBottomMarginPx) {
        aMap.uiSettings.setLogoBottomMargin(logoBottomMarginPx)
        aMap.uiSettings.setLogoLeftMargin(0)
    }
    LaunchedEffect(aMap, dark) {
        aMap.mapType = if (dark) AMap.MAP_TYPE_NIGHT else AMap.MAP_TYPE_NORMAL
    }

    // 点击自己从原始触摸事件里识别：高德会把点到 POI 的点击吞掉（不走 onMapClick），
    // 选点就会时灵时不灵。屏幕坐标经投影转成 GCJ-02，再在这里转回 WGS-84。
    val currentOnTap by rememberUpdatedState(onTap)
    val touchSlop = remember { ViewConfiguration.get(context).scaledTouchSlop }
    DisposableEffect(aMap) {
        var downX = 0f
        var downY = 0f
        var downAt = 0L
        var candidate = false
        aMap.setOnMapTouchListener { event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    // 用户已接管地图，首屏加载完成时不能再重放旧相机指令。
                    cancelledCamera = currentCamera?.nonce
                    aMap.stopAnimation()
                    currentOnMapGesture()
                    downX = event.x
                    downY = event.y
                    downAt = event.eventTime
                    candidate = true
                }
                MotionEvent.ACTION_POINTER_DOWN -> candidate = false
                MotionEvent.ACTION_MOVE ->
                    if (candidate && hypot(event.x - downX, event.y - downY) > touchSlop) candidate = false
                MotionEvent.ACTION_UP -> {
                    if (candidate && event.eventTime - downAt < TAP_TIMEOUT_MS) {
                        val ll = aMap.projection.fromScreenLocation(Point(event.x.toInt(), event.y.toInt()))
                        currentOnTap(Gcj02(ll.latitude, ll.longitude).toWgs84())
                    }
                    candidate = false
                }
                MotionEvent.ACTION_CANCEL -> candidate = false
            }
        }
        aMap.setOnMarkerClickListener { true }
        onDispose {
            aMap.setOnMapTouchListener(null)
            aMap.setOnMarkerClickListener(null)
        }
    }

    DisposableEffect(aMap, realPosition, icons) {
        val marker = realPosition?.let {
            aMap.addMarker(
                MarkerOptions().position(it.toLatLng()).icon(icons.realDot)
                    .anchor(0.5f, 0.5f).zIndex(1.8f).infoWindowEnable(false),
            )
        }
        onDispose { marker?.remove() }
    }

    DisposableEffect(aMap, picked, icons) {
        var marker: Marker? = null
        if (picked != null) {
            marker = aMap.addMarker(
                MarkerOptions().position(picked.toLatLng()).icon(icons.pin).anchor(0.5f, icons.pinAnchorY).zIndex(2f).infoWindowEnable(false),
            )
        }
        onDispose { marker?.remove() }
    }

    val density = context.resources.displayMetrics.density
    DisposableEffect(aMap, route, icons) {
        val lines = mutableListOf<Polyline>()
        val markers = mutableListOf<Marker>()
        if (route.isNotEmpty()) {
            if (route.size >= 2) {
                val points = route.map { it.toLatLng() }
                // 细白边垫在 Ink 线下面，压在深色底图上也看得清。
                lines += aMap.addPolyline(PolylineOptions().addAll(points).width(9f * density).color(icons.casing).zIndex(1f))
                lines += aMap.addPolyline(PolylineOptions().addAll(points).width(6f * density).color(icons.inkColor).zIndex(1.1f))
            }
            route.forEachIndexed { i, p ->
                val kind = when {
                    i == 0 -> WaypointKind.START
                    i == route.lastIndex -> WaypointKind.END
                    else -> WaypointKind.MID
                }
                markers += aMap.addMarker(
                    MarkerOptions().position(p.toLatLng()).icon(icons.waypoint(i + 1, kind)).anchor(0.5f, 0.5f).zIndex(3f).infoWindowEnable(false),
                )
            }
        }
        onDispose {
            lines.forEach { it.remove() }
            markers.forEach { it.remove() }
        }
    }

    // 运行时已走过的部分：Ink 管子里一条 Volt。
    val currentTraveled by rememberUpdatedState(traveled)
    var traveledLines by remember { mutableStateOf<Pair<Polyline, Polyline>?>(null) }
    LaunchedEffect(aMap, icons) {
        traveledLines?.let { it.first.remove(); it.second.remove() }
        traveledLines = null
        snapshotFlow { currentTraveled() }.distinctUntilChanged().collect { points ->
            val lines = traveledLines
            if (points.size < 2) {
                lines?.let { it.first.remove(); it.second.remove() }
                traveledLines = null
            } else {
                val latLngs = points.map { it.toLatLng() }
                if (lines == null) {
                    val tube = aMap.addPolyline(PolylineOptions().addAll(latLngs).width(9f * density).color(icons.tubeColor).zIndex(1.15f))
                    val stripe = aMap.addPolyline(PolylineOptions().addAll(latLngs).width(5f * density).color(icons.voltColor).zIndex(1.2f))
                    traveledLines = tube to stripe
                } else {
                    lines.first.points = latLngs
                    lines.second.points = latLngs
                }
            }
        }
    }
    DisposableEffect(aMap) { onDispose { traveledLines?.let { it.first.remove(); it.second.remove() }; traveledLines = null } }

    var simulatedMarker by remember { mutableStateOf<Marker?>(null) }
    val currentSimulated by rememberUpdatedState(simulated)
    LaunchedEffect(aMap, icons) {
        simulatedMarker?.remove()
        simulatedMarker = null
        snapshotFlow { currentSimulated() }.collect { position ->
            val current = simulatedMarker
            when {
                position == null -> {
                    current?.remove()
                    simulatedMarker = null
                }
                current == null -> {
                    simulatedMarker = aMap.addMarker(
                        MarkerOptions().position(position.toLatLng()).icons(icons.pulseFrames).period(3)
                            .anchor(0.5f, 0.5f).zIndex(4f).infoWindowEnable(false),
                    )
                }
                else -> current.position = position.toLatLng()
            }
        }
    }
    DisposableEffect(aMap) { onDispose { simulatedMarker?.remove(); simulatedMarker = null } }

    // 路线面板较高时，屏幕正中会被挡住。把定位锚点放在搜索栏和面板之间。
    var mapSize by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(aMap, mapLoaded, mapSize, logoBottomMarginPx) {
        if (!mapLoaded || mapSize == IntSize.Zero) return@LaunchedEffect
        val middle = mapSize.height / 2
        val bottom = mapSize.height - logoBottomMarginPx
        val top = (104 * density).toInt()
        val anchorY = if (bottom < middle + 32 * density && bottom > top) (top + bottom) / 2 else middle
        aMap.setPointToCenter(mapSize.width / 2, anchorY)
    }

    // 首帧前定位可能已返回。先设置中心，地图就绪后再确认，避免初始镜头覆盖定位。
    LaunchedEffect(aMap, camera, mapLoaded) {
        if (camera == null || camera.nonce == cancelledCamera) return@LaunchedEffect
        when (camera) {
            is CameraCommand.Center -> {
                val update = if (camera.zoom != null) {
                    CameraUpdateFactory.newLatLngZoom(camera.target.toLatLng(), camera.zoom)
                } else {
                    CameraUpdateFactory.newLatLng(camera.target.toLatLng())
                }
                if (mapLoaded) aMap.animateCamera(update, 450, null) else aMap.moveCamera(update)
            }
            is CameraCommand.Fit -> {
                if (camera.points.size == 1) {
                    aMap.animateCamera(CameraUpdateFactory.newLatLngZoom(camera.points[0].toLatLng(), 16f), 450, null)
                } else if (camera.points.size > 1) {
                    val bounds = LatLngBounds.builder().apply { camera.points.forEach { include(it.toLatLng()) } }.build()
                    aMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 160), 450, null)
                }
            }
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier.onSizeChanged { mapSize = it })
}
