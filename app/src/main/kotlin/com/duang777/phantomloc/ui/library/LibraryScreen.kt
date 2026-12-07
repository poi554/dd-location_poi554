package com.duang777.phantomloc.ui.library

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.data.Place
import com.duang777.phantomloc.data.SavedRoute
import com.duang777.phantomloc.geo.distanceTo
import com.duang777.phantomloc.ui.components.ConnectedChoice
import com.duang777.phantomloc.ui.components.DdPin
import com.duang777.phantomloc.ui.components.ScreenScaffold
import com.duang777.phantomloc.ui.components.SegmentGap
import com.duang777.phantomloc.ui.components.SegmentedItem
import com.duang777.phantomloc.ui.components.ShapeBadge
import com.duang777.phantomloc.ui.components.SoftIconButton
import com.duang777.phantomloc.ui.components.segmentShape
import com.duang777.phantomloc.ui.formatCoordinate
import com.duang777.phantomloc.ui.formatDistance
import com.duang777.phantomloc.ui.formatKmh
import com.duang777.phantomloc.ui.home.HomeViewModel
import com.duang777.phantomloc.ui.theme.NumberStyles
import com.duang777.phantomloc.ui.theme.phantom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LibraryTab(val label: String) { FAVORITES("收藏"), HISTORY("历史"), ROUTES("路线") }

/** 每类条目固定一种形状：收藏 Sunny，历史 Cookie9Sided，路线 Clover4Leaf。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun LibraryTab.polygon(): RoundedPolygon = when (this) {
    LibraryTab.FAVORITES -> MaterialShapes.Sunny
    LibraryTab.HISTORY -> MaterialShapes.Cookie9Sided
    LibraryTab.ROUTES -> MaterialShapes.Clover4Leaf
}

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
                SoftIconButton(Icons.Rounded.DeleteSweep, "清空历史", onClick = graph.history::clear)
            }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(4.dp))
            ConnectedChoice(
                options = LibraryTab.entries.map {
                    it to "${it.label} ${when (it) { LibraryTab.FAVORITES -> favorites.size; LibraryTab.HISTORY -> history.size; LibraryTab.ROUTES -> routes.size }}"
                },
                selected = tab,
                onSelect = { tab = it },
            )
            Spacer(Modifier.height(16.dp))
            when (tab) {
                LibraryTab.FAVORITES -> PlaceList(
                    items = favorites,
                    tab = tab,
                    emptyTitle = "还没有收藏",
                    emptyHint = "在首页选好位置后，点卡片右侧的星标",
                    showTime = false,
                    onPick = { vm.pick(it); onBack() },
                    onRemove = { graph.favorites.remove(it.id) },
                )
                LibraryTab.HISTORY -> PlaceList(
                    items = history,
                    tab = tab,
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
    tab: LibraryTab,
    emptyTitle: String,
    emptyHint: String,
    showTime: Boolean,
    onPick: (Place) -> Unit,
    onRemove: (Place) -> Unit,
) {
    if (items.isEmpty()) return EmptyState(emptyTitle, emptyHint)
    val icon = if (tab == LibraryTab.FAVORITES) Icons.Rounded.Star else Icons.Rounded.History
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(SegmentGap)) {
        itemsIndexed(items, key = { _, it -> it.id }) { index, place ->
            SwipeRow(shape = segmentShape(index, items.size), onRemove = { onRemove(place) }, modifier = Modifier.animateItem()) { shape ->
                ListRow(
                    shape = shape,
                    polygon = tab.polygon(),
                    icon = icon,
                    title = place.name,
                    subtitle = place.address ?: placeSubtitle(place),
                    trailing = if (showTime) formatTime(place.savedAtMillis) else null,
                    onClick = { onPick(place) },
                )
            }
        }
        item { Spacer(Modifier.height(24.dp).navigationBarsPadding()) }
    }
}

/** 名字已经是坐标时，副标题给出精确到 6 位的 WGS-84 坐标，避免同一串数字写两遍。 */
private fun placeSubtitle(place: Place): String =
    if (place.name == HomeViewModel.coordinateLabel(place.position)) "坐标点 · WGS-84 " + formatCoordinate(place.position)
    else formatCoordinate(place.position)

@Composable
private fun RouteList(items: List<SavedRoute>, onPick: (SavedRoute) -> Unit, onRemove: (SavedRoute) -> Unit) {
    if (items.isEmpty()) return EmptyState("还没有保存的路线", "在「路线」页画好路线后，点保存图标")
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(SegmentGap)) {
        itemsIndexed(items, key = { _, it -> it.id }) { index, route ->
            val meters = route.points.zipWithNext { a, b -> a.distanceTo(b) }.sum()
            SwipeRow(shape = segmentShape(index, items.size), onRemove = { onRemove(route) }, modifier = Modifier.animateItem()) { shape ->
                ListRow(
                    shape = shape,
                    polygon = LibraryTab.ROUTES.polygon(),
                    icon = Icons.Rounded.Route,
                    title = route.name,
                    subtitle = "${route.points.size} 个点 · ${formatDistance(meters)} · ${formatKmh(route.speedMps)}" + if (route.loop) " · 循环" else "",
                    trailing = formatTime(route.savedAtMillis),
                    onClick = { onPick(route) },
                )
            }
        }
        item { Spacer(Modifier.height(24.dp).navigationBarsPadding()) }
    }
}

/** 左滑删除：露出 Stop 色的底和垃圾桶，松手就删。底的圆角跟条目一致。 */
@Composable
private fun SwipeRow(shape: Shape, onRemove: () -> Unit, modifier: Modifier = Modifier, content: @Composable (Shape) -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier.clip(shape),
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.phantom.stop),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "删除",
                    tint = MaterialTheme.phantom.onStop,
                    modifier = Modifier.padding(end = 24.dp),
                )
            }
        },
    ) { content(shape) }
}

@Composable
private fun ListRow(
    shape: Shape,
    polygon: RoundedPolygon,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    trailing: String?,
    onClick: () -> Unit,
) {
    SegmentedItem(shape, onClick = onClick) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ShapeBadge(polygon, icon)
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (trailing != null) {
                Spacer(Modifier.size(8.dp))
                Text(trailing, style = NumberStyles.Small, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** 空状态：一枚大的 ic_dd_pin 放在 Cookie 形状里，加一行说明。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyState(title: String, hint: String) {
    Column(Modifier.fillMaxSize().padding(bottom = 80.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(
            Modifier.size(120.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialShapes.Cookie9Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            DdPin(height = 56.dp, tint = MaterialTheme.colorScheme.outline)
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
    }
}

private fun formatTime(millis: Long): String =
    if (millis <= 0) "" else SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(millis))
