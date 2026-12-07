# 幻影定位 (PhantomLoc) 设计

目标：一个好看、免 Root 的安卓虚拟定位 App。支持安卓 8+ 和华为 HarmonyOS 4.x 及以下（不依赖 GMS）。HarmonyOS NEXT 没有三方模拟定位接口，不在范围内。

## 原理

用户在「开发者选项 → 选择模拟位置信息应用」里选中本 App。前台服务通过 `LocationManager.addTestProvider` 注册 `gps`、`network`，以及 API 31+ 上的 `fused` 测试定位源，按 5Hz 用 `setTestProviderLocation` 推送位置。

## 坐标系

高德地图（显示、点选、搜索）用 GCJ-02，系统定位用 WGS-84。两种坐标是不同的类型，不能混用：

```kotlin
data class Wgs84(val lat: Double, val lng: Double)   // 注入系统、存储、计算都用它
data class Gcj02(val lat: Double, val lng: Double)   // 只在地图/搜索边界出现
fun Gcj02.toWgs84(): Wgs84   // 迭代反解，误差 < 0.5m
fun Wgs84.toGcj02(): Gcj02   // 中国境外原样返回
```

规则：GCJ-02 只出现在 `map/` 和 `search/` 边界，进来的数据立刻转成 WGS-84。存储和模拟引擎只认 `Wgs84`。

## 模拟状态（单一状态机）

```kotlin
sealed interface SimState {
    data object Idle : SimState
    data class Running(
        val position: Wgs84,
        val bearing: Float,        // 度
        val speedMps: Float,       // 当前速度，静止为 0
        val mode: SimMode,
    ) : SimState
}

sealed interface SimMode {
    data object Hold : SimMode                 // 定点；摇杆输入会移动 position
    data class Route(
        val plan: RoutePlan,
        val traveledMeters: Double,
        val paused: Boolean,
    ) : SimMode
}

data class RoutePlan(val points: List<Wgs84>, val speedMps: Float, val loop: Boolean)
data class JoystickInput(val angleDeg: Float, val magnitude: Float) // magnitude 0..1
enum class SpeedMode(val mps: Float) { WALK(1.4f), RUN(3.5f), BIKE(6.0f) }
```

`SimEngine.step(state, input, dtSec): SimState` 是纯函数，负责全部移动逻辑：摇杆位移、沿路线插值、循环、到终点停住。单元测试只测它。

`SimController`（进程内单例）持有 `StateFlow<SimState>` 和摇杆输入，对外提供 `startHold(p)`、`startRoute(plan)`、`teleport(p)`、`pauseRoute()`、`stop()`。UI、悬浮窗、服务都只通过它交互。

## 模块（单 app 模块，按包分）

| 包 | 职责 |
|---|---|
| `geo/` | `Wgs84`/`Gcj02`、坐标转换、距离/方位/插值（纯 Kotlin，有单测） |
| `sim/` | `SimState`、`SimEngine`（纯）、`SimController`、`MockLocationService`（前台服务 + tick 循环）、`MockProviders`（注册/推送/移除测试源） |
| `overlay/` | 悬浮摇杆：`WindowManager` + `ComposeView`，自带 Lifecycle/SavedState owner；可拖动，切速度，停止 |
| `data/` | `Place`、`SavedRoute`；收藏、历史（上限 50）、路线，用 kotlinx.serialization 存 JSON 到 filesDir，暴露 `StateFlow` |
| `map/` | 高德 `MapView` 的 Compose 封装，以及标记、折线、点击回调（输出 `Gcj02`，边界处转换） |
| `search/` | 高德 `Inputtips` / `PoiSearch`，结果转成 `Place`（WGS-84） |
| `setup/` | 就绪检查：定位权限、通知权限、悬浮窗、是否被选为模拟位置应用（AppOps `android:mock_location`）、电池优化、开发者选项 |
| `ui/` | 主题、首页（地图 + 底部面板：定点/路线）、收藏与历史、设置、首次使用向导 |

## 配置

- 包名 `com.duang777.phantomloc`，debug 和 release 都用 `keystore/phantomloc.jks` 签名（SHA1 固定，高德 Key 依赖它）。
- 高德 Key 写在 `local.properties` 的 `AMAP_KEY=`，通过 manifestPlaceholders 注入。没有 Key 时 App 照常运行，并显示提示条。
- 合规：创建地图和搜索之前，先调用 `MapsInitializer.updatePrivacyShow/updatePrivacyAgree` 和 `ServiceSettings.updatePrivacyShow/updatePrivacyAgree`，由首次启动同意页触发。
