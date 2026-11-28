<picture>
  <source media="(prefers-color-scheme: dark)" srcset="assets/readme/hero-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="assets/readme/hero-light.svg">
  <img alt="竖屏解压视频与描边字幕示意" src="assets/readme/hero-light.svg" width="100%">
</picture>

<h1 align="center">SatisfyRead</h1>

<p align="center">本地小说离线朗读，叠在竖滑解压视频上。视频不抢音频焦点，字幕跟着每一句走。</p>

<p align="center">
  <img alt="Kotlin 2.0" src="https://img.shields.io/badge/Kotlin-2.0-2EA86B?style=flat-square&logo=kotlin&logoColor=white">
  <img alt="Compose BOM 2024.12" src="https://img.shields.io/badge/Compose-BOM%202024.12-2EA86B?style=flat-square">
  <img alt="Media3 1.5" src="https://img.shields.io/badge/Media3-1.5-2EA86B?style=flat-square">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-2EA86B?style=flat-square&logo=android&logoColor=white">
  <img alt="GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0-2EA86B?style=flat-square">
</p>

## 这是什么

SatisfyRead 把两件分开的事放在同一屏：上下滑动的竖屏视频流，和后台持续工作的本地 TTS 朗读。视频以极低音量循环播放，提供洗地毯、木工、ASMR 一类的白噪音；TTS 独占音频焦点，当前朗读句以黑描边白字叠在画面中下方。

- 视频有两个来源：按关键词自动抓取的离线缓存池，或书架里导入的本地视频文件夹。
- 朗读材料是本地图书：TXT 自动识别 UTF-8 / GB18030，EPUB 按 spine 生成章节并读取 NCX/nav 标题，DOCX 提取段落；导入后统一转为纯文本，锁屏后由前台服务继续读。
- 抓取失败或无网络不影响主流程：本地导入 + 朗读始终可用。

## 功能

| 模块 | 行为 |
| --- | --- |
| 竖滑视频流 | `VerticalPager`；单页循环（`REPEAT_MODE_ONE`）；上滑切换；相邻页面在滑动过程中预加载 |
| 音画解耦 | 全局仅 2 个 `ExoPlayer` 按页码奇偶复用；显式 `handleAudioFocus=false`，绝不打断朗读 |
| 白噪音 | 视频音量默认 `0.08`，滑杆范围 `0–0.3`，`0` 为纯静音 |
| 描边字幕 | 黑色粗描边 + 白色粗体双层文字，由 `UtteranceProgressListener.onStart` 驱动更新 |
| 悬浮胶囊 | 书名/章节、播放暂停、±1 句、语速轮换、书架 / 目录 / 设置入口 |
| TTS 控制 | 语速 0.5–2.5x；改速立即 `QUEUE_FLUSH` 重读当前句；队列常备后续 2 句；逐句持久化书签 |
| 引擎切换 | 扫描系统已安装 TTS 引擎（MultiTTS、TTS Server 等），切换失败回退默认引擎 |
| 通知 / 蓝牙 | 上一曲 = 后退 5 句，下一曲 = 前进 5 句；播放/暂停与锁屏控制走 `MediaSession` |
| 图书导入 | SAF 选择 TXT / EPUB / DOCX；TXT 前 4KB 严格 UTF-8 采样校验，失败回退 GB18030；EPUB 按 spine 生成章节、NCX 或 EPUB3 nav 提供标题；DOCX 提取 `word/document.xml` 段落；统一转 UTF-8 入库，无显式标题时按 `第X章/回/节` 兜底切章 |
| 离线缓存池 | 维持 15–20 条未看视频；按关键词抓取竖屏 720p/1080p MP4；已看抓取视频删文件、留记录去重；本地导入的文件永不删除 |

## 架构

```mermaid
flowchart LR
    UI["Compose 界面<br/>视频流 · 字幕 · 胶囊"] -->|播放 / 切句 / 开书| MC["MediaController"]
    MC --> SVC["TtsPlaybackService<br/>MediaSessionService"]
    SVC --> ENG["TtsReaderEngine"]
    ENG --> TTS["系统 TTS 引擎"]
    ENG -. 当前句 StateFlow .-> UI
    UI --> VP["VideoPlayerPool<br/>2 × ExoPlayer"]
    IMP["TxtImporter"] --> DB[("Room")]
    IMP --> BOOKS[("书籍文本")]
    DB --> ENG
    WM["VideoPoolWorker<br/>WorkManager"] --> YDL["yt-dlp + FFmpeg"]
    YDL --> CACHE[("视频缓存")]
    WM --> DB
```

UI 与朗读服务通过 `MediaController` 会话通信；字幕文字走进程内 `TtsPlaybackBus`（`StateFlow`），不经过跨进程序列化。

## 关键设计

| 问题 | 做法 | 位置 |
| --- | --- | --- |
| 视频打断朗读 | `ExoPlayer.Builder.setAudioAttributes(attrs, false)`，不注册音频焦点 | `playback/video/VideoPlayerPool.kt` |
| 滑动黑边 / 穿透 UI | `PlayerView` 强制 `surface_type="texture_view"`，`resize_mode="zoom"` | `res/layout/feed_player_view.xml` |
| `MediaCodec` 溢出 | 全局限定 2 个播放器，按页码奇偶复用，离屏即暂停 | `playback/video/VideoPlayerPool.kt` |
| 字幕与音频不同步 | 以 `onStart(utteranceId)` 为唯一进度源，队列保持 2 句预缓冲 | `playback/tts/TtsReaderEngine.kt` |
| 通知栏「上一曲/下一曲」= ±5 句 | `SimpleBasePlayer.handleSeek` 按 `COMMAND_SEEK_TO_NEXT/PREVIOUS` 映射为 `skip(±5)` | `playback/tts/TtsSessionPlayer.kt` |
| 中文 TXT 乱码 | 采样 4KB 做严格 UTF-8 校验（`CoderResult` 判错，允许截断尾字节），失败回退 GB18030 | `core/text/TextEncoding.kt` |
| 长句溢出单屏 | 句末标点切分后，超过 26 字按逗号拆分并贪心合并 | `core/text/SentenceSplitter.kt` |
| EPUB / DOCX 原生解析 | 纯 JVM 实现：Zip 读取 + OPF spine / `document.xml`；XHTML 去标签与实体解码，不引入第三方解析库 | `data/importer/EpubParser.kt`、`DocxParser.kt` |
| 缓存池膨胀 / 误删用户文件 | 只清理 `sourceUrl` 非空的抓取项；本地导入只标记已看；无引用残留 2 小时后删除 | `work/VideoPoolWorker.kt` |

## 构建

需要 JDK 17 与 Android SDK 35（platform 35、build-tools 35.0.0）。

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

- 产物：`app/build/outputs/apk/debug/app-debug.apk`（约 130MB，含 yt-dlp/FFmpeg 四个 ABI）
- 便携工具链、镜像与中文路径注意事项见 [BUILDING.md](BUILDING.md)
- 工程目录含中文路径，已配置 `android.overridePathCheck=true`

## 项目结构

```
app/src/main/java/com/satisfyread/app/
├── core/text/        编码识别 · 章节解析 · 分句
├── data/             Room · DataStore · TXT/EPUB/DOCX 导入 · yt-dlp 封装
├── domain/           模型与仓库接口
├── playback/tts/     TTS 引擎、SimpleBasePlayer 桥、MediaSession 服务
├── playback/video/   双播放器池
├── ui/               Compose 页面（feed / shelf / toc / settings）
├── work/             WorkManager 补池与清理
└── di/AppContainer.kt
app/src/test/         编码识别 / 章节解析 / 分句单元测试
gradle/libs.versions.toml   依赖版本收口
```

## 当前状态

- `assembleDebug` 通过；16 项单元测试通过（编码识别、章节解析、分句、EPUB/DOCX 解析）。
- 尚未在真机完成端到端走查：视频渲染、TTS 发声、通知栏/蓝牙、抓取链路。
- 抓取依赖 YouTube 可访问；单次任务 8 分钟预算，未满池会按退避策略继续，单次下载失败不影响其他候选。

## 依赖与许可

| 依赖 | 许可 |
| --- | --- |
| AndroidX（Compose、Media3、Room、WorkManager、DataStore） | Apache-2.0 |
| Kotlin / kotlinx.coroutines | Apache-2.0 |
| youtubedl-android 0.18.1（含捆绑的 Python、QuickJS、yt-dlp、FFmpeg） | GPL-3.0（捆绑组件以各自上游许可为准） |

项目整体采用 GNU GPL v3.0（见 [LICENSE](LICENSE)）：依赖的 youtubedl-android 为 GPL-3.0，分发 APK 时须同时提供对应源码。
