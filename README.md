# DD定位

DD定位是一款免 Root 的 Android 模拟定位工具。可以在地图上选点、输入坐标，或沿自定义路线移动，用于调试应用的定位功能。它使用 Android 的「模拟位置信息应用」机制，不依赖 Google Play 服务。

本仓库基于 [Duang777/dd-location](https://github.com/Duang777/dd-location) 继续开发。当前源码版本为 **1.0.3**（versionCode 4），新增设备定位与模拟位置分开显示、收藏命名和左滑删除保护。

<p>
  <img alt="地图选点" src="docs/screenshots/04-home-picked.png" width="23%" />
  <img alt="路线模拟" src="docs/screenshots/07-route-running.png" width="23%" />
  <img alt="定点模拟" src="docs/screenshots/08-hold-running.png" width="23%" />
  <img alt="深色定点模拟" src="docs/screenshots/23-dark-hold-running.png" width="23%" />
</p>

*截图沿用上游版本。新版的红蓝定位按钮、收藏编辑和左滑操作见下文。*

## 本分支的变化

### 1.0.3 · 左滑后点按删除

在「收藏」「历史」「路线」列表中，左滑只展开「删除」按钮，滑到底也不会删除。点按钮才删除对应条目。右滑或点正文可收起按钮，同一列表一次只展开一行。首页的实心星标仍可直接取消收藏。

### 1.0.2 · 收藏命名与改名

首页选点后，点空心星标输入地点名称。搜索结果会预填名称，可以修改。名称不能全为空格，点「取消」不会保存。收藏列表以名称为标题，下方显示地址或坐标。点铅笔可改名，也可为旧版的「未命名地点」补名。点整行可回到地图上的原位置。

### 1.0.1 · 分开查看设备位置和模拟位置

- **蓝点**表示最近一次有效的非模拟读数。已授权且未模拟时，首次进入首页会请求系统位置。点蓝色按钮可重新定位并居中。等待时如果已拖动地图或选点，定位完成后会保留当前视角。
- **红点**表示模拟位置。模拟期间点红色按钮可回到模拟点，蓝色按钮只能查看上次设备位置。停止模拟后再点蓝色按钮即可刷新。
- 如果定位失败，提示会说明地图显示的是上次定位、历史位置还是默认地图。地图中心不一定是设备当前位置。

## 快速使用

首次打开时，阅读并同意隐私说明后进入「开始之前」清单。按提示授予定位权限，开启开发者选项，选择 DD定位 作为模拟位置信息应用。

<p>
  <img alt="隐私说明" src="docs/screenshots/00-consent.png" width="23%" />
  <img alt="首次设置" src="docs/screenshots/01-setup-checklist.png" width="23%" />
  <img alt="厂商设置提示" src="docs/screenshots/02-setup-vendor-tips.png" width="23%" />
</p>

通知与电池优化选项按需开启。只有需要在其他应用上方使用摇杆时才需要悬浮窗权限。

1. **定点**　点地图、搜索地点或选择「输入坐标」，再点「开始模拟」。坐标支持 WGS-84 和 GCJ-02，按「纬度,经度」输入。仅当第一项绝对值大于 90 且第二项绝对值不超过 90 时，程序才会自动交换顺序。
2. **路线**　进入「路线」，依次选择至少两个点。可选步行、跑步、骑行或用滑块调速，支持循环、暂停、继续和命名保存。运行面板显示进度和剩余时间。
3. **摇杆**　定点模拟时，推杆的方向和幅度控制移动方向与速度。摇杆可以拖动、收成小球、切换速度档或停止模拟。路线模式按设定路线移动。
4. **结束**　点面板或前台通知里的「停止」，应用会移除测试定位源。通知还支持暂停和继续路线。其他应用可能暂时显示缓存位置。

在「设置」里可调整三档速度、更新间隔（默认 200 毫秒）、模拟精度（默认 5 米）、海拔和摇杆自动弹出。模拟精度是写入模拟位置的参数，与设备实际定位误差无关。

<p>
  <img alt="编辑路线" src="docs/screenshots/05-route-editing.png" width="23%" />
  <img alt="展开悬浮摇杆" src="docs/screenshots/09-joystick-expanded.png" width="23%" />
  <img alt="收藏列表" src="docs/screenshots/11-library-favorites.png" width="23%" />
  <img alt="已保存路线" src="docs/screenshots/13-library-routes.png" width="23%" />
</p>
<p>
  <img alt="设置" src="docs/screenshots/14-settings.png" width="23%" />
  <img alt="坐标输入" src="docs/screenshots/10-coordinate-dialog.png" width="23%" />
  <img alt="深色路线编辑" src="docs/screenshots/25-dark-route-editing.png" width="23%" />
  <img alt="首页" src="docs/screenshots/03-home-idle.png" width="23%" />
</p>

<details>
<summary>不同品牌的设置入口与后台运行选项</summary>

### 打开开发者选项并选择模拟位置应用

不同品牌的入口不一样。「选择模拟位置信息应用」里选 **DD定位** 即可。

| 品牌 | 打开开发者选项 | 选择模拟位置信息应用 |
|---|---|---|
| 小米 / Redmi（HyperOS、MIUI） | 设置 → 我的设备 → 全部参数与信息，连点「OS 版本」或「MIUI 版本」7 次 | 设置 → 更多设置 → 开发者选项 → 选择模拟位置信息应用 |
| OPPO / 一加（ColorOS） | 设置 → 关于本机 → 版本信息，连点「版本号」7 次 | 设置 → 系统设置 → 开发者选项 → 选择模拟位置信息应用 |
| vivo / iQOO（OriginOS、Funtouch OS） | 设置 → 系统管理 → 关于手机 → 版本信息，连点「软件版本号」7 次 | 设置 → 系统管理 → 开发者选项 → 模拟位置信息应用 |
| 华为 / 荣耀（HarmonyOS 4 及以下） | 设置 → 关于手机，连点「版本号」7 次 | 设置 → 系统和更新 → 开发人员选项 → 选择模拟位置信息应用 |

菜单名称会随系统版本有小差异，找不到时在系统设置里搜「开发者选项」或「模拟位置」。系统可能会要求验证锁屏密码。

### 后台运行设置

如果切到后台或锁屏后模拟中断，可按需检查系统的后台运行限制。

- **华为 / 荣耀**　设置 → 应用和服务 → 应用启动管理 → DD定位 → 改为「手动管理」，自启动、关联启动、后台运行三个开关全部打开。
- **小米 / Redmi**　设置 → 应用设置 → 应用管理 → DD定位，打开「自启动」，省电策略选「无限制」。
- **OPPO / 一加 / vivo**　在应用详情里打开「允许自启动」「允许后台运行」，电池设置为「不限制」。

</details>

## 从源码构建

项目使用 Kotlin、Jetpack Compose 和 Material 3，只有一个 `:app` 模块。源码目标为 Java 17，已用 JDK 21、Android SDK Platform 37、Build Tools 36.0.0 和仓库自带的 Gradle Wrapper 9.7.1 验证。设置 `ANDROID_HOME` 或在根目录的 `local.properties` 中指定 `sdk.dir`。

在项目根目录执行以下命令。Windows PowerShell 示例用 `.\gradlew.bat`，macOS 和 Linux 换成 `./gradlew`。

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:assembleRelease :app:lintRelease
```

- 调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。
- 发布变体开启 R8 和资源压缩，输出到 `app/build/outputs/apk/release/app-release.apk`。
- 两种变体使用相同的签名配置。若本地不存在 `keystore/phantomloc.jks`，两者都会用 Android 调试签名。**发布变体也可能使用调试签名**，分发前请核对证书。

### 配置高德地图与搜索

没有高德 Key 也能构建和启动。首页会提示地图和搜索不可用，仍可手动输入坐标。

1. 执行 `.\gradlew.bat :app:signingReport`，查看实际安装变体的签名证书 SHA-1。
2. 在[高德开放平台](https://console.amap.com/)创建 Android 平台的 Key，填写包名 `com.duang777.phantomloc` 和上一步查到的 SHA-1。
3. 在项目根目录的 `local.properties` 中加入下列配置，替换占位内容后重新构建。

   ```properties
   AMAP_KEY=你的高德Android平台Key
   ```

构建脚本将 Key 写入应用清单和 `BuildConfig`。请勿提交本机的 `local.properties`、签名文件或口令。换机或更换签名后需要重新核对高德平台登记的指纹。

### 安装与升级

可以把 APK 复制到设备上安装，也可连接已授权的调试设备后运行以下命令。

```shell
adb install -r app/build/outputs/apk/release/app-release.apk
```

覆盖升级需要兼容的签名。若出现签名冲突，请先核对新旧包的签名及版本。卸载会清除应用本地的收藏、历史、路线和设置。

## 测试记录

2026 年 12 月 28 日的分版本测试使用 API 36 模拟器和一台 API 36 真机。以下是各版本当时验证的范围。

| 版本 | 模拟器 | 真机 |
| --- | --- | --- |
| 1.0.3 | 从 1.0.2 升级后保留数据。收藏、历史、路线均验证了左滑展开、收起、切换条目和点按删除 | 覆盖升级后，快速长滑、右滑不会误删收藏，点删除只移除指定的测试收藏 |
| 1.0.2 | 旧版纯坐标收藏补名、中文命名、取消新增、重启保留 | 新增和编辑收藏、冷启动后保留、返回地图、取消收藏 |
| 1.0.1 | 首页自动定位、手动居中、路线模拟期间红蓝按钮分别居中 | 首页自动定位和两次手动重新定位 |

1.0.3 的 `assembleRelease` 构建成功，`testDebugUnitTest` 通过 62 项，`lintRelease` 报告 0 个错误、34 个警告。上述测试未覆盖所有功能和品牌。真机未运行模拟，未独立校验物理位置误差或卫星定位。搜索结果预填收藏名也未单独实测。

## 隐私与使用限制

- 收藏、历史、路线和设置保存在应用私有目录 `filesDir/data/*.json`。定点模拟、切换模拟点或开始路线会记录对应地点或路线起点。历史最多 50 条。设备定位读数只保存在内存中，不会自动加入收藏或历史。
- 同意隐私说明后才初始化高德地图和搜索相关服务。地图加载、输入提示和地点搜索涉及高德 SDK 的网络请求。
- 最低 Android 8.0（API 26），目标 API 36，原生库面向 `arm64-v8a` 和 `armeabi-v7a`。系统须提供模拟位置应用选项。HarmonyOS 4.x 及以下以实际系统支持为准，不支持 HarmonyOS NEXT 原生应用。
- 系统会标记模拟位置。其他应用可能识别或拒绝模拟读数，也可能使用独立的定位来源。进程被系统终止后，模拟可能中断。
- 存储和模拟使用 WGS-84。高德地图、搜索及 GCJ-02 输入涉及坐标转换。转换区域采用经纬度矩形近似，边境附近可能出现偏差。

仅供合法的开发和测试用途，请遵守当地法律和使用场景涉及的服务条款。

## 代码结构

单模块 `:app`，按包分层，可参考[架构设计](docs/DESIGN.md)和[界面设计](docs/UI.md)。

| 包 | 职责 |
|---|---|
| `geo/` | `Wgs84` / `Gcj02` 两个不同类型、坐标转换、距离方位插值、坐标文本解析、设备定位与读数校验 |
| `sim/` | `SimState`、纯函数 `SimEngine.step`、`SimController`、前台服务 `MockLocationService`、`MockProviders` |
| `overlay/` | 悬浮摇杆（`WindowManager` + `ComposeView`） |
| `data/` | 收藏、历史、路线、设置的 JSON 存储。收藏沿用 `Place.name`，按 ID 改名并保留坐标、地址、顺序与保存时间，新增时对相距不足 2 米的地点去重。 |
| `map/` | 高德 `MapView` 的 Compose 封装、标记图标、隐私合规 |
| `search/` | 高德输入提示与 POI 搜索 |
| `setup/` | 首次使用清单的各项检查与跳转 |
| `ui/` | 主题、首页、收藏与历史、设置、首次使用向导 |

单元测试覆盖坐标转换、地理计算、坐标解析、设备位置读数校验、路线与摇杆逻辑、模拟控制、历史去重、收藏改名和 JSON 存储。

## 来源与许可

- 上游项目为 [Duang777/dd-location](https://github.com/Duang777/dd-location)。本仓库沿用上游的应用包名、设计资料和示例截图。
- 上游说明中提到，悬浮摇杆和定位注入的思路参考了 MIT 协议的 locationjoystick 和 gps-locator，未复制 GPL 项目 GoGoGo 的代码。
- 随附的 Space Grotesk 字体使用 [SIL Open Font License 1.1](docs/licenses/SpaceGrotesk-OFL.txt)。该许可仅适用于字体。本仓库未附项目整体的许可证文件。
