package com.duang777.phantomloc.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.map.AmapView
import com.duang777.phantomloc.overlay.JoystickOverlay
import com.duang777.phantomloc.setup.SetupChecks
import com.duang777.phantomloc.sim.SimController
import com.duang777.phantomloc.sim.SimMode
import com.duang777.phantomloc.sim.SimState
import com.duang777.phantomloc.ui.components.FloatingSurface
import com.duang777.phantomloc.ui.components.MapFab
import com.duang777.phantomloc.ui.components.SoftIconButton
import com.duang777.phantomloc.ui.components.clickableNoRipple
import com.duang777.phantomloc.ui.theme.phantom
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class RunKind { IDLE, HOLD, ROUTE }

private fun kindOf(state: SimState): RunKind = when ((state as? SimState.Running)?.mode) {
    null -> RunKind.IDLE
    is SimMode.Hold -> RunKind.HOLD
    is SimMode.Route -> RunKind.ROUTE
}

@Composable
fun HomeScreen(
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSetup: () -> Unit,
    vm: HomeViewModel = viewModel(),
) {
    val context = LocalContext.current
    val ui by vm.ui.collectAsState()
    val flags by PhantomApp.graph.flags.flow.collectAsState()
    val simState = SimController.state.collectAsState()
    val runKind by remember { SimController.state.map(::kindOf).distinctUntilChanged() }.collectAsState(kindOf(SimController.state.value))
    val failure by SimController.failure.collectAsState()
    val overlayShowing by JoystickOverlay.showing.collectAsState()

    var panelHeightPx by remember { mutableIntStateOf(0) }
    var showCoordinateDialog by remember { mutableStateOf(false) }
    val snackbars = remember { SnackbarHostState() }
    val missing = rememberMissingSteps()

    LaunchedEffect(runKind) { if (runKind == RunKind.IDLE) vm.clearHeld() }

    // 一次性事件（提示、引导去设置）
    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                is HomeEvent.Message -> {
                    snackbars.currentSnackbarData?.dismiss()
                    snackbars.showSnackbar(event.text, duration = SnackbarDuration.Short)
                }
                is HomeEvent.NeedSetup -> {
                    snackbars.currentSnackbarData?.dismiss()
                    val result = snackbars.showSnackbar(event.text, actionLabel = "去设置", duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) onOpenSetup()
                }
            }
        }
    }
    // 服务启动失败（例如没选为模拟位置应用）
    LaunchedEffect(failure) {
        val f = failure ?: return@LaunchedEffect
        snackbars.currentSnackbarData?.dismiss()
        val result = snackbars.showSnackbar(f.message, actionLabel = "去设置", duration = SnackbarDuration.Long)
        SimController.clearFailure()
        if (result == SnackbarResult.ActionPerformed) onOpenSetup()
    }

    val panelHeight = with(LocalDensity.current) { panelHeightPx.toDp() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AmapView(
            modifier = Modifier.fillMaxSize(),
            initialCenter = vm.initialCenter,
            picked = when (runKind) {
                RunKind.IDLE -> ui.picked?.position
                RunKind.HOLD -> ui.picked?.position?.takeIf { it != ui.heldAt }
                RunKind.ROUTE -> null
            },
            route = if (runKind == RunKind.ROUTE) {
                ((simState.value as? SimState.Running)?.mode as? SimMode.Route)?.plan?.points.orEmpty()
            } else if (ui.tab == HomeTab.ROUTE) ui.routePoints else emptyList(),
            simulated = { (simState.value as? SimState.Running)?.position },
            camera = ui.camera,
            logoBottomMarginPx = panelHeightPx + with(LocalDensity.current) { 32.dp.roundToPx() },
            onTap = vm::onMapTap,
        )

        StatusBarScrim()

        // 顶部：搜索胶囊 + 设置，下面是提示条和联想列表
        Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SearchPill(
                    query = ui.query,
                    onQueryChange = vm::onQueryChange,
                    onSubmit = vm::submitQuery,
                    onClear = vm::clearQuery,
                    onOpenLibrary = onOpenLibrary,
                    modifier = Modifier.weight(1f),
                )
                MapFab(Icons.Rounded.Settings, "设置", onClick = onOpenSettings, size = 56.dp)
            }
            Spacer(Modifier.height(10.dp))
            if (ui.query.isNotBlank()) {
                SuggestionsCard(ui.suggestions, ui.searchStatus, onPick = vm::pick)
            } else {
                if (!HomeViewModel.hasAmapKey && !flags.keyBannerDismissed) {
                    NoticeBanner(
                        text = "未配置高德 Key，地图和搜索不可用",
                        onDismiss = { PhantomApp.graph.flags.update { it.copy(keyBannerDismissed = true) } },
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (missing.isNotEmpty() && runKind == RunKind.IDLE) {
                    SetupHint(count = missing.size, onClick = onOpenSetup)
                }
            }
        }

        // 右侧悬浮按钮
        Column(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = panelHeight + 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (runKind != RunKind.IDLE) {
                MapFab(
                    Icons.Rounded.Gamepad,
                    "摇杆",
                    container = if (overlayShowing) MaterialTheme.colorScheme.primary else MaterialTheme.phantom.floating,
                    tint = if (overlayShowing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    onClick = {
                        if (JoystickOverlay.canShow(context)) JoystickOverlay.toggle(context) else vm.requestOverlayPermission()
                    },
                )
            }
            if (runKind != RunKind.ROUTE) {
                MapFab(Icons.Rounded.EditLocationAlt, "输入坐标", onClick = { showCoordinateDialog = true })
            }
            MapFab(Icons.Rounded.MyLocation, "回到位置", onClick = {
                val target = (simState.value as? SimState.Running)?.position ?: ui.picked?.position ?: vm.initialCenter
                vm.centerOn(target)
            })
        }

        // 底部面板
        BottomPanel(
            vm = vm,
            ui = ui,
            runKind = runKind,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .onSizeChanged { panelHeightPx = it.height },
        )

        SnackbarHost(
            hostState = snackbars,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = panelHeight + 28.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                actionColor = MaterialTheme.colorScheme.inversePrimary,
            )
        }
    }

    if (showCoordinateDialog) {
        CoordinateDialog(
            onDismiss = { showCoordinateDialog = false },
            onConfirm = { position ->
                showCoordinateDialog = false
                vm.pickPosition(position)
            },
        )
    }
}

/** 回到前台时重新检查必需项，用来决定要不要显示「设置未完成」。 */
@Composable
private fun rememberMissingSteps(): List<com.duang777.phantomloc.setup.SetupStep> {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var missing by remember { mutableStateOf(SetupChecks.missingRequired(context)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) missing = SetupChecks.missingRequired(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return missing
}

@Composable
private fun NoticeBanner(text: String, onDismiss: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.phantom.warningContainer,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.phantom.onWarningContainer, modifier = Modifier.height(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, color = MaterialTheme.phantom.onWarningContainer, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            SoftIconButton(Icons.Rounded.Close, "关闭提示", onClick = onDismiss, tint = MaterialTheme.phantom.onWarningContainer, size = 36.dp)
        }
    }
}

@Composable
private fun SetupHint(count: Int, onClick: () -> Unit) {
    FloatingSurface(shape = CircleShape, elevation = 6.dp, modifier = Modifier.clickableNoRipple(onClick)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.height(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("还有 $count 项必需设置没完成，点此处理", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** 让状态栏图标压在地图文字上时仍然看得清。 */
@Composable
private fun StatusBarScrim() {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val base = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .fillMaxWidth()
            .height(top + 20.dp)
            .background(
                Brush.verticalGradient(
                    0f to base.copy(alpha = 0.97f),
                    0.65f to base.copy(alpha = 0.9f),
                    1f to base.copy(alpha = 0f),
                ),
            ),
    )
}
