package com.duang777.phantomloc.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import com.duang777.phantomloc.ui.components.BrandBlock
import com.duang777.phantomloc.ui.components.InkButton
import com.duang777.phantomloc.ui.components.ShapeBadge

/** 首次启动的隐私同意页。同意之后才会去通知高德 SDK，并允许创建地图和搜索对象。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConsentScreen(onAgree: () -> Unit, onDecline: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(40.dp))
                BrandBlock(72.dp)
                Spacer(Modifier.height(20.dp))
                Text("DD定位", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "免 Root 的虚拟定位，支持华为和各品牌安卓",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(28.dp))

                Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text("使用前请先了解", style = MaterialTheme.typography.titleMedium)
                        Point(MaterialShapes.Cookie9Sided, Icons.Rounded.Lock, "位置只留在本机", "收藏、历史、路线都存在手机本地，DD定位自身不上传任何坐标。")
                        Point(MaterialShapes.Clover4Leaf, Icons.Rounded.Map, "地图与搜索来自高德", "点击同意后才会初始化高德地图和搜索 SDK，它们会按高德开放平台的隐私政策处理地图请求和设备信息。")
                        Point(MaterialShapes.Gem, Icons.Rounded.Shield, "合法使用", "仅用于开发调试、隐私保护等正当用途，请遵守当地法律和各应用的服务条款。")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                InkButton("同意并继续", onClick = onAgree, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = onDecline) { Text("不同意，退出", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun Point(polygon: RoundedPolygon, icon: ImageVector, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        ShapeBadge(polygon, icon, size = 44.dp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
