# DD定位

免 Root 的安卓虚拟定位。App 通过系统的「模拟位置信息应用」机制，把你选的坐标或路线推给系统定位服务，其他 App 读到的就是这个位置。

- 支持 Android 8.0 及以上，支持华为 HarmonyOS 4.x 及以下。不依赖 Google 服务（GMS）。
- 地图和搜索用高德，坐标在内部一律是 WGS-84，只在地图和搜索的边界处转换 GCJ-02。
- Kotlin + Jetpack Compose + Material 3，单模块，浅色和深色两套主题。

<p>
  <img src="docs/screenshots/04-home-picked.png" width="23%" />
  <img src="docs/screenshots/07-route-running.png" width="23%" />
  <img src="docs/screenshots/08-hold-running.png" width="23%" />
  <img src="docs/screenshots/23-dark-hold-running.png" width="23%" />
</p>

## 功能

- **定点**：在地图上点一下，或者搜索、粘贴坐标，然后开始模拟。定点时会在 ±0.5 米内加微抖动，看起来更像真实 GPS。
- **路线**：在地图上依次点途经点，画出折线。步行 / 跑步 / 骑行三档速度加自由滑块，可以循环往返、暂停、继续，面板上有进度和剩余时间。
- **悬浮摇杆**：模拟时可以弹出悬浮窗，半透明圆盘加摇杆头，可拖动，可收成小气泡，能切速度、能停止。定点模式下推摇杆就是在走。
- **收藏、历史、路线库**：历史最多保留 50 条，路线可以起名保存。
- **坐标输入**：可选 WGS-84 或 GCJ-02，粘贴「纬度,经度」即可，经纬度写反了会自动纠正。
- **搜索**：高德输入提示，边输入边给候选。
- **首次使用向导**：逐项检查并跳转到对应系统设置，含定位权限、通知权限、悬浮窗、开发者选项、模拟位置应用、忽略电池优化，另有华为 / 小米 / OPPO / vivo 的保活提示。
- **设置**：三档速度、更新间隔（默认 200ms）、精度（默认 5 米）、海拔、模拟时是否自动弹出摇杆。
- **前台服务通知**：显示当前坐标，带「暂停 / 继续」和「停止」按钮。

## 构建

需要 JDK 17 和 Android SDK（compileSdk 37）。Gradle 用仓库自带的 wrapper（9.7.1）。

```bash
./gradlew assembleDebug testDebugUnitTest
```

APK 输出在 `app/build/outputs/apk/debug/app-debug.apk`。发布包用 `./gradlew assembleRelease`，输出在 `app/build/outputs/apk/release/`。两者都用 `keystore/phantomloc.jks` 签名。这个文件不在仓库里；没有它时两个构建都改用 Android 自带的 debug 签名，照样能装，但签名不同，需要按下面的步骤用你自己的 SHA1 申请高德 Key。

发布包约 36 MB（开了 R8 压缩，原生库压缩打包），调试包约 55 MB。大头是高德地图 SDK 的 `arm64-v8a` 和 `armeabi-v7a` 两套原生库。装到手机上建议用发布包。

## 配置高德 Key

地图和搜索需要高德开放平台的 Key。没有 Key 也能运行，只是地图和搜索不可用，首页会有一条可以关掉的提示条「未配置高德 Key，地图和搜索不可用」。

1. 在 [高德开放平台](https://console.amap.com/) 创建应用，添加一个 **Android 平台** 的 Key。
2. 包名填 `com.duang777.phantomloc`。
3. SHA1 填 `BE:EF:1D:D9:2D:39:96:3C:17:C0:CC:B2:E2:3B:69:7A:A4:B0:BB:D5`（作者本机 `keystore/phantomloc.jks` 的指纹）。自己编译的话，用 `./gradlew signingReport` 查你实际签名的 SHA1 填进去。
4. 在项目根目录的 `local.properties` 里加一行：

   ```properties
   AMAP_KEY=你的Key
   ```

5. 重新构建。Key 通过 manifest 占位符注入，不会写进源码。

`local.properties` 不进版本库。

## 安装

**USB 调试**

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

**直接拷贝**：把 APK 发到手机（微信文件传输助手、网盘、数据线都行），在手机上点开安装。第一次装需要允许「安装未知来源应用」。

## 使用前设置

首次打开会先出现隐私说明，同意之后进入「开始之前」清单，逐项点按钮就会跳到对应的系统页面。必需项有三个：位置权限、开发者选项、选为模拟位置信息应用。

<p>
  <img src="docs/screenshots/00-consent.png" width="23%" />
  <img src="docs/screenshots/01-setup-checklist.png" width="23%" />
  <img src="docs/screenshots/02-setup-vendor-tips.png" width="23%" />
</p>

### 打开开发者选项并选择模拟位置应用

不同品牌的入口不一样。「选择模拟位置信息应用」里选 **DD定位** 即可。

| 品牌 | 打开开发者选项 | 选择模拟位置信息应用 |
|---|---|---|
| 小米 / Redmi（HyperOS、MIUI） | 设置 → 我的设备 → 全部参数与信息，连点「OS 版本」或「MIUI 版本」7 次 | 设置 → 更多设置 → 开发者选项 → 选择模拟位置信息应用 |
| OPPO / 一加（ColorOS） | 设置 → 关于本机 → 版本信息，连点「版本号」7 次 | 设置 → 系统设置 → 开发者选项 → 选择模拟位置信息应用 |
| vivo / iQOO（OriginOS、Funtouch OS） | 设置 → 系统管理 → 关于手机 → 版本信息，连点「软件版本号」7 次 | 设置 → 系统管理 → 开发者选项 → 模拟位置信息应用 |
| 华为 / 荣耀（HarmonyOS 4 及以下） | 设置 → 关于手机，连点「版本号」7 次 | 设置 → 系统和更新 → 开发人员选项 → 选择模拟位置信息应用 |

菜单名称会随系统版本有小差异，找不到时在系统设置里搜「开发者选项」或「模拟位置」。连点版本号后需要输入锁屏密码。

### 保活设置

模拟时 App 在后台跑前台服务，国产系统很容易把它杀掉。建议：

- 华为 / 荣耀：设置 → 应用和服务 → 应用启动管理 → DD定位 → 改为「手动管理」，自启动、关联启动、后台运行三个开关全部打开。
- 小米 / Redmi：设置 → 应用设置 → 应用管理 → DD定位，打开「自启动」，省电策略选「无限制」。
- OPPO / 一加 / vivo：在应用详情里打开「允许自启动」「允许后台运行」，电池设置为「不限制」。

## 使用

1. 打开 App，在地图上点一下选位置，底部面板会出现「开始模拟」。
2. 开始后状态栏会出现定位图标，面板变成运行状态，显示坐标、速度、航向和已运行时间。
3. 要走路线，切到「路线」标签，在地图上点出途经点，调好速度，点「开始路线模拟」。
4. 悬浮摇杆里推动圆盘就会改变位置，速度取决于推的幅度和当前速度档。
5. 点「停止」或通知里的「停止」结束。结束时测试定位源会被移除，位置恢复为系统真实定位。

<p>
  <img src="docs/screenshots/05-route-editing.png" width="23%" />
  <img src="docs/screenshots/09-joystick-expanded.png" width="23%" />
  <img src="docs/screenshots/11-library-favorites.png" width="23%" />
  <img src="docs/screenshots/13-library-routes.png" width="23%" />
</p>
<p>
  <img src="docs/screenshots/14-settings.png" width="23%" />
  <img src="docs/screenshots/10-coordinate-dialog.png" width="23%" />
  <img src="docs/screenshots/25-dark-route-editing.png" width="23%" />
  <img src="docs/screenshots/03-home-idle.png" width="23%" />
</p>

## 已知限制

- **可能漂回真实位置。** App 只替换系统的 gps、network、fused 三个定位源。如果某个应用同时用 Wi-Fi 扫描、基站或自己的定位 SDK，它读到的位置可能在模拟位置和真实位置之间跳。开着 Wi-Fi 和移动网络时更容易出现，关掉 Wi-Fi 扫描通常会好一些。
- **能被检测到是模拟位置。** 注入的位置带 `isMock` 标记，系统也会记录当前的模拟位置应用。银行、打卡、游戏等会检查这个标记的应用可以识别出来，本 App 不做任何隐藏或绕过。
- **不支持 HarmonyOS NEXT（鸿蒙 5 及以上，俗称纯血鸿蒙）。** NEXT 的开发者选项里没有「选择模拟位置信息应用」，也没有第三方模拟定位接口。通过卓易通、出境易装进去的 DD定位只在那个安卓容器里运行，鸿蒙原生应用读不到它写的位置。
- **定位必须在 App 存活时才有效。** 被系统杀掉后模拟立即结束。下次打开 App 时会清掉遗留的测试定位源。
- **只在中国大陆做 GCJ-02 转换。** 中国境外地图和输入的坐标原样当作 WGS-84。
- **版本变化。** 各品牌系统更新后，开发者选项的入口位置可能变化，以实际界面为准。

仅供开发调试和隐私保护等合法用途，请遵守当地法律和各应用的服务条款。

## 隐私与合规

- 收藏、历史、路线、设置都只存在手机本地（`filesDir/data/*.json`），App 自身不联网上传任何数据。
- 地图和搜索走高德 SDK。只有在你同意隐私说明之后，才会初始化高德的隐私合规接口并创建地图和搜索对象。
- 没有使用 Google Play Services。

## 代码结构

单模块 `:app`，按包分层，设计和取舍见 [docs/DESIGN.md](docs/DESIGN.md)。

| 包 | 职责 |
|---|---|
| `geo/` | `Wgs84` / `Gcj02` 两个不同类型、坐标转换、距离方位插值、坐标文本解析 |
| `sim/` | `SimState`、纯函数 `SimEngine.step`、`SimController`、前台服务 `MockLocationService`、`MockProviders` |
| `overlay/` | 悬浮摇杆（`WindowManager` + `ComposeView`） |
| `data/` | 收藏、历史、路线、设置的 JSON 存储 |
| `map/` | 高德 `MapView` 的 Compose 封装、标记图标、隐私合规 |
| `search/` | 高德输入提示与 POI 搜索 |
| `setup/` | 首次使用清单的各项检查与跳转 |
| `ui/` | 主题、首页、收藏与历史、设置、首次使用向导 |

单元测试覆盖坐标转换（参考点对加往返误差小于 0.5 米）、地理计算、坐标解析、`SimEngine`（插值、循环、到终点停住、暂停、摇杆位移）、`SimController` 和历史、JSON 存储。运行 `./gradlew testDebugUnitTest`。

## 参考

悬浮摇杆和定位注入的思路参考了 MIT 协议的 locationjoystick 和 gps-locator。没有复制 GPL 项目 GoGoGo 的代码。
