# 环境与证据

## 设备与构建约束

- 同时只运行一台模拟器（系统内存不足，用户关机后不要擅自多开）；折叠 AVD、平板宽屏等专用模拟器与主模拟器互斥，串行使用。物理设备在线时所有 adb 操作显式 `-s <serial>`，调试脚本链内 `--device` 不可混用。
- 主模拟器 `emulator-5554`（Pixel_7a）。大屏用 `wm size` 覆盖（记录后 reset）；折叠双显示须 google_apis 系统镜像的 `pixel_fold`（约 2.0GB，下载前确认磁盘与用户意愿）；generic `foldable_4_3` 为单显示，`emu fold` 只切姿态传感器。
- 构建用 JDK 26（`~/.gradle/jdks/eclipse_adoptium-26-amd64-windows.2`），`JAVA_HOME` 指向它并取消 `JDK_HOME`；`scripts/build.py` 需要 `pwsh`，先把已备好的 pwsh 垫片加入 PATH（垫片位置见构建脚本报错或本机 Temp 目录约定）。
- KSP 快照错误（`Number of loaded files in snapshots differs`）在核心模块类路径变化后常发于 feature/app 模块：删对应模块 `build` 目录后重建，不要改代码绕过。
- 测试媒体常驻设备 `/sdcard/Movies/M3Review/`（含 SRT+ASS 同名双字幕夹具），验收全程保留不删；被测录屏等验收产物用完删除并触发媒体库同步。

## 截图竞态

- `page.open` 后立即截图常落在导航完成前一页：导航命令后 sleep 2～3 秒再截，并在链尾核对图面页面确为目标页。
- 下拉刷新指示态：宿主侧后台慢速 `input swipe`（6～7 秒）拉动，2～4 秒时截图；起点避开列表项长按区（过慢会进入选择态）。
- Loading 圆形进度：首页/文件夹偏好缓存加载太快不可靠，用云端慢连接（加 10.255.255.1 未路由 FTP 服务器进浏览页）让加载态持续数秒。
- 布局切换、模式切换后同样等落位再截；swiftshader 帧率低，动效截图只作状态证据，时序结论必须用录屏。

## 结构取证

- 结构 dump 用 `~/.local/Temp/opencode/m3dump.py`（坐标按 420dpi 换算 dp），执行时带 `ANDROID_SERIAL=<serial>` 避免误取物理设备。
- dump 命令：`ANDROID_SERIAL=emulator-5554 python m3dump.py <截图同名>`，输出 XML 落到记录附件目录；用它核对 testTag 存在、节点 bounds、对话框按钮顺序与对齐。
- 关键控件落在隔离截图区时以 dump 的节点存在性 + 截图可见性双证；仅截图能见但 dump 无节点（如图标字体类）时在记录中注明取证方式。

## 动效时序（预测返回）

1. `settings.set appearance.predictive_back --enabled true` 后强停并重开应用才生效（启动时应用偏好）。
2. 到目标子页后设备内录屏：`screenrecord --size 540x1200 --time-limit 22 /sdcard/<name>.mp4` 后台启动，宿主慢滑左边缘 8 秒，拉完文件。
3. 用 `imageio_ffmpeg` 的 ffmpeg 以 5fps 抽帧，统计相邻帧差与到首/末帧距离估出的 progress；连续多帧单调变化且释放段含中间帧才可判为时序通过。拼图与统计 txt 一并存档，源 mp4 留记录目录、设备副本删。

## 本地云端服务

- 最小 WebDAV/FTP 服务脚本在 `%LOCALAPPDATA%\Temp\opencode\`（`webdav_server.py` / `ftp_server.py`，夹具在同目录 `webdav_root`）；无则按其接口重写最小只读服务。
- 服务器经调试命令 `cloud.server.add` 配置，加完用 `cloud.server.list` 核对；验证后 `cloud.server.clear` 清空并停服务进程、移除 adb reverse。
- URL 含分号的 SDK 包名经 cmd 传递时必须整体引号，否则被拆为多个包名。

## 现场恢复清单

- 应用设置还原默认：设计系统 MIUIX、颜色来源 SYSTEM、主题 SYSTEM、色板 TONAL_SPOT（Material3 语境）、控制器超时 custom_4、预测返回关、观看历史清空。
- 系统参数还原：`wm size/density reset`、字体 1.3 复位 1.0、locale 恢复（应用语言简体中文）、预测返回系统开关复位。
- 删除临时云服务器与本地服务进程，移除反向转发；删除验收录屏等产物在设备上的副本。
- 专用 AVD（如 FoldGenericTest）用完删 AVD 与 `.ini`；关闭模拟器（`adb emu kill`）并以 `adb devices` 确认；不保留半成品镜像目录。
- 工作区：`git status` 干净，改动按 commit 技能分开提交（功能修复与独立 lint 整理分开）；记录文件状态与 HEAD 一致。
