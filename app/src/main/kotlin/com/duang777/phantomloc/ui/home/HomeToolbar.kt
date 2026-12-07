package com.duang777.phantomloc.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.duang777.phantomloc.ui.components.MorphShape
import com.duang777.phantomloc.ui.theme.phantom

/**
 * 底部的悬浮工具栏：定点 / 路线两个切换按钮、输入坐标，带一个主操作 FAB。
 * FAB 空闲时是 Ink 圆角方块和播放图标，运行时 morph 成 Stop 色的 Cookie9Sided 并缓慢旋转。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeToolbar(
    tab: HomeTab,
    onTab: (HomeTab) -> Unit,
    runKind: RunKind,
    canStart: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onCoordinate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val idle = runKind == RunKind.IDLE
    val scheme = MaterialTheme.colorScheme
    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
            toolbarContainerColor = scheme.surface,
            toolbarContentColor = scheme.onSurface,
        ),
        floatingActionButton = { RunFab(running = !idle, canStart = canStart, onStart = onStart, onStop = onStop) },
    ) {
        for (entry in HomeTab.entries) {
            ToggleButton(
                checked = tab == entry,
                onCheckedChange = { onTab(entry) },
                enabled = idle || tab == entry,
                colors = ToggleButtonDefaults.colors(containerColor = Color.Transparent),
            ) { Text(entry.label, maxLines = 1) }
        }
        IconButton(
            onClick = onCoordinate,
            enabled = runKind != RunKind.ROUTE,
            colors = IconButtonDefaults.iconButtonColors(contentColor = scheme.onSurface),
        ) {
            Icon(Icons.Rounded.EditLocationAlt, contentDescription = "输入坐标")
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val FabMorph by lazy { Morph(MaterialShapes.Square, MaterialShapes.Cookie9Sided) }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RunFab(running: Boolean, canStart: Boolean, onStart: () -> Unit, onStop: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val progress by animateFloatAsState(if (running) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "fabMorph")
    var rotation by remember { mutableIntStateOf(0) }
    LaunchedEffect(running) {
        if (!running) {
            rotation = 0
            return@LaunchedEffect
        }
        Animatable(0f).animateTo(360f, infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart)) {
            rotation = value.toInt()
        }
    }
    val container by animateColorAsState(
        when {
            running -> MaterialTheme.phantom.stop
            canStart -> scheme.primary
            else -> scheme.surfaceContainerHighest
        },
        MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "fabContainer",
    )
    val content by animateColorAsState(
        when {
            running -> MaterialTheme.phantom.onStop
            canStart -> scheme.onPrimary
            else -> scheme.onSurfaceVariant
        },
        MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "fabContent",
    )
    val shape = remember(progress, rotation) { MorphShape(FabMorph, progress, rotation) }
    FloatingToolbarDefaults.StandardFloatingActionButton(
        onClick = if (running) onStop else onStart,
        shape = shape,
        containerColor = container,
        contentColor = content,
    ) {
        Crossfade(running, label = "fabIcon") { isRunning ->
            Icon(
                if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (isRunning) "停止" else "开始模拟",
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
