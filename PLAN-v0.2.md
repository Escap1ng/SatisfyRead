# SatisfyRead v0.2 实施计划（交接版）

本文档是可直接执行的实施计划。执行者按工作流顺序推进，每个工作流末尾有验收标准；全部完成后走聚合门禁与发布。事实性结论（加载机制、版本、工具链）均已核实，标注了来源文件与行号。

## 0. 背景与基线

- 产品：竖屏解压视频流 + TTS 朗读本地图书。仓库 `Escap1ng/SatisfyRead`，Public，main 分支。
- 基线提交：`8d89aca`（v0.1.1）。**工作树中有一批未提交的悬浮导航栏改动**（FloatingNavBar.kt 新增、NavHost/FeedScreen/BottomCapsule/Settings/Shelf/Color.kt 修改、3 个导航图标 drawable、haze 1.1.0 依赖）。执行者第一步（W0）是确认这批改动真机走查通过后提交，作为后续工作基线。
- 构建：便携工具链，见 `BUILDING.md`。JDK 17 / Gradle 8.11.1 / SDK 35，`local.properties` 指向 `~/.satisfyread-toolchain/sdk`。arm64-v8a 单 ABI。`gradle.properties` 的 jvmargs **禁止**加 `-Dfile.encoding=UTF-8`（中文路径 + GBK 环境会导致单测 worker ClassNotFoundException）。
- 关键版本（`gradle/libs.versions.toml`）：Compose BOM 2024.12.01（Compose 1.7.6 / M3 1.3.1）、navigation-compose 2.8.5、activity-compose 1.9.3、media3 1.5.1、haze 1.1.0、youtubedl-android 0.18.1。
- 签名：keystore 在仓库外（`~/.satisfyread-toolchain/satisfyread-release.keystore`），凭据 `keystore.properties`（gitignore）。**丢失无法覆盖更新**。release 流程见 BUILDING.md。
- 许可：应用 GPL-3.0（因依赖 GPL 的 youtubedl-android）。lite 包移除该依赖后应用本身仍按 GPL-3.0 发布，BUILDING.md 许可表需按包分别说明。
- 真机验证：adb 未连接，所有真机观感/动效/安装流程项由需求方本人走查。执行者交付「构建绿 + 静态预检 + 待走查清单」，不得宣称真机验证通过。

## 1. 已拍板决策（不再讨论）

| 决策 | 内容 |
| --- | --- |
| 页签结构 | 四页签：**书架（启动页）/ 阅读 / 视频 / 设置**，悬浮胶囊导航栏 |
| 本地优先 | 不装在线视频组件时，本地阅读 + 本地视频完整可用 |
| 组件形态 | 精简版/完整版**双 APK**（同包名同签名），精简版内置「安装在线视频组件」入口，下载完整包调系统安装器覆盖安装。**不做运行时下载 .so**（见 §9 机制结论） |
| 主题 | 提供浅色界面，**默认浅色 + 粉色**；深色模式保留；动态取色保留为可选开关（默认关） |
| 圆角 | 全局统一较大 R 角，收口到主题 Shapes token |
| 按键 | 统一长度/高度/观感；视觉方向为**平衡感**（间距、对齐、疏密节奏统一，画面重心稳） |
| 半透明 | 导航栏质感优化，并**扩大半透明运用**（顶栏等悬浮层）；内容层保持实色保证可读性 |
| 全面屏 | 大 R 角与 edge-to-edge 协同：内容滚到栏下、安全区让位、状态栏图标对比度跟随应用主题 |
| 动效 | 类鸿蒙质感：弹簧物理、可中断、连续过渡（一镜到底感）；共享元素转场为二期可选项 |
| 图标 | 现有页签图标风格保持（自绘 VectorDrawable）；新增「阅读」图标按同一风格 |

## 2. 工作流总览与依赖

```
W0 基线提交
 └─ W1 主题系统（浅色默认粉 + 外观设置）
     ├─ W2 圆角统一 + 全面屏特性
     ├─ W3 按键统一 + 视觉平衡
     └─ W4 导航重排（四页签，书架起步）
         ├─ W5 导航栏与全局半透明
         └─ W6 动效系统
W7 双包 + 应用内安装入口（依赖 W1 的设置管线）
W8 跟进优化（字幕字号 / 视频池状态可见）
聚合门禁 → 发布 v0.2.0（双资产）
```

W2/W3 可并行；W5 依赖 W1（主题感知玻璃色）与 W4（顶栏结构）；W6 依赖 W4（路由）。每步轻量验证（编译 + 受影响单测），窗口冒烟与全量门禁攒到聚合点。

## W0 基线提交

1. 需求方真机走查未提交的悬浮导航栏批（毛玻璃透度、按压亮块覆盖整项、选中圆底动画）。
2. 走查通过后提交，英文标题，如 `Add floating capsule navigation with haze glass effect`。提交前 `git status` 复核只含本批文件。
3. 门禁：`./gradlew :app:assembleDebug :app:testDebugUnitTest`（现有 16 项单测全绿）。

## W1 主题系统：浅色默认粉 + 外观设置

### 数据管线

- `domain/model/ReaderSettings.kt`：新增
  ```kotlin
  enum class ThemeMode { SYSTEM, LIGHT, DARK }
  // ReaderSettings 增加字段：
  val themeMode: ThemeMode = ThemeMode.LIGHT,
  val dynamicColor: Boolean = false,
  ```
- `data/preferences/SettingsRepositoryImpl.kt`：Keys 增加 `theme_mode`（string）、`dynamic_color`（bool）；`toReaderSettings()` 读默认值；实现 setter。
- `domain/repository/SettingsRepository.kt`：接口增加 `setThemeMode` / `setDynamicColor`。
- `ui/settings/SettingsViewModel.kt`：增加对应方法（照 `setWifiOnly` 模式）。

### 色板（`ui/theme/Color.kt` 整体替换绿色方案）

粉色 M3 方案，以下 hex 为基准（可用 Material Theme Builder 以 seed #E91E63 复核，但不得偏离色相方向）。`surfaceContainer*` 必须显式给值，否则 M3 默认中性色会带紫灰 cast：

浅色：

| role | hex | role | hex |
| --- | --- | --- | --- |
| primary | #8E4957 | onPrimary | #FFFFFF |
| primaryContainer | #FFD9DE | onPrimaryContainer | #3A071D |
| secondary | #75565B | onSecondary | #FFFFFF |
| secondaryContainer | #FFD9DE | onSecondaryContainer | #2B1519 |
| tertiary | #795831 | onTertiary | #FFFFFF |
| tertiaryContainer | #FFDDB7 | onTertiaryContainer | #2B1700 |
| background / surface | #FFF8F7 | onBackground / onSurface | #22191A |
| surfaceVariant | #F3DDDF | onSurfaceVariant | #524345 |
| outline | #847375 | surfaceContainerLow | #FAEEEF |
| surfaceContainer | #F4E8E9 | surfaceContainerHigh | #EEE3E4 |

深色：

| role | hex | role | hex |
| --- | --- | --- | --- |
| primary | #FFB2BE | onPrimary | #561D2C |
| primaryContainer | #723342 | onPrimaryContainer | #FFD9DE |
| secondary | #E5BDC2 | onSecondary | #43292E |
| secondaryContainer | #5B3F44 | onSecondaryContainer | #FFD9DE |
| tertiary | #EABD8F | onTertiary | #452B08 |
| tertiaryContainer | #5E411C | onTertiaryContainer | #FFDDB7 |
| background / surface | #1A1112 | onBackground / onSurface | #ECDFDF |
| surfaceVariant | #524345 | onSurfaceVariant | #D6C2C4 |
| outline | #9E8C8E | surfaceContainerLow | #22191A |
| surfaceContainer | #261D1E | surfaceContainerHigh | #312829 |

### 主题入口

- `ui/theme/Theme.kt`：`SatisfyReadTheme(darkTheme, dynamicColor, content)` 逻辑保持，色板换粉。
- `MainActivity.kt:34`：收集 `container.settingsRepository.settings`，按 `themeMode` 计算 `darkTheme`（SYSTEM → `isSystemInDarkTheme()`），传入 `dynamicColor`。首帧用 `ReaderSettings()` 默认值（浅色粉），避免闪屏。
- 状态栏/导航栏图标对比度：`enableEdgeToEdge()` 改为按**应用主题**（非系统 uiMode）传 `SystemBarStyle`；视频页强制浅色图标（黑底）。见 W5 全面屏小节。

### 设置 UI

`ui/settings/SettingsScreen.kt` 顶部新增「外观」分组（`SettingsSection`，现有组件 :357）：
- 主题模式：三枚 FilterChip「跟随系统 / 浅色 / 深色」。
- 动态取色：Switch 行（照「仅 Wi-Fi 抓取」行模式 :295），副文案「跟随系统壁纸取色（Android 12+）」。

### 验收

- 冷启动默认浅色粉；切换主题/动态取色后杀进程重启仍保持。
- 动态取色开（Android 12+）覆盖粉色；关则回粉。
- 深色模式为粉调深色（上表），非旧绿调。
- 单测：新增 ThemeMode 存取默认值/往返用例（照现有单测风格）。

## W2 圆角统一 + 全面屏特性

### Shapes token（`ui/theme/Theme.kt:15`）

| token | 旧 | 新 |
| --- | --- | --- |
| extraSmall | 8 | **12** |
| small | 12 | **16** |
| medium | 16 | **20** |
| large | 20 | **24** |
| extraLarge | 28 | **32** |

### 硬编码清扫（全部替换为 `MaterialTheme.shapes.*`）

| 位置 | 现值 | 改为 |
| --- | --- | --- |
| SettingsScreen.kt:299（Wi-Fi 行 clip） | 12 | shapes.small |
| SettingsScreen.kt:360（分组卡） | 20 | shapes.large |
| SettingsScreen.kt:382（EngineRow clip） | 12 | shapes.small |
| BottomCapsule.kt:62（PlayerStrip） | 28 | shapes.extraLarge |
| BottomCapsule.kt:74（书名点击区） | 12 | shapes.small |
| FloatingNavBar.kt:56（BarRadius） | 28 | **32**（64dp 高的正圆胶囊，与 extraLarge 统一；常量单点可调） |
| FloatingNavBar.kt:150（按压亮块 clip） | 20 | shapes.large |
| ShelfScreen.kt:187（书卡） | 20 | shapes.large |
| TocScreen.kt:121（章节行） | 12 | shapes.small |
| FeedScreen.kt:358（TtsStatusStrip） | 16 | shapes.medium |

清扫后 `git grep "RoundedCornerShape("` 应只剩 Theme.kt 与 FloatingNavBar 的 BarRadius 常量。圆形元素（CircleShape：选中圆底、倍速 chip、头像类）保持圆形，不在统一范围。

### 全面屏 / 大 R 角协同

- edge-to-edge 已启用（MainActivity `enableEdgeToEdge()`），保持。
- 悬浮胶囊 32dp R 角呼应全面屏屏幕圆角；胶囊距屏幕左右 16dp、距底部 16dp + navigationBarsPadding（FloatingNavBar.kt:82 已有，保持）。
- 列表内容滚到导航栏下方：书架/设置底部留白 104dp 已有（ShelfScreen.kt:176、SettingsScreen.kt:102），阅读页沿用同值。
- 顶栏改为半透明悬浮（W5）后，内容同样滚到顶栏下方，Scaffold content padding 保持让位。
- 视频页全屏黑底延伸到状态栏后：顶部加 48dp 高黑色渐变 scrim（0.35f → 透明），保证状态栏图标在亮色视频上可读。
- 任何卡片/对话框不得侵入手势条区域；对话框用 M3 默认 insets。

### 验收

- grep 无遗漏硬编码；Edge HTML mock 或截图核对：卡片 24、胶囊 32、行内 clip 16 一致。
- 真机（需求方）：全面屏手势条不遮挡内容；列表滚动时内容从栏下穿过。

## W3 按键统一 + 视觉平衡

### 按键规格（全 app 统一）

| 类别 | 规格 |
| --- | --- |
| 主操作（每分组/每屏一个） | `Button`（filled），高 **48dp**，形状 **胶囊（CircleShape）** |
| 次操作 | `FilledTonalButton`，同高同形。**替换 OutlinedButton**：ShelfScreen.kt:152「导入视频文件夹」 |
| 视频黑底上的操作 | 例外：保留白字 outlined 风格（FeedScreen.kt:288/340），但高度 48dp、胶囊形统一 |
| 成对按钮 | 等宽 `weight(1f)`，间距 12dp（书架导入行已有，保持） |
| 单独操作按钮 | 分组卡内一律 `fillMaxWidth()`（如设置「立即补充」改为卡底通栏） |
| 对话框按钮 | TextButton，M3 默认 |
| IconButton | 触控目标 ≥ 44dp（PlayerStrip 播放键 44dp 已有） |
| Chip | FilterChip/InputChip 形状 shapes.small（16dp），高 32dp（M3 默认） |
| 输入框旁按钮 | 按钮 48dp、输入框 56dp，垂直居中对齐（设置关键词行 :247） |

实现方式：在 `ui/theme/` 新建 `Buttons.kt`，提供 `PrimaryButton` / `SecondaryButton` 两个封装（统一 height/shape/contentPadding），全 app 替换裸 Button/FilledTonalButton 调用点。禁止各屏各写一套。

### 平衡感验收标准（可测量）

- 页面左右边距统一 16dp；分组卡间距 12dp；卡内控件间距 8dp；卡内 padding 16dp。
- 成对按钮宽度差 ≤ 1px；所有主/次按钮高度 48dp。
- 每屏只有一个 filled 主操作视觉重心；次操作不抢色。
- 文本层级：分组标题 titleSmall + primary 色（现有），正文 bodyLarge，辅助 labelSmall/bodySmall + onSurfaceVariant。
- 静态预检：Edge HTML mock 按上述间距出图，需求方确认后再真机走查。

## W4 导航重排：四页签，书架起步

### 路由

`ui/navigation/SatisfyReadNavHost.kt`：

- 页签顺序：**SHELF（startDestination）/ READING（新增）/ FEED（视频）/ SETTINGS**。
- `SatisfyReadTabs.items`（FloatingNavBar.kt:61）改四项；新增 `ic_nav_reading.xml`（翻开书本意象，自绘 VectorDrawable，风格照 ic_nav_shelf）。
- **删除 TOC 独立路由**；`SatisfyReadDestinations.toc()` 及全部调用点改为进 READING 页签（`git grep "toc(" ` 清扫）。
- 页签一律无返回箭头；系统返回手势从非启动页签回书架。

### 阅读页签（新文件 `ui/reading/ReadingScreen.kt`）

- 当前书解析顺序：`TtsPlaybackBus.state.bookId != 0L` → 该书；否则 `settings.progress?.bookId`；否则空态。
- 有书：复用 TocScreen 的章节列表主体（抽为共享 composable `ChapterList`），顶栏显示书名，无返回箭头。章节点击：`controller.openBook(bookId, chapterIndex, 0, autoPlay = true)`，**留在阅读页签**（删除 TocScreen.kt:127 的 popBackStack 到 FEED）。
- 空态：文案「还没有在读的书」+ 主按钮「去书架选书」→ `navigateToTab(SHELF)`。
- 书架书卡点击（ShelfScreen.kt:181）：`controller.openBook(bookId, 进度章, 进度句, autoPlay = false)` 后 `navigateToTab(READING)`。controller 未连接时 Toast 提示并仍跳转（阅读页显示章节列表，播放待连接）。
- PlayerStrip 书名点击（FeedScreen.kt:233 onOpenToc）→ `navigateToTab(READING)`。

### 冷启动行为

- 启动落书架，不再直接进视频页。
- **TTS 冷启动续播保留**：把 FeedScreen.kt:129-135 的 autoResumed 逻辑上移到 NavHost 层（一次性 LaunchedEffect），音频续播与落地页签解耦。
- 视频续播保持 FeedScreen 的 ON_RESUME 逻辑（进视频页签时恢复）。

### 验收

- 冷启动落书架；四页签顺序/图标/标签正确；胶囊四等分，选中圆底位移正常。
- 书架选书 → 阅读页签显示该书章节；选章开始朗读并留在本页；切视频页签音频不断、PlayerStrip 同步。
- 阅读页签空态正确；`git grep` 无 TOC 路由残留。
- 冷启动有阅读进度时音频自动续播（不论落地页签）。

## W5 导航栏与全局半透明

### 玻璃语言原则

**半透明只用于悬浮层**（导航胶囊、顶栏、播放条、状态条）；内容层（分组卡、书卡、列表）保持实色，保证可读性与平衡感。所有 haze 效果遵守单层 tint 规则（见 §9）。

### 导航胶囊（FloatingNavBar.kt:88）

- tint 不透明度 0xB3（70%）→ **0x80（50%）**，blurRadius 24 → **28dp**。
- 主题感知玻璃色（Color.kt 提供两套常量，按当前 colorScheme 选用）：
  - 深色主题：tint `0x801A1112`，未选中图标/文字 `#D6C2C4`，描边 `White.copy(0.15f)`。
  - 浅色主题：tint `0x80FFF8F7`，未选中图标/文字 `#524345`，描边 `White.copy(0.5f)`。
  - 选中项：primary 圆底 + 白色图标；标签文字浅色主题用 primary（白字在浅玻璃上不可读）、深色主题用白。
- 玻璃边缘高光：clip 后叠 1dp `BorderStroke`（上述描边色），模拟玻璃切边。
- 按压亮块、选中圆底动画参数见 W6。

### 顶栏半透明（扩大运用）

- 书架/阅读/设置的 TopAppBar：`containerColor = Color.Transparent`，顶栏整体 `hazeChild(hazeState)`，tint 用当前主题 surface 色 50%（浅 `0x80FFF8F7` / 深 `0x801A1112`），blurRadius 20dp。hazeState 已由 NavHost 提供（SatisfyReadNavHost.kt:51），需传入各屏。
- 内容滚到顶栏下方（Scaffold 结构天然支持）；顶栏标题在模糊背景上保持 onSurface 实色。
- 视频页无顶栏，不涉及。

### 播放条 / 状态条

- PlayerStrip（BottomCapsule.kt:63）：tint 0x99 → **0x80**，色基 `0x801A1112`，白字不变；R 角 32（W2）。
- TtsStatusStrip（FeedScreen.kt:359）：黑 0.55 保持（视频上的警示层，对比度优先）。

### 全面屏状态栏

- MainActivity 按应用主题传 `SystemBarStyle`：浅色主题 → 深色状态栏图标；深色主题 → 浅色图标。
- 视频页签激活时强制浅色图标（黑底视频），离开时恢复主题值。实现：NavHost 按 currentRoute 副作用设置 `WindowInsetsControllerCompat.isAppearanceLightStatusBars`。
- 视频页顶部 scrim（W2）保证亮视频下图标可读。

### 验收（真机由需求方走查）

- 胶囊/顶栏在**视频**与**浅色书架**两种背景上均可见模糊透过，无「假半透明」（tint 单层，不得再叠 backgroundColor）。
- 浅色主题下玻璃为浅色调、图标深色；深色主题反之。
- 状态栏图标对比度在四个页签均正确。
- 执行者静态预检：Edge mock 出浅/深两版玻璃效果图供走查前确认方向。

## W6 动效系统：类鸿蒙质感 / 一镜到底

### 动效 token（新文件 `ui/theme/Motion.kt`）

| 场景 | 规格 |
| --- | --- |
| 导航选中圆底位移 | `spring(dampingRatio = 0.7f, stiffness = 350f)`（替换 FloatingNavBar.kt:101 tween(250)） |
| 圆底落位缩放 | snap 0.7 → `spring(0.6f, 500f)` 回 1（替换 :109 tween(250)） |
| 按压缩放 0.95 | `spring(dampingRatio = 0.55f, stiffness = 900f)`（替换 :137 tween(120)） |
| 按压亮块 | 保持 tween(120)（透明度不宜弹簧） |
| 页签进入 | `fadeIn(tween(220)) + slideInHorizontally(spring(0.85f, 380f)) { it / 8 }` |
| 页签退出 | `fadeOut(tween(160))` |
| 返回进入/退出 | 对称：popEnter fade + 反向 slide spring；popExit fade + slide |

原则：**位移/缩放一律弹簧、可中断**（快速连点页签不跳变）；透明度用短 tween。所有动画参数收口 Motion.kt，禁止散落魔法数。

### 一镜到底（连续性）

- 一期（必做）：页签切换 fade + 微位移（上表），共享悬浮层（胶囊/播放条）不随页签重建——胶囊在 NavHost 层已满足；PlayerStrip 仅视频页存在，进入视频页时 fade-in 220ms，避免硬切。
- 二期（可选，实验性）：书卡 → 阅读页顶栏书名**共享元素转场**。Compose 1.7.6 `SharedTransitionLayout` + navigation-compose 2.8.5 支持，API 为 experimental。实现：NavHost 外包 `SharedTransitionLayout`，书卡标题与阅读顶栏标题 `Modifier.sharedElement`，spring(0.8f, 380f)。**真机掉帧或异常则回退一期方案并记录**，不得阻塞发布。
- 预测式返回：`enableOnBackInvokedCallback` 已开（AndroidManifest.xml:21），activity 1.9.3 + nav 2.8.5 在 Android 14+ 支持手势进度预览。任务：真机验证返回手势有进度动画、无崩溃；不支持的设备静默降级。

### 验收

- 快速连点四页签：指示器弹簧跟随、无 snap 跳变、无残留动画。
- 按压有轻微回弹（过冲后落位），触觉反馈保持现有 LongPress。
- 页签切换无黑闪/硬切；共享元素若启用，书卡→阅读标题连续无跳变。
- 动效参数全部出自 Motion.kt（grep 核验）。

## W7 双包 + 应用内安装入口

### 机制结论（已反编译核实，勿再尝试运行时下载 .so）

youtubedl-android 0.18.1 的 `YoutubeDL.init` 从 `ApplicationInfo.nativeLibraryDir`（安装期固定、运行期不可写）取 `libpython.so` / `libffmpeg.so` / `libqjs.so` 并以 `ProcessBuilder` 子进程执行；`libpython.zip.so` 从同目录解压。Android 10+（targetSdk 35）**禁止 exec 数据目录内下载的可执行文件**（W^X）。因此组件只能随 APK 安装进 nativeLibraryDir → 双包覆盖安装是唯一稳妥形态。

### Gradle flavors（app/build.gradle.kts）

```kotlin
flavorDimensions += "module"
productFlavors {
    create("lite") {
        dimension = "module"
        buildConfigField("boolean", "ONLINE_VIDEO", "false")
    }
    create("full") {
        dimension = "module"
        buildConfigField("boolean", "ONLINE_VIDEO", "true")
    }
}
buildFeatures { buildConfig = true }
```

- 依赖改 flavor 限定：`fullImplementation(libs.youtubedl.library)` / `fullImplementation(libs.youtubedl.ffmpeg)`；haze 等其余不变。
- **源码集拆分**（lite 编译不得引用 youtubedl 类）：
  - `src/full/java/.../data/fetch/YouTubePoolFetcher.kt`（整体移入）
  - `src/full/java/.../work/VideoPoolWorker.kt`（整体移入）
  - main 保留 `VideoPoolScheduler`，在 `ensurePeriodic` / `requestRefill` 入口加 `if (!BuildConfig.ONLINE_VIDEO) return`。
  - `SatisfyReadApp.onCreate`（:20）与 FeedScreen 自动补充（:100-104）同样按 `BuildConfig.ONLINE_VIDEO` 门控。
- 两 flavor 同 applicationId / versionCode / versionName / 签名。产物名：`SatisfyRead-v{X.Y.Z}-arm64-lite.apk` / `-full.apk`。

### 设置 UI 分支（SettingsScreen「离线视频池」分组）

- full：现有 UI 不变。
- lite：整组替换为信息卡——标题「在线视频组件」，文案「未安装。安装后可按关键词后台抓取 YouTube 短视频；本地导入视频不受影响。」+ 通栏主按钮「安装在线视频组件（约 67MB）」。

### 安装流程（lite，新文件 `ui/settings/ModuleInstaller.kt`）

1. 权限：Manifest 加 `REQUEST_INSTALL_PACKAGES`；新增 FileProvider（`res/xml/file_paths.xml`，external-files-path Downloads）。
2. 下载：`DownloadManager` 请求
   `https://github.com/Escap1ng/SatisfyRead/releases/download/v{VERSION_NAME}/SatisfyRead-v{VERSION_NAME}-arm64-full.apk`
   （VERSION_NAME 取 BuildConfig），`setDestinationInExternalFilesDir(context, DIRECTORY_DOWNLOADS, "satisfyread-full.apk")`。UI 显示进度（轮询 DownloadManager query），失败给重试 + 文案提示网络原因（GitHub 境内可达性不稳定，属已知风险）。
3. 安装：下载完成 → `ACTION_VIEW` + FileProvider URI + type `application/vnd.android.package-archive` + `FLAG_GRANT_READ_URI_PERMISSION`。
4. 未知来源：`packageManager.canRequestPackageInstalls()` 为 false 时先跳 `ACTION_MANAGE_UNKNOWN_APP_SOURCES`（带包名 URI），返回后继续。
5. 同签名同 versionCode 覆盖安装 = 系统视为更新，**数据保留**。安装完成后应用进程被系统杀死属正常，重启即 full。
6. 发布耦合：**每个版本必须同时发布 lite 与 full 两个资产**，否则 lite 内下载 404。发布说明写明。

### 门禁

- `assembleLiteRelease` + `assembleFullRelease` 均绿。
- `zipinfo` lite APK：**无** `libpython*` / `libffmpeg*` / `libqjs*` 条目；dex 反查无 `com/yausername` 类。
- lite 体积实测 ≤ 25MB（预期 15–20MB，报实测值）；full ≈ 67MB 不变。
- apksigner 验签两包，CN=SatisfyRead。
- lite 真机（需求方）：本地导入书/视频、TTS、播放全通；设置出现安装入口；full 覆盖安装后数据保留、在线抓取恢复。
- BUILDING.md / README 更新：双包说明、许可表分发差异。

## W8 跟进优化

### C16 字幕字号

- `ReaderSettings` 增加 `subtitleSize: SubtitleSize = MEDIUM`（enum SMALL/MEDIUM/LARGE）。
- 规格：SMALL 18sp/26sp 行高，MEDIUM 22sp/30sp（现值，SubtitleOverlay.kt:28），LARGE 26sp/34sp；描边宽度按字号比例（现 14f 对应 22sp）。
- 设置「朗读」分组加三枚 FilterChip；FeedScreen 把设置传入 SubtitleOverlay。

### C15 视频池状态可见

- DataStore 增加 `last_fetch_at`（long）/ `last_fetch_status`（string：成功/失败原因摘要），VideoPoolWorker（full 源集）每次运行结束写入。
- 设置「离线视频池」分组显示「上次补充：x 分钟前 · 成功 N 个 / 失败原因」；lite 显示组件状态（W7）。

### 验收

- 字幕三档即时生效、描边不糊；池状态在抓取后正确刷新。
- 新增设置项均有单测覆盖默认值与往返。

## 3. 聚合门禁（全部工作流完成后）

```bash
cd "/d/000GH more/地毯"
export JAVA_HOME="$HOME/.satisfyread-toolchain/jdk/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:testDebugUnitTest                 # 全部单测（含新增）
./gradlew :app:assembleLiteDebug :app:assembleFullDebug
./gradlew :app:assembleLiteRelease :app:assembleFullRelease
# 体积/内容核验
zipinfo -1 app/build/outputs/apk/lite/release/*.apk | grep -E "libpython|libffmpeg|libqjs"   # 必须空
ls -la app/build/outputs/apk/*/release/            # 报实测体积
"$HOME/.satisfyread-toolchain/sdk/build-tools/35.0.0/apksigner.bat" verify --print-certs <两包>
```

- dex 反查 lite 无 `com/yausername`（用现有 dex 检查方式）。
- `git grep` 清扫核验：硬编码圆角、TOC 路由、散落动画魔法数。
- 静态预检产物（Edge mock 截图）：浅/深主题 × 四页签 × 玻璃效果。
- 输出**待真机走查清单**交需求方：玻璃透度（视频/浅色背景）、按压回弹、页签弹簧、共享元素（若启用）、预测式返回、状态栏图标、lite 安装全流程、字幕字号。

## 4. 发布（需求方确认后）

- versionCode 3 / versionName 0.2.0（五处版本号同步，含 BUILDING.md 示例）。
- 提交英文标题、分点提交；推送/PR 由需求方指令驱动（分支前缀 `qoder/`）。
- tag v0.2.0，GitHub Release 中文标题/说明，**双资产**：
  `SatisfyRead-v0.2.0-arm64-lite.apk`、`SatisfyRead-v0.2.0-arm64-full.apk`。
- 发布说明写明：lite 用户可在设置内安装在线视频组件（覆盖安装、数据保留）；同签名可自 v0.1.1 覆盖更新。

## 5. 风险与硬约束（执行者必读）

1. **haze 1.1.0 单层 tint**：`HazeStyle.backgroundColor` 必须 `Color.Transparent`，只叠一层 `HazeTint`。半透明 backgroundColor + tint 会叠乘成 ~83% 不透明的假玻璃（本项目曾犯）。
2. **Compose 1.7 / M3 1.3 API 边界**：触觉用 `HapticFeedbackType.LongPress`（新枚举名）；M3 `Surface` 无 `contentAlignment` 参数（用 Box 包）。共享元素 API 为 experimental，需 OptIn。
3. **W^X**：不得尝试运行时下载可执行文件到数据目录再 exec（§W7 机制结论）。
4. **签名**：两 flavor 必须同一 release 签名；keystore 在仓库外，不得提交、不得打印凭据内容。
5. **构建环境**：jvmargs 禁 UTF-8 参数；中文路径；Git Bash 下 `//PID` 形式传 Windows 开关；杀进程按 PID，禁按映像名。
6. **full 包 `useLegacyPackaging = true` 保留**（Python 运行时解压依赖）；lite 无 jniLibs 不受影响。
7. **arm64-only** 保持；16KB 对齐已处理，勿改 ABI 配置。
8. **GitHub 可达性**：境内直连不稳定，lite 内下载失败必须有重试与明确文案；依赖下载走阿里云镜像（settings.gradle.kts 已配）。
9. **真机项不得代验**：adb 未连。执行者只交付构建绿 + 静态预检 + 走查清单。
10. **提交纪律**：英文标题；提交前 `git status` 复核范围；不混入他人/他批改动；推送听需求方指令。

## 6. 开放项（需求方随时可否决，不阻塞执行）

| 项 | 默认处理 | 否决方式 |
| --- | --- | --- |
| 胶囊 R 角 28 → 32 | 按 32 执行（正圆胶囊） | 改 FloatingNavBar BarRadius 单常量回 28 |
| 共享元素转场（二期） | 尝试，掉帧即回退 | 直接跳过 |
| 顶栏半透明 | hazeChild 玻璃 | 若真机可读性差，退化为 surface 90% 实色 |
| 字幕三档字号值 | 18/22/26sp | 调 SubtitleOverlay 常量 |