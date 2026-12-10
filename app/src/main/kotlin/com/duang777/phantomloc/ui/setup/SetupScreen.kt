package com.duang777.phantomloc.ui.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.duang777.phantomloc.setup.SetupChecks
import com.duang777.phantomloc.setup.SetupStep
import com.duang777.phantomloc.setup.StepStatus
import com.duang777.phantomloc.ui.components.BrandBlock
import com.duang777.phantomloc.ui.components.InkButton
import com.duang777.phantomloc.ui.components.ScreenScaffold
import com.duang777.phantomloc.ui.components.SegmentedGroup
import com.duang777.phantomloc.ui.components.SegmentedItem
import com.duang777.phantomloc.ui.components.ShapeBadge
import com.duang777.phantomloc.ui.components.TonalButton
import com.duang777.phantomloc.ui.theme.NumberStyles
import com.duang777.phantomloc.ui.theme.phantom

private fun SetupStep.icon(): ImageVector = when (this) {
    SetupStep.LOCATION -> Icons.Rounded.MyLocation
    SetupStep.NOTIFICATION -> Icons.Rounded.Notifications
    SetupStep.OVERLAY -> Icons.Rounded.Layers
    SetupStep.DEVELOPER_OPTIONS -> Icons.Rounded.Code
    SetupStep.MOCK_APP -> Icons.Rounded.PinDrop
    SetupStep.BATTERY -> Icons.Rounded.BatteryChargingFull
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun SetupStep.polygon(): RoundedPolygon = when (this) {
    SetupStep.LOCATION -> MaterialShapes.Cookie9Sided
    SetupStep.NOTIFICATION -> MaterialShapes.Clover4Leaf
    SetupStep.OVERLAY -> MaterialShapes.Gem
    SetupStep.DEVELOPER_OPTIONS -> MaterialShapes.Sunny
    SetupStep.MOCK_APP -> MaterialShapes.Cookie6Sided
    SetupStep.BATTERY -> MaterialShapes.Pentagon
}

/** 就绪清单。每一项自己检测、自己给出修复入口，回到前台时重新检测。 */
@Composable
fun SetupScreen(firstRun: Boolean, onBack: (() -> Unit)?, onDone: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val statuses = remember(refresh) { SetupChecks.all(context) }
    // 运行时权限被拒过一次后，再点就直接去应用详情页。
    var deniedOnce by remember { mutableStateOf(emptySet<SetupStep>()) }

    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh++
        if (!SetupChecks.hasLocationPermission(context)) deniedOnce = deniedOnce + SetupStep.LOCATION
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh++
        if (!granted) deniedOnce = deniedOnce + SetupStep.NOTIFICATION
    }

    fun fix(step: SetupStep) {
        when {
            step == SetupStep.LOCATION && step !in deniedOnce -> locationLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            )
            step == SetupStep.NOTIFICATION && step !in deniedOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> SetupChecks.open(context, step)
        }
    }

    val applicable = SetupStep.entries.filter { statuses[it] != StepStatus.NOT_NEEDED }
    val doneCount = applicable.count { statuses[it] == StepStatus.DONE }
    val requiredDone = applicable.filter { it.required }.all { statuses[it] == StepStatus.DONE }

    ScreenScaffold(
        title = null,
        onBack = onBack,
        bottomBar = {
            if (firstRun) {
                InkButton(
                    text = if (requiredDone) "开始使用" else "先进入，稍后再设置",
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .then(if (firstRun) Modifier else Modifier.navigationBarsPadding()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            ProgressHeader(title = if (firstRun) "开始之前" else "就绪清单", done = doneCount, total = applicable.size, requiredDone = requiredDone)
            SegmentedGroup {
                for (step in applicable) {
                    row { shape -> StepRow(step = step, status = statuses.getValue(step), shape = shape, onFix = { fix(step) }) }
                }
            }
            VendorTipCard()
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ProgressHeader(title: String, done: Int, total: Int, requiredDone: Boolean) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandBlock(72.dp)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (requiredDone) "必需项都好了" else "还有必需项没完成",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LinearWavyProgressIndicator(
                progress = { if (total == 0) 1f else done / total.toFloat() },
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            Spacer(Modifier.width(16.dp))
            Text("$done / $total", style = NumberStyles.Value)
        }
    }
}

@Composable
private fun StepRow(step: SetupStep, status: StepStatus, shape: androidx.compose.ui.graphics.Shape, onFix: () -> Unit) {
    val done = status == StepStatus.DONE
    SegmentedItem(shape) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            ShapeBadge(step.polygon(), step.icon())
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(step.title, style = MaterialTheme.typography.titleSmall)
                    if (step.required) {
                        Spacer(Modifier.width(8.dp))
                        RequiredTag()
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(step.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            if (done) {
                Box(
                    Modifier.size(32.dp).background(MaterialTheme.phantom.stage, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "已完成", tint = MaterialTheme.phantom.volt, modifier = Modifier.size(20.dp))
                }
            } else {
                TonalButton(text = actionLabel(step), onClick = onFix, modifier = Modifier.height(40.dp))
            }
        }
    }
}

/** 「必需」用小号描边标签，不用色块。 */
@Composable
private fun RequiredTag() {
    Text(
        "必需",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), CircleShape)
            .padding(horizontal = 8.dp, vertical = 1.dp),
    )
}

private fun actionLabel(step: SetupStep): String = when (step) {
    SetupStep.LOCATION, SetupStep.NOTIFICATION -> "授权"
    SetupStep.OVERLAY, SetupStep.DEVELOPER_OPTIONS -> "去开启"
    SetupStep.MOCK_APP -> "去选择"
    SetupStep.BATTERY -> "去设置"
}

/** 厂商保活提示：默认折叠，点开才展开。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VendorTipCard() {
    var open by remember { mutableStateOf(false) }
    val arrow by animateFloatAsState(if (open) 180f else 0f, label = "arrow")
    Surface(
        onClick = { open = !open },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShapeBadge(MaterialShapes.Cookie12Sided, Icons.Rounded.TipsAndUpdates)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("保活提示", style = MaterialTheme.typography.titleSmall)
                    Text("华为 / 小米 / OPPO / vivo，以及纯血鸿蒙说明", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.ExpandMore, contentDescription = if (open) "收起" else "展开", modifier = Modifier.rotate(arrow))
            }
            AnimatedVisibility(open) {
                Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TipLine("纯血鸿蒙（HarmonyOS 5 及以上）", "开发者选项里没有「选择模拟位置信息应用」，系统不开放虚拟定位，DD定位在这类手机上无法使用。通过卓易通、出境易安装也不行。")
                    TipLine("华为 / 荣耀（HarmonyOS 4 及以下）", "设置 → 应用和服务 → 应用启动管理 → DD定位 → 关闭自动管理，改为「手动管理」，三个开关（自启动、关联启动、后台活动）全部打开。")
                    TipLine("小米 / Redmi（HyperOS、MIUI）", "设置 → 应用设置 → 应用管理 → DD定位：「自启动」打开，省电策略选「无限制」。")
                    TipLine("OPPO / vivo / 一加", "应用详情里打开「允许自启动」「允许后台运行」，电池设置为「不限制」。")
                }
            }
        }
    }
}

@Composable
private fun TipLine(title: String, body: String) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
