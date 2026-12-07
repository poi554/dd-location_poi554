package com.duang777.phantomloc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.duang777.phantomloc.R
import com.duang777.phantomloc.ui.theme.phantom

/** 定位针里镂空 DD 的品牌标识，宽高比 20:26。 */
@Composable
fun DdPin(height: Dp, modifier: Modifier = Modifier, tint: Color = MaterialTheme.phantom.onInk) {
    Icon(
        painterResource(R.drawable.ic_dd_pin),
        contentDescription = null,
        tint = tint,
        modifier = modifier.height(height).size(width = height * 20f / 26f, height = height),
    )
}

/** Ink 底、中心是 ic_dd_pin 的品牌块。 */
@Composable
fun BrandBlock(size: Dp, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(size * 0.3f)) {
    Box(
        modifier.size(size).background(MaterialTheme.phantom.ink, shape),
        contentAlignment = Alignment.Center,
    ) {
        DdPin(height = size * 0.5f)
    }
}

@Composable
fun BrandDot(size: Dp, modifier: Modifier = Modifier) = BrandBlock(size, modifier, CircleShape)
