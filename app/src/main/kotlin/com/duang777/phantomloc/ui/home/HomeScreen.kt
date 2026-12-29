package com.duang777.phantomloc.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.map.AmapView
import com.duang777.phantomloc.setup.SetupChecks
import com.duang777.phantomloc.sim.SimController
import com.duang777.phantomloc.sim.SimMode
import com.duang777.phantomloc.sim.SimState
import com.duang777.phantomloc.ui.components.FloatingSurface
import com.duang777.phantomloc.ui.components.SoftIconButton

enum class RunKind { IDLE, HOLD, ROUTE }

private fun kindOf(state: SimState): RunKind = when ((state as? SimState.Running)?.mode) {
    null -> RunKind.IDLE
    is SimMode.Hold -> RunKind.HOLD
    is SimMode.Route -> RunKind.ROUTE
}

@Composable
fun HomeScreen(
    visible: Boolean,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSetup: () -> Unit,
    vm: HomeViewModel = viewModel(),
) {
    val ui by vm.ui.collectAsState()
    val flags by PhantomApp.graph.flags.flow.collectAsState()
    val simState = SimController.state.collectAsState()
    val runKind by remember { androidx.compose.runtime.derivedStateOf { kindOf(simState.value) } }
    val failure by SimController.failure.collectAsState()

    var stackHeightPx by remember { mutableIntStateOf(0) }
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
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, visible, runKind) {
        if (visible && runKind == RunKind.IDLE) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                try {
                    vm.onHomeVisible()
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    vm.cancelLocation()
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

    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val stackHeight = with(density) { stackHeightPx.toDp() }
    val canStart = when (ui.tab) {
        HomeTab.POINT -> ui.picked != null
        HomeTab.ROUTE -> ui.routePoints.size >= 2
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AmapView(
            modifier = Modifier.fillMaxSize(),
            initialCenter = vm.initialCenter,
            realPosition = ui.realPosition,
            onMapGesture = vm::userMovedMap,
            picked = when (runKind) {
                RunKind.IDLE -> ui.picked?.position?.takeIf { ui.tab == HomeTab.POINT }
                RunKind.HOLD -> ui.picked?.position?.takeIf { it != ui.heldAt }
                RunKind.ROUTE -> null
            },
            route = if (runKind == RunKind.ROUTE) {
                ((simState.value as? SimState.Running)?.mode as? SimMode.Route)?.plan?.points.orEmpty()
            } else if (ui.tab == HomeTab.ROUTE) ui.routePoints else emptyList(),
            traveled = {
                ((simState.value as? SimState.Running)?.mode as? SimMode.Route)
                    ?.let { traveledPoints(it.plan, it.traveledMeters) }
                    .orEmpty()
            },
            simulated = { (simState.value as? SimState.Running)?.position },
            camera = ui.camera,
            logoBottomMarginPx = stackHeightPx + with(density) { 8.dp.roundToPx() },
            onTap = { focusManager.clearFocus(); vm.onMapTap(it) },
        )

        StatusBarScrim()

        Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            SearchPill(
                query = ui.query,
                onQueryChange = vm::onQueryChange,
                onSubmit = vm::submitQuery,
                onClear = vm::clearQuery,
                onOpenLibrary = onOpenLibrary,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            if (ui.query.isNotBlank()) {
                SuggestionsCard(ui.suggestions, ui.searchStatus, onPick = { focusManager.clearFocus(); vm.pick(it) })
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

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { stackHeightPx = it.height }
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ContextCard(vm = vm, ui = ui, runKind = runKind)
            HomeToolbar(
                tab = when (runKind) {
                    RunKind.HOLD -> HomeTab.POINT
                    RunKind.ROUTE -> HomeTab.ROUTE
                    RunKind.IDLE -> ui.tab
                },
                onTab = vm::selectTab,
                runKind = runKind,
                canStart = canStart,
                onStart = if (ui.tab == HomeTab.POINT) vm::startHold else vm::startRoute,
                onStop = SimController::stop,
                onCoordinate = { showCoordinateDialog = true },
            )
        }

        Column(
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = stackHeight + 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (runKind != RunKind.IDLE) {
                LocationButton("回到模拟位置", Color(0xFFDE3737)) {
                    (simState.value as? SimState.Running)?.let { vm.centerOn(it.position) }
                }
            }
            val label = when {
                ui.locating -> "正在获取真实位置"
                runKind != RunKind.IDLE -> "查看上次真实位置"
                else -> "定位到当前位置"
            }
            LocationButton(label, Color(0xFF1976D2), ui.locating) {
                focusManager.clearFocus()
                if (ui.query.isNotEmpty()) vm.clearQuery()
                vm.locate()
            }
        }

        SnackbarHost(
            hostState = snackbars,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = stackHeight + 12.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = MaterialTheme.shapes.medium,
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

@Composable
private fun LocationButton(label: String, tint: Color, busy: Boolean = false, onClick: () -> Unit) {
    FloatingSurface(Modifier.size(56.dp), shape = CircleShape) {
        Box(Modifier.fillMaxSize().clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            if (busy) CircularProgressIndicator(Modifier.size(38.dp), color = tint, strokeWidth = 2.dp)
            Icon(Icons.Rounded.MyLocation, contentDescription = label, tint = tint)
        }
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
    FloatingSurface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, elevation = 4.dp) {
        Row(Modifier.padding(start = 16.dp, top = 2.dp, bottom = 2.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            SoftIconButton(Icons.Rounded.Close, "关闭提示", onClick = onDismiss)
        }
    }
}

@Composable
private fun SetupHint(count: Int, onClick: () -> Unit) {
    FloatingSurface(shape = CircleShape, elevation = 4.dp, modifier = Modifier.clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.height(18.dp))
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
