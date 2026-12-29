package com.duang777.phantomloc.ui.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.duang777.phantomloc.ui.theme.phantom
import kotlin.math.roundToInt

/** 水平拖动只控制展开量。完全展开且松手后，才接受独立的删除点击。 */
@Composable
internal fun SwipeRow(
    shape: Shape,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val width = 76.dp
    val widthPx = with(LocalDensity.current) { width.toPx() }
    var drag by remember { mutableFloatStateOf(Float.NaN) }
    val dragging = !drag.isNaN()
    val reveal by animateFloatAsState(
        targetValue = if (dragging) drag else if (expanded) 1f else 0f,
        animationSpec = if (dragging) snap() else tween(160),
        label = "deleteReveal",
    )
    val state = rememberDraggableState { delta ->
        val start = if (drag.isNaN()) reveal else drag
        drag = (start - delta / widthPx).coerceIn(0f, 1f)
    }
    Box(
        modifier.fillMaxWidth().clip(shape).draggable(
            state = state,
            orientation = Orientation.Horizontal,
            onDragStarted = {
                drag = reveal
                onExpandedChange(false)
            },
            onDragStopped = {
                onExpandedChange(drag >= 0.5f)
                drag = Float.NaN
            },
        ),
    ) {
        if (reveal > 0f) {
            Box(Modifier.matchParentSize().background(MaterialTheme.phantom.stop), contentAlignment = Alignment.CenterEnd) {
                val canDelete = expanded && !dragging && reveal == 1f
                Column(
                    modifier = Modifier.width(width).fillMaxHeight()
                        .clickable(enabled = canDelete, role = Role.Button, onClick = onDelete),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.phantom.onStop)
                    Text("删除", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.phantom.onStop)
                }
            }
        }
        Box(Modifier.offset { IntOffset((-widthPx * reveal).roundToInt(), 0) }) {
            content()
        }
    }
}
