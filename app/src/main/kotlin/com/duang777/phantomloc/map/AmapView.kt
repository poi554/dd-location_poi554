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
import androidx.compose.ui.Modifier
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
    picked: Wgs84?,
    route: List<Wgs84>,
    simulated: () -> Wgs84?,
    camera: CameraCommand?,
    logoBottomMarginPx: Int,
    onTap: (Wgs84) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val dark = isSystemInDarkTheme()
    val icons = remember { MarkerIcons(context) }

    val mapView = remember {
        val start = initialCenter.toLatLng()
        MapView(context, AMapOptions().camera(CameraPosition(start, 15f, 0f, 0f))).apply { onCreate(Bundle()) }
    }
    val aMap: AMap = remember(mapView) { mapView.map }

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

    // 选中点
    DisposableEffect(aMap, picked) {
        var marker: Marker? = null
        if (picked != null) {
            marker = aMap.addMarker(
                MarkerOptions().position(picked.toLatLng()).icon(icons.pin).anchor(0.5f, 0.96f).zIndex(2f).infoWindowEnable(false),
            )
        }
        onDispose { marker?.remove() }
    }

    // 路线折线 + 编号点
    DisposableEffect(aMap, route) {
        var line: Polyline? = null
        val markers = mutableListOf<Marker>()
        if (route.isNotEmpty()) {
            if (route.size >= 2) {
                line = aMap.addPolyline(
                    PolylineOptions().addAll(route.map { it.toLatLng() }).width(11f).color(0xFF5B5BF7.toInt()).zIndex(1f),
                )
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
            line?.remove()
            markers.forEach { it.remove() }
        }
    }

    // 模拟位置：脉冲标记，位置跟着状态走
    var simulatedMarker by remember { mutableStateOf<Marker?>(null) }
    val currentSimulated by rememberUpdatedState(simulated)
    LaunchedEffect(aMap) {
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

    // 相机指令
    LaunchedEffect(aMap, camera) {
        when (camera) {
            null -> Unit
            is CameraCommand.Center -> {
                val update = if (camera.zoom != null) {
                    CameraUpdateFactory.newLatLngZoom(camera.target.toLatLng(), camera.zoom)
                } else {
                    CameraUpdateFactory.newLatLng(camera.target.toLatLng())
                }
                aMap.animateCamera(update, 450, null)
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

    AndroidView(factory = { mapView }, modifier = modifier)
}
