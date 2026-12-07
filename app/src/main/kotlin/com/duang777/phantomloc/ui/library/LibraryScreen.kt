package com.duang777.phantomloc.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.data.Place
import com.duang777.phantomloc.data.SavedRoute
import com.duang777.phantomloc.geo.distanceTo
import com.duang777.phantomloc.ui.components.ScreenScaffold
import com.duang777.phantomloc.ui.components.SegmentedTabs
import com.duang777.phantomloc.ui.components.SoftIconButton
import com.duang777.phantomloc.ui.formatCoordinate
import com.duang777.phantomloc.ui.formatDistance
import com.duang777.phantomloc.ui.formatKmh
import com.duang777.phantomloc.ui.home.HomeViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LibraryTab(val label: String) { FAVORITES("收藏"), HISTORY("历史"), ROUTES("路线") }

@Composable
fun LibraryScreen(onBack: () -> Unit, vm: HomeViewModel = viewModel()) {
    val graph = PhantomApp.graph
    val favorites by graph.favorites.items.collectAsState()
    val history by graph.history.items.collectAsState()
    val routes by graph.routes.items.collectAsState()
    var tab by rememberSaveable { mutableStateOf(LibraryTab.FAVORITES) }

    ScreenScaffold(
        title = "收藏与历史",
        onBack = onBack,
        actions = {
            if (tab == LibraryTab.HISTORY && history.isNotEmpty()) {
                SoftIconButton(Icons.Rounded.DeleteSweep, "清空历史", onClick = graph.history::clear, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(8.dp))
            SegmentedTabs(
                options = LibraryTab.entries.map { it to "${it.label} ${when (it) { LibraryTab.FAVORITES -> favorites.size; LibraryTab.HISTORY -> history.size; LibraryTab.ROUTES -> routes.size }}" },
                selected = tab,
                onSelect = { tab = it },
            )
            Spacer(Modifier.height(12.dp))
            when (tab) {
                LibraryTab.FAVORITES -> PlaceList(
                    items = favorites,
                    icon = Icons.Rounded.Star,
                    emptyTitle = "还没有收藏",
                    emptyHint = "在首页选好位置后，点卡片右侧的星标",
                    showTime = false,
                    onPick = { vm.pick(it); onBack() },
                    onRemove = { graph.favorites.remove(it.id) },
                )
                LibraryTab.HISTORY -> PlaceList(
                    items = history,
                    icon = Icons.Rounded.History,
                    emptyTitle = "还没有历史记录",
                    emptyHint = "开始过的模拟位置会按时间记在这里，最多 50 条",
                    showTime = true,
                    onPick = { vm.pick(it); onBack() },
                    onRemove = { graph.history.remove(it.id) },
                )
                LibraryTab.ROUTES -> RouteList(
                    items = routes,
                    onPick = { vm.loadRoute(it); onBack() },
                    onRemove = { graph.routes.remove(it.id) },
                )
            }
        }
    }
}

@Composable
private fun PlaceList(
    items: List<Place>,
    icon: ImageVector,
    emptyTitle: String,
    emptyHint: String,
    showTime: Boolean,
    onPick: (Place) -> Unit,
    onRemove: (Place) -> Unit,
) {
    if (items.isEmpty()) return EmptyState(icon, emptyTitle, emptyHint)
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(items, key = { it.id }) { place ->
            ListCard(
                icon = if (showTime) Icons.Rounded.Place else icon,
                title = place.name,
                subtitle = place.address ?: placeSubtitle(place),
                trailing = if (showTime) formatTime(place.savedAtMillis) else null,
                onClick = { onPick(place) },
                onRemove = { onRemove(place) },
            )
        }
        item { Spacer(Modifier.height(24.dp).navigationBarsPadding()) }
    }
}

/** 名字已经是坐标时，副标题给出精确到 6 位的 WGS-84 坐标，避免同一串数字写两遍。 */
private fun placeSubtitle(place: Place): String =
    if (place.name == HomeViewModel.coordinateLabel(place.position)) "地图选点 · WGS-84 " + formatCoordinate(place.position)
    else formatCoordinate(place.position)

@Composable
private fun RouteList(items: List<SavedRoute>, onPick: (SavedRoute) -> Unit, onRemove: (SavedRoute) -> Unit) {
    if (items.isEmpty()) return EmptyState(Icons.Rounded.Route, "还没有保存的路线", "在「路线」页画好路线后，点保存图标")
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(items, key = { it.id }) { route ->
            val meters = route.points.zipWithNext { a, b -> a.distanceTo(b) }.sum()
            ListCard(
                icon = Icons.Rounded.Route,
                title = route.name,
                subtitle = "${route.points.size} 个点 · ${formatDistance(meters)} · ${formatKmh(route.speedMps)}" + if (route.loop) " · 循环" else "",
                trailing = formatTime(route.savedAtMillis),
                onClick = { onPick(route) },
                onRemove = { onRemove(route) },
            )
        }
        item { Spacer(Modifier.height(24.dp).navigationBarsPadding()) }
    }
}

@Composable
private fun ListCard(icon: ImageVector, title: String, subtitle: String, trailing: String?, onClick: () -> Unit, onRemove: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (trailing != null) {
                    Text(trailing, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }
            }
            SoftIconButton(Icons.Rounded.DeleteOutline, "删除", onClick = onRemove, size = 40.dp)
        }
    }
}

@Composable
private fun EmptyState(icon: ImageVector, title: String, hint: String) {
    Column(Modifier.fillMaxSize().padding(bottom = 80.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
    }
}

private fun formatTime(millis: Long): String =
    if (millis <= 0) "" else SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(millis))
