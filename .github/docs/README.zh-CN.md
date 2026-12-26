<a id="only-player"></a>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/hero-banner-dark.zh-CN.webp">
    <img src="assets/hero-banner.zh-CN.webp" width="100%" alt="Only Player">
  </picture>
</p>

<p align="center">
  <b>纯粹而强大的 Android 本地与云端视频播放器</b><br>
  <sub>基于 Kotlin、Jetpack Compose、Miuix 与 Media3 · 支持 Android 11+、ASS 与在线字幕、10 段音效均衡及 WebDAV / SMB / FTP 直连</sub>
</p>

<p align="center">
  <a href="../../README.md"><img alt="English" src="https://img.shields.io/badge/Language-English-64748B?style=flat-square"></a>
  <a href="README.zh-CN.md"><img alt="简体中文" src="https://img.shields.io/badge/语言-简体中文-7C5CFF?style=flat-square"></a>
  <a href="https://github.com/Kindness-Kismet/only_player/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/Kindness-Kismet/only_player?style=flat-square&amp;color=7C5CFF&amp;label=Release&amp;logo=github&amp;logoColor=white"></a>
  <a href="#-下载安装"><img alt="Android 11+" src="https://img.shields.io/badge/Android-11%2B-7C5CFF?style=flat-square&amp;logo=android&amp;logoColor=white"></a>
  <a href="https://developer.android.com/media/media3"><img alt="Media3" src="https://img.shields.io/badge/Engine-Media3-7C5CFF?style=flat-square"></a>
  <a href="../../LICENSE"><img alt="License GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0-7C5CFF?style=flat-square"></a>
</p>

<p align="center">
  <a href="#-核心亮点">核心亮点</a> ｜ <a href="#-实机界面预览">界面预览</a> ｜ <a href="#-下载安装">下载安装</a> ｜ <a href="#-播放与手势控件">播放与手势</a> ｜ <a href="#-字幕与音画精调">字幕与音画</a> ｜ <a href="#-常见问题">常见问题</a> ｜ <a href="#-开发指南">开发指南</a> ｜ <a href="#-支持项目">支持项目</a>
</p>

---

## ✨ 核心亮点

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>📁 智能本地媒体库</h3>
      <p>支持<b>树形目录</b>、<b>文件夹</b>与<b>全部视频</b>三种视图，列表与网格布局均支持 <code>0.75×–1.50×</code> 卡片无级缩放及单目录独立快捷设置。内置全局搜索、播放历史、自定义播放列表、收藏夹、扫描白名单/排除目录、按需扫描 <code>.nomedia</code> 及媒体回收站。</p>
    </td>
    <td width="50%" valign="top">
      <h3>☁️ 云端与 NAS 原生直连</h3>
      <p>原生支持 <b>WebDAV</b>、<b>SMB</b> 与 <b>FTP</b> 远程服务器直连，可配置端口、路径、账号凭据与代理连接。支持远程视频缩略图加载、按标题/修改日期/大小/路径排序，以及单服务器快捷布局与播放进度记忆。</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🎬 影院级播放与自由编排 HUD</h3>
      <p>支持断点续播、同目录大小写无关自动连播、章节跳转、播放标记、睡眠定时、循环与随机播放、原生/自定义画中画、后台播放、环境流光（Ambience）与 SDR 精准色彩帧截图；<b>20+ 播放控件</b>可在四大槽位间自由拖拽编排。</p>
    </td>
    <td width="50%" valign="top">
      <h3>💬 专业字幕与字体工作台</h3>
      <p>完整支持 <b>ASS/SSA 特效渲染</b>、多字体及<b>整个字体文件夹导入</b>，播放途中边调样式边实时预览。内置 <b>OpenSubtitles</b>、<b>SubtitleCat</b> 与<b>自定义 HTTPS 字幕源</b>并发搜索，按语言、季集、年份智能排序并自动保存至记忆字幕目录。</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🎚 10 段均衡器与 6 维画面滤镜</h3>
      <p>配备 <b>10 段 DSP 音频均衡器</b>（<code>31 Hz – 16 kHz</code>，<code>±12 dB</code>）、人声/低音增强及自定义预设，支持最高 <b>200% 音量增益</b>、响度均衡与空间音频。支持亮度、对比度、饱和度、色相、伽马、锐化实时调节与预设保存，关闭滤镜时自动切回零开销硬件直出。</p>
    </td>
    <td width="50%" valign="top">
      <h3>✨ Miuix 流光界面、隐私与跨端迁移</h3>
      <p>采用 Miuix 与 Material 3 统一色板，支持浅色、深色与 Android 12+ 动态壁纸取色，配备 <b>HyperOS 4 悬浮实时模糊顶栏/底栏</b>、持久化全局界面缩放、防截屏与最近任务隐私遮罩、一键配置备份恢复及<b>正式版 / Beta</b> 双通道应用内更新。</p>
    </td>
  </tr>
</table>

---

## 📱 实机界面预览

<sub>[↑ 回到顶部](#only-player)</sub>

<table>
  <tr>
    <td width="25%" align="center" valign="top">
      <img src="assets/shot-library.zh-CN.webp" width="100%" alt="本地媒体库实机截图"><br>
      <sub><b>本地媒体库</b><br>目录树、视频缩略图与 HyperOS 4 悬浮底栏</sub>
    </td>
    <td width="25%" align="center" valign="top">
      <img src="assets/shot-quick-settings.zh-CN.webp" width="100%" alt="快捷设置面板实机截图"><br>
      <sub><b>快捷设置面板</b><br>浏览模式、列表/网格布局与多维排序</sub>
    </td>
    <td width="25%" align="center" valign="top">
      <img src="assets/shot-cloud.zh-CN.webp" width="100%" alt="深色云端服务器页面实机截图"><br>
      <sub><b>云端与 NAS（深色）</b><br>FTP / SMB / WebDAV 远程服务器直连</sub>
    </td>
    <td width="25%" align="center" valign="top">
      <img src="assets/shot-settings.zh-CN.webp" width="100%" alt="深色设置中心实机截图"><br>
      <sub><b>设置中心（深色）</b><br>Miuix 圆角卡片与全维度定制</sub>
    </td>
  </tr>
</table>

<details>
<summary><b>🎨 展开查看「外观与 HyperOS 4 顶栏/底栏样式定制」实机截图</b></summary>
<br>
<p align="center">
  <img src="assets/shot-appearance.zh-CN.webp" width="260" alt="外观与 HyperOS 4 导航栏定制截图">
</p>
</details>

### 三步快速上手

1. **授予媒体访问权限** —— 首次打开应用按提示授权存储访问，媒体同步服务会自动扫描本地视频并并行探测音视频流信息。
2. **整理视图或连接云端** —— 在首页**快捷设置**中切换树形目录/网格缩放与元数据字段，或在**云端**标签页添加家中的 **SMB / WebDAV / FTP** 服务器。
3. **随处即点即播** —— 点击任意本地或远程视频即可开播，也可在系统文件管理器或其他第三方应用中直接调用 Only Player 播放。

---

## 📦 下载安装

<sub>[↑ 回到顶部](#only-player)</sub>

### 获取安装包

前往 **[GitHub Releases（最新正式版）](https://github.com/Kindness-Kismet/only_player/releases/latest)** 下载已签名安装包。抢先体验构建在 **[全部发布版本](https://github.com/Kindness-Kismet/only_player/releases)** 中标记为预发布（Pre-release），正式版变更记录见 **[更新日志](../CHANGELOG.md)**。

| 设备架构 | 安装包文件名 | 适用设备说明 |
|---|---|---|
| **ARM64 手机与平板** *（推荐）* | `Only-Player_<version>_arm64-v8a.apk` | 主流 64 位骁龙、天玑、Tensor、Exynos、麒麟等 Android 设备 |
| **x86-64 设备与模拟器** | `Only-Player_<version>_x86_64.apk` | Chromebook 容器、桌面端 Android 子系统及 Android Studio 模拟器 |

### 系统要求

- **Android 11 及以上版本**（`API 30+`）。
- 与所下载安装包架构一致的 64 位 `arm64-v8a` 或 `x86_64` 处理器。

> [!TIP]
> 安装后可在 **设置 → 关于 → 检查更新** 中直接在应用内检测新版本，并随时在 **正式版（Stable）** 与 **测试版（Beta）** 更新通道之间切换。

---

## 🎬 播放与手势控件

<sub>[↑ 回到顶部](#only-player)</sub>

<table>
  <tr>
    <td width="50%" align="center" valign="top">
      <img src="assets/shot-player-hud.webp" width="100%" alt="宽屏播放 HUD 与双语 ASS 字幕实机截图"><br>
      <sub><b>宽屏影院播放 HUD</b> —— 双语 ASS 特效字幕渲染与角落快捷控件</sub>
    </td>
    <td width="50%" align="center" valign="top">
      <img src="assets/shot-player-menu.zh-CN.webp" width="100%" alt="Only Player 播放页半透明毛玻璃菜单抽屉实机截图"><br>
      <sub><b>毛玻璃菜单抽屉</b> —— 一键呼出 20+ 可自由编排的进阶播放工具</sub>
    </td>
  </tr>
</table>

<p align="center">
  <img src="assets/player-gestures.zh-CN.svg" width="100%" alt="Only Player 全屏触控手势与可自由编排播放控件布局">
</p>

### 全屏触控手势

| 手势操作 | 触控区域 | 功能与可配置项 |
|---|---|---|
| **纵向滑动** | 左侧 / 右侧 | 左侧调节屏幕亮度（支持亮度记忆），右侧调节播放器音量（开启增益后最高 `200%`），灵敏度独立可调 |
| **横向滑动** | 全屏画面 | 顺滑搜寻播放进度，可自定义跳转步长、滑动灵敏度及关键帧预览画面 |
| **双击屏幕** | 左 / 中 / 右 | 快退、播放/暂停、快进（可在设置中切换双击动作模式与跳转秒数） |
| **长按画面** | 全屏画面 | 按住临时倍速播放（默认 `2.0×`），或开启长按左右滑动无级变速（`0.2×–4.0×`） |
| **双指捏合与拖拽** | 全屏画面 | 无级画面缩放与平移定位，配合最佳适应、拉伸、裁切等画面比例模式 |

### 可自由编排的播放器 HUD

在 **设置 → 播放器 → 自定义控件** 中，返回、上一项、播放/暂停、下一项与菜单键保持固定锚点，其余 **20 余项功能控件**可自由分配并排序至四个槽位：

- **右上角与右下角槽位** —— 放置高频一键操作，如 *屏幕旋转（支持指定固定横屏方向）、播放列表、倍速、帧截图、画中画、环境流光、控件锁定、静音开关、画面镜像* 等。
- **更多菜单与隐藏槽位** —— 收纳进阶面板（*字幕管理、字幕样式、选择音轨、音效均衡器、视频滤镜、章节、播放标记、睡眠定时、解码器、后台播放、循环、随机*），或将不常用控件移入隐藏区保持界面纯粹。

---

## 🎚 字幕与音画精调

<sub>[↑ 回到顶部](#only-player)</sub>

<table>
  <tr>
    <td width="50%" align="center" valign="top">
      <img src="assets/shot-player-subtitles.zh-CN.webp" width="100%" alt="播放器内字幕管理面板实机截图"><br>
      <sub><b>字幕管理面板</b> —— 轨道切换、延迟/速度同步校准与常用字幕目录</sub>
    </td>
    <td width="50%" align="center" valign="top">
      <img src="assets/shot-player-subtitle-style.zh-CN.webp" width="100%" alt="播放器内字幕样式实时预览面板实机截图"><br>
      <sub><b>字幕样式实时预览</b> —— 样字实时预览、导入字体库、粗体与字号微调</sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center" valign="top">
      <img src="assets/shot-player-eq.zh-CN.webp" width="100%" alt="播放器内音效均衡器面板实机截图"><br>
      <sub><b>10 段音效均衡器</b> —— 声音预设、自定义曲线保存与多频段高级调节</sub>
    </td>
    <td width="50%" align="center" valign="top">
      <img src="assets/shot-player-filters.zh-CN.webp" width="100%" alt="播放器内 GPU 视频滤镜面板实机截图"><br>
      <sub><b>GPU 视频滤镜</b> —— 6 维色彩锐化调节、滤镜预设与零开销硬件直出</sub>
    </td>
  </tr>
</table>

### 字幕管理与实时样式预览

- **独立控件，配置互通** —— 字幕轨道管理与字幕外观样式拆分为两个可独立编排的播放面板，并与 **设置 → 字幕** 共用同一套持久化配置。
- **多源在线搜索与自定义 HTTPS 源** —— 同时检索 **OpenSubtitles**、**SubtitleCat** 以及用户配置的 **自定义 HTTPS 接口**，按首选语言、季集编号（`SxxExx`）、年份和片源文件名智能排序，并独立展示各来源搜索状态。
- **字幕目录记忆与无损操作** —— 记住用于打开、匹配和保存在线字幕的常用目录，支持重名文件处理策略；轨道详情展示完整文件名，支持保存、移除与撤销移除，始终保留原始字幕文件。
- **ASS 特效与多字体库** —— 完整渲染 ASS 内嵌特效，支持导入多款字体或**整个字体文件夹**，并在播放画面上实时预览字体、字号、缩放、粗体、颜色、背景、描边粗细、阴影强度与底部边距。

### 音频 DSP 与画面渲染管线

- **10 段均衡器与音量增强** —— 覆盖 `31 Hz` 至 `16 kHz` 10 个标准频段（`±12 dB`），内置原声、人声、低音增强及自定义预设，配合最高 `200%` 音量增益、响度均衡与空间音频。
- **6 维画面滤镜与硬件直出** —— 实时微调*亮度、对比度、饱和度、色相、伽马*与*锐化*并保存为命名预设；未启用滤镜时自动走零拷贝硬件直出管线，截图采用避免 SDR 发灰的精准 `PixelCopy` 路径。
- **配置备份与隐私边界** —— 通过 **设置 → 常规 → 备份设置** 一键导出或跨设备恢复全部应用与播放器配置。播放偏好与导入的字幕资源自动排除在 Android 云备份之外，错误日志自动脱敏并省略自定义源主机名与响应正文。

---

## ❓ 常见问题

<sub>[↑ 回到顶部](#only-player)</sub>

<details open>
<summary><b>为什么媒体库里缺少部分本地视频？</b></summary>
<br>

请先确认已授予媒体访问权限，并在 **设置 → 媒体库** 中检查“排除文件夹”或“扫描文件夹”配置后下拉刷新。包含 `.nomedia` 文件的目录及其子目录默认隐藏；如需展示，请在设置中开启 **忽略 .nomedia 文件** 并按系统提示授予所有文件访问权限。
</details>

<details>
<summary><b>视频无法播放、黑屏卡顿或没有声音怎么办？</b></summary>
<br>

先确认本地文件或远程共享目录仍可正常访问。若容器可打开但画面异常或无声（如部分高规格 HEVC/AV1 或多声道环绕音轨），可在 **设置 → 画面处理** 或播放菜单的**解码器**面板中，将解码器优先级在 *自动*、*优先设备（硬件解码）* 与 *优先应用（软件 / FFmpeg 解码）* 之间切换。
</details>

<details>
<summary><b>字幕出现乱码、时间不同步或 ASS 字体缺失怎么处理？</b></summary>
<br>

- **文字乱码**：在 **设置 → 字幕 → 文字编码** 中指定对应字符集（默认自动探测编码）。
- **时间不同步**：在播放器内的 **字幕同步** 面板中微调 **字幕延迟** 或 **字幕速度**。
- **ASS 样式或字体异常**：在字幕设置中导入所需的 `.ttf` / `.otf` 字体文件或整个字体文件夹，并确认已开启 **应用内嵌样式**。
</details>

<details>
<summary><b>如何直连播放家中 NAS 或电脑共享文件夹里的视频？</b></summary>
<br>

切换到底部导航栏的 **云端** 标签页（若已隐藏可在 **设置 → 外观** 中开启），点击右上角 **`+`（添加服务器）**，选择 **SMB**、**WebDAV** 或 **FTP** 协议，填入主机地址、端口、路径、账号密码（及可选代理）即可直接浏览和串流播放。
</details>

---

## 🛠 开发指南

<sub>[↑ 回到顶部](#only-player)</sub>

### 前置依赖

| 工具 | 版本与说明 |
|---|---|
| **JDK** | `26` —— 执行 `scripts/prebuild.py` 会自动下载便携版 Temurin JDK 26 至 `build/jdk/`，无需安装系统级 JDK |
| **Android SDK** | Android SDK Platform `37`（`compileSdk 37.2`，`minSdk 30`）；NDK 与 CMake 版本见[版本目录](../../gradle/libs.versions.toml)，通过 `local.properties`（`sdk.dir`）或 `ANDROID_HOME` 指定 |
| **Bash** | Windows 使用 Git for Windows，Linux 与 macOS 使用系统 Bash |
| **Python** | `3.10+`，用于执行环境准备与安装包构建脚本 |
| **Gradle** | 使用仓库自带的 Gradle Wrapper（`./gradlew` / `gradlew.bat`） |

```bash
git clone https://github.com/Kindness-Kismet/only_player.git
cd only_player
python scripts/prebuild.py
```

`prebuild.py` 会自动补齐缺失的 Gradle 包装器文件、按当前系统架构下载便携版 **JDK 26** 到 `build/jdk/`，并校验 Android SDK 路径（`--force` 可重新下载替换便携 JDK，`-v` / `--verbose` 打印下载地址与探测路径）。使用 Android Studio 打开项目时，将 Gradle JDK 指向 `26` 并执行同步即可。首次原生构建会自动下载并校验用于 WMV3 / WMA2 解码的 [FFmpeg 源码](../../feature/player/src/main/cpp/windows_media/README.md)。

### 架构设计

<p align="center">
  <img src="assets/architecture.zh-CN.svg" width="100%" alt="Only Player 多模块分层架构与单向数据流图">
</p>

工程采用严格的**多模块分层架构**与**单向数据流（UDF）**：

| 模块 | 核心职责 |
|---|---|
| `app` | Application、[MainActivity](../../app/src/main/java/one/only/player/MainActivity.kt)、根导航图、Hilt 依赖组装及独立 `:crash` 崩溃恢复进程 |
| `feature/videopicker` | 本地媒体库浏览、全局搜索、播放历史、播放列表、收藏夹、WebDAV/SMB/FTP 云端浏览与快捷设置 |
| `feature/player` | `PlayerActivity`（`singleTask`）、`PlayerService` 后台播放会话、手势与控件编排、ASS/在线字幕、10 段均衡器与画面滤镜 |
| `feature/settings` | 外观、媒体库、播放器、控件编排、手势、解码器、音频、字幕、常规备份与关于等设置页面 |
| `core/domain` | Use Case 业务编排与跨数据源规则组合 |
| `core/data` | Repository 接口、Hilt 绑定、实现类与 Entity/Model 映射器 |
| `core/media` | MediaStore 与文件系统扫描、增量同步及并行音视频流探测 |
| `core/database` | Room 数据库（`v15`）、DAO、Entity、Schema 快照与 `NOCASE` 大小写无关路径索引 |
| `core/datastore` | 应用与播放器偏好的 DataStore 数据源及 JSON 序列化器 |
| `core/ui` | Miuix 与 Material 3 共享 Compose 组件、主题色板、图标与多语言字符串资源（简中、繁中、英文） |
| `core/model` | 纯 Kotlin 领域模型、模型不变量、序列化与保留原写法/折叠大小写比较的 `StoragePath`（零 Android 与 IO 依赖） |
| `core/common` | 统一脱敏 `Logger`、`FileLogStore` 日志存储、协程调度器、应用级作用域与平台扩展 |
| `scripts` | `prebuild.py`、`build.py`、启动图标矢量生成、并发额度控制与技能镜像同步工具 |

### 编码规范

- **分层与并发边界** —— 文件与网络 IO 归属 Repository 或功能内辅助类并使用注入调度器；业务逻辑收敛于 Use Case；页面通过 ViewModel 暴露不可变 `StateFlow` / `DataState<T>`。功能模块之间不直接依赖彼此。
- **外部存储路径语义** —— `/storage/emulated/0` 路径统一使用 `StoragePath`（边界先 `canonicalPathOrSelf()` 再 `StoragePath.of()`）：相等、前缀与包含判断使用类型能力，访问文件、写入数据库与界面展示使用 `.value`。
- **代码风格与可定位控件** —— 使用显式导入、多行列表尾随逗号与扁平卫语句；所有可交互 Compose 控件须提供稳定的 `Modifier.testTag()` 或 `contentDescription`。

完整架构边界与持续代码约束请参阅 **[AGENTS.md](../../AGENTS.md)**。

### 编译与验证

**构建调试版或发布版安装包**（首次构建前先执行一次 `python scripts/prebuild.py`）：

```bash
python scripts/build.py build-apk --abi arm64-v8a --build-type debug --jobs 12
```

| 参数 | 可选值与作用 |
|---|---|
| `--abi` | `arm64-v8a` 或 `x86_64`；省略时同时构建两种支持架构 |
| `--build-type` | `debug`、`release` *（默认，需配置签名环境变量）* 或 `release-with-debug-signing` *（使用调试签名本地验证 R8/压缩优化）* |
| `--jobs` | Gradle 并行工作线程数 `1–64` *（默认 `12`）* |
| `--clean` | 构建前清理 `build/apk/` 下旧的 `.apk` 产物 |
| `-v`, `--verbose` | 输出完整调用命令与详细的 Gradle 编译日志 |

构建完成后安装包统一收纳至 `build/apk/`：

- **发布版**：`Only-Player_<version>_<abi>.apk`
- **调试版**：`Only-Player_<version>_<abi>_debug.apk`
- **使用调试密钥签名的发布版**：`Only-Player_<version>_<abi>_release-with-debug-signing.apk`

**代码格式化与静态检查** *（分两步串行执行，避免边改边查）*：

```bash
./gradlew --max-workers=12 ktlintFormat
./gradlew --max-workers=12 ktlintCheck
```

**涉及构建或运行逻辑变更时综合验证**：

```bash
./gradlew --max-workers=12 ktlintCheck test assembleDebug --warning-mode=all
```

除命令退出码外，还需核对各模块 `build/reports/tests/` 下的实际测试报告（`NO-SOURCE` 不计作测试通过）；涉及播放行为时需在真机或模拟器上实测，设备仪器测试使用 `./gradlew connectedAndroidTest`。纯文档改动无需执行格式化、测试或构建。

### 发布通道

```mermaid
flowchart LR
    PR["功能 / 修复 PR"] --> BETA["beta 分支"]
    BETA --> TEST["test.yaml<br/>ktlint 与技能镜像检查"]
    TEST -->|检测到产品代码变更| PUB_BETA["publish-beta.yaml<br/>签名构建 Beta 预发布包"]
    BETA -->|更新版本号与 CHANGELOG| MAIN["晋升合并 beta → main"]
    MAIN -->|检测到 versionName 变更| PUB_MAIN["publish.yaml<br/>签名发布正式版并打 beta-base 标签"]
```

| 通道 | 分支 | 工作流与触发机制 |
|---|---|---|
| **Beta** | `beta` | [test.yaml](../workflows/test.yaml) 完成格式与镜像校验后，若检测到相对上一基线标签存在产品变更则自动触发 [publish-beta.yaml](../workflows/publish-beta.yaml)（亦支持手动运行） |
| **正式版** | `main` | 当 `app/build.gradle.kts` 中的 `versionName` 变更（或在 `main` 上手动触发）时，[publish.yaml](../workflows/publish.yaml) 构建已签名的双架构正式版 APK 并发布至 GitHub Releases |

发布正式版时，先在 `beta` 分支更新版本号与 [更新日志](../CHANGELOG.md)，再通过合并请求将 `beta` 晋升合并至 `main`。

---

## 📋 贡献规范

<sub>[↑ 回到顶部](#only-player)</sub>

- **目标分支** —— 所有功能开发与问题修复 PR 均以 **`beta`** 为目标分支；仅在晋升正式版时将 **`beta` 合并到 `main`**。
- **提交与 PR 规范** —— 提交标题采用英文 `type(scope): summary` 格式，提交说明及 PR 标题、正文均使用英文，按来源与目标分支的最终差异如实描述背景问题、最终行为与实际验证结果。详见 [commit](../../.codex/skills/commit/SKILL.md) 与 [pull-request](../../.codex/skills/pull-request/SKILL.md) 技能说明。
- **技能镜像同步** —— 修改助手技能时以 `.codex/skills` 为唯一主源，修改后执行 `python scripts/build_support/sync_skills.py --sync`，再运行 `--check` 校验 `.claude/skills` 镜像一致性。

| 检查项 | 规范要求 |
|---|---|
| **改动范围** | 每次提交对应单一完整逻辑目标，不混入无关改动 |
| **架构边界** | 严格遵守单向模块依赖与 [AGENTS.md](../../AGENTS.md) 中的代码约束 |
| **界面可定位性** | 新增可交互 Compose 控件须提供稳定的 `testTag` 或 `contentDescription` |
| **验证证据** | 按实际受影响范围执行检查与测试，并如实报告结果 |
| **双语文档同步** | 修改共同公开信息时，同步维护 `README.md` 与 `.github/docs/README.zh-CN.md` |

---

## 📄 许可证

<sub>[↑ 回到顶部](#only-player)</sub>

Only Player 基于 **[GNU 通用公共许可证第 3 版（GPLv3）](../../LICENSE)** 开源发布。项目中引用的第三方开源组件仍遵循其各自的许可证条款。

---

## 🤝 致谢

<sub>[↑ 回到顶部](#only-player)</sub>

Only Player 延续自 **[Next Player](https://github.com/anilbeesetti/nextplayer)**。衷心感谢原项目作者与所有上游贡献者，以及 **Jetpack Media3**、**Jetpack Compose**、**Miuix** 与 **nextlib** 社区提供的基础能力与持续维护。

---

## 💜 支持项目

<sub>[↑ 回到顶部](#only-player)</sub>

如果 Only Player 为你的日常观影带来了更好的体验，欢迎通过爱发电支持项目的持续开发与日常模型调用开销。捐赠完全自愿，所有功能对所有用户完全免费开放。

<div align="center">

<a href="https://github.com/KiritoXDone">
  <img src="https://avatars.githubusercontent.com/u/58523182?v=4&amp;s=192" width="88" height="88" alt="KiritoXDone">
</a>

**[KiritoXDone](https://github.com/KiritoXDone)**

[![通过爱发电支持](https://img.shields.io/badge/爱发电-支持%20Only%20Player-946CE6?style=for-the-badge&logo=heart&logoColor=white)](https://afdian.com/a/KiritoXD)

</div>
