# DD定位 界面设计（v2）

目标：用 Material 3 Expressive（`androidx.compose.material3:material3:1.5.0`，`MaterialExpressiveTheme` + `MotionScheme.expressive()`）重做界面。风格是黑白为主，只用一个荧光黄绿做强调。品牌标识是 `ic_dd_pin`：定位针里镂空 DD 叠层丝带，源文件在 `docs/brand/`。

## 色彩：Ink / Paper / Volt

只有三种角色色，其余都是它们的明度变化。不使用动态取色。

| 角色 | 浅色 | 深色 | 用在哪 |
|---|---|---|---|
| Ink | `#111318` | `#F2F3EE` | 主文字、主按钮底色、图标 |
| Paper | `#FFFFFF`，背景 `#F5F5F2` | `#15171C`，背景 `#0B0C0F` | 卡片、面板 |
| Volt | `#D7FF3F` | `#D7FF3F` | **只表示「正在模拟」**：运行中的位置标记光圈、状态点、运行卡片的强调块、路线已走部分 |
| Stop | `#FF5A36` | `#FF6A4A` | 只用于停止 |

- 次级文字：浅色 `#5E625B`，深色 `#9A9E96`。描边：浅色 `#E3E4DE`，深色 `#2A2D33`。容器层次：浅色 `#EFF0EB` / `#E8E9E3`，深色 `#1C1F25` / `#23262D`。
- 主按钮：Ink 底、Paper 字。Volt 底只能配 Ink 字（白字在 Volt 上看不清）。
- Volt 不是装饰色。空闲状态的界面应该几乎是纯黑白，一开始模拟，Volt 才出现。

## 字体

- 中文用系统字体。
- 数字和拉丁字母（坐标、计时、速度、距离）打包 **Space Grotesk**（OFL，可变字重 TTF，放在 `res/font/`；华为没有 GMS，不能用 Downloadable Fonts），开启 `fontFeatureSettings = "tnum"` 等宽数字。
- 字号阶梯：计时 44sp/Medium，坐标 20sp/Medium，标题 22sp/SemiBold，正文 15sp，辅助 13sp。

## 形状与动效

- 外层大卡片 32dp 圆角，内部分组 20dp，按钮全圆角。
- 分组列表用 Android 16 的「分段」样式：同组条目之间留 2dp 缝，首项上角 24dp、末项下角 24dp、中间项 6dp。
- 用 `MaterialShapes`（如 `Cookie9Sided`、`Clover4Leaf`、`Pill`、`Sunny`、`Gem`）做条目前导图标的容器，每类条目固定一种形状。
- 状态切换（开始 ↔ 停止）用 expressive 弹簧动效；主按钮在两种形状之间 morph（圆角矩形 ↔ `Cookie9Sided`，运行时缓慢旋转）。

## 各屏幕

**首页（地图）**
- 地图铺满屏幕。深色主题切换到高德夜间地图（`MAP_TYPE_NIGHT`）。
- 顶部是悬浮搜索胶囊（56dp）：前导是 32dp 的 Ink 圆，里面是白色 `ic_dd_pin`；占位文字「搜索地点」；尾部是收藏和设置两个图标按钮。
- 底部是 `HorizontalFloatingToolbar`（expressive，带 FAB 的版本），离底部 16dp：
  - 工具栏里：`定点` / `路线` 两个 ToggleButton，再加「输入坐标」。
  - FAB：空闲时 Ink 底和播放图标，运行时变成 Stop 色的停止图标，形状随之 morph。
- 工具栏上方是情境卡片，没内容时不出现：
  - 选中地点卡：名称、地址、坐标，配收藏按钮。
  - 路线编辑卡：点数、距离、预计时长；速度用 connected ButtonGroup（步行/跑步/骑行）加滑杆；循环开关；撤销、清空、保存。
  - 运行卡：Volt 小色块加「模拟中」、44sp 计时、坐标、速度和航向胶囊；路线模式加 `LinearWavyProgressIndicator`，显示进度和已走距离；还有暂停/继续按钮和「摇杆」按钮。
- 右侧只留一个「回到位置」悬浮按钮。
- 地图标记：
  - 模拟位置：Ink 圆，直径 22dp、2dp 白边，中心是 Volt 点，外面一圈 Volt 光圈做脉冲扩散。
  - 选中点：Ink 定位针，即 `ic_dd_pin`，36dp 高。
  - 路线节点：Ink 圆加白色序号，起点写「起」，终点写「终」。
  - 路线折线：Ink 6dp；运行时已走过的部分改用 Volt。

**悬浮摇杆**
- 面板：Ink 底、完全不透明（半透明时地图上的地名会透进摇杆底盘，读不清刻度），1dp 浅色细描边（深色背景上看得出轮廓），32dp 圆角，宽 240dp。速度和首页一样显示 km/h。
- 摇杆底盘有细刻度环；拇指是 Volt 圆（56dp），中心是 Ink 的 `ic_dd_pin`。
- 速度用 connected ButtonGroup。右上角是收起和停止按钮。
- 收起后是 52dp 的 Ink 圆形小球，中心是白色 `ic_dd_pin`，外沿有一圈细 Volt 环表示正在运行。
- **默认以收起状态出现在屏幕右侧偏上（屏高 18% 处）**，不再在屏幕中间弹出完整面板挡住地图；放在中部会压住首页的「回到位置」按钮。

**首次设置（同意页 + 清单）**
- 顶部：72dp 的 Ink 圆角方块，里面是白色 `ic_dd_pin`；标题「开始之前」；用 `LinearWavyProgressIndicator` 显示完成度（x/6）。
- 清单用分段分组列表：前导图标放在 `MaterialShapes` 容器里；尾部未完成是 FilledTonalButton「去开启」，已完成是 Ink 圆加 Volt 对勾。
- 「必需」用小号描边标签，不用色块。
- 厂商提示是可折叠的卡片。

**收藏与历史**
- 顶部是三段 connected ButtonGroup：收藏 / 历史 / 路线。
- 列表用分段分组样式，每类条目前导一种固定形状：收藏 `Sunny`、历史 `Cookie9Sided`、路线 `Clover4Leaf`。
- 收藏、历史、路线共用左滑操作。左滑只展开右侧「删除」按钮，点击按钮才删除该项。右滑或点正文收起，同一时间只展开一项。
- 空状态要有插画式占位（用 `ic_dd_pin` 加一行说明）。

**设置**
- 分段分组列表，分组标题用 13sp 次级文字。
- 滑杆和开关的激活部分用 Ink（设置页是空闲界面，Volt 只留给「正在模拟」）。

**通知**：小图标是 `ic_stat_pin`；运行中的通知用 `setColor(Ink)`。

## 不变的部分

`geo/`、`sim/`、`data/`、`search/`、`setup/` 的业务逻辑和对外接口都不变。只改 `ui/`、`overlay/` 的视觉部分、`map/` 的标记绘制，以及主题和资源。现有单测必须全部通过。
