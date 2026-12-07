package com.duang777.phantomloc.ui.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.duang777.phantomloc.setup.SetupChecks
import com.duang777.phantomloc.setup.SetupStep
import com.duang777.phantomloc.setup.StepStatus
import com.duang777.phantomloc.ui.components.PillButton
import com.duang777.phantomloc.ui.components.ScreenScaffold
import com.duang777.phantomloc.ui.components.TonalPill
import com.duang777.phantomloc.ui.theme.phantom

private fun SetupStep.icon(): ImageVector = when (this) {
    SetupStep.LOCATION -> Icons.Rounded.MyLocation
    SetupStep.NOTIFICATION -> Icons.Rounded.Notifications
    SetupStep.OVERLAY -> Icons.Rounded.Layers
    SetupStep.DEVELOPER_OPTIONS -> Icons.Rounded.Code
    SetupStep.MOCK_APP -> Icons.Rounded.PinDrop
    SetupStep.BATTERY -> Icons.Rounded.BatteryChargingFull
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
        title = if (firstRun) "开始之前" else "就绪清单",
        onBack = onBack,
        bottomBar = {
            if (firstRun) {
                PillButton(
                    text = if (requiredDone) "开始使用" else "先进入，稍后再设置",
                    onClick = onDone,
                    container = if (requiredDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    content = if (requiredDone) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProgressHeader(done = doneCount, total = applicable.size, requiredDone = requiredDone)
            for (step in applicable) {
                StepCard(step = step, status = statuses.getValue(step), onFix = { fix(step) })
            }
            VendorTipCard()
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ProgressHeader(done: Int, total: Int, requiredDone: Boolean) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (requiredDone) "必需项都好了" else "还有必需项没完成", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("$done / $total", style = MaterialTheme.typography.titleMedium, color = if (requiredDone) MaterialTheme.phantom.running else MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { if (total == 0) 1f else done / total.toFloat() },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = if (requiredDone) MaterialTheme.phantom.running else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "带「必需」标记的几项决定能不能模拟成功，其余建议开启，体验更稳。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StepCard(step: SetupStep, status: StepStatus, onFix: () -> Unit) {
    val done = status == StepStatus.DONE
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (done) MaterialTheme.phantom.runningContainer else MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (done) Icons.Rounded.Check else step.icon(),
                    contentDescription = null,
                    tint = if (done) MaterialTheme.phantom.onRunningContainer else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(step.title, style = MaterialTheme.typography.titleSmall)
                    if (step.required) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "必需",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(step.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!done) {
                    Spacer(Modifier.height(10.dp))
                    TonalPill(
                        text = actionLabel(step),
                        onClick = onFix,
                        container = MaterialTheme.colorScheme.primary,
                        content = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
            if (done) {
                Text("已完成", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.phantom.onRunningContainer, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

private fun actionLabel(step: SetupStep): String = when (step) {
    SetupStep.LOCATION, SetupStep.NOTIFICATION -> "授权"
    SetupStep.OVERLAY -> "去开启悬浮窗"
    SetupStep.DEVELOPER_OPTIONS -> "去开启"
    SetupStep.MOCK_APP -> "去选择"
    SetupStep.BATTERY -> "去设置"
}

@Composable
private fun VendorTipCard() {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.phantom.warningContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.TipsAndUpdates, null, tint = MaterialTheme.phantom.onWarningContainer, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("华为 / 小米 / OPPO / vivo 保活提示", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.phantom.onWarningContainer)
            }
            val color = MaterialTheme.phantom.onWarningContainer
            TipLine("华为 / 荣耀（HarmonyOS 4 及以下）", "设置 → 应用和服务 → 应用启动管理 → DD定位 → 关闭自动管理，改为「手动管理」，三个开关（自启动、关联启动、后台活动）全部打开。", color)
            TipLine("小米 / Redmi（HyperOS、MIUI）", "设置 → 应用设置 → 应用管理 → DD定位：「自启动」打开，省电策略选「无限制」。", color)
            TipLine("OPPO / vivo / 一加", "应用详情里打开「允许自启动」「允许后台运行」，电池设置为「不限制」。", color)
        }
    }
}

@Composable
private fun TipLine(title: String, body: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge, color = color)
        Text(body, style = MaterialTheme.typography.bodySmall, color = color.copy(alpha = 0.9f))
    }
}
