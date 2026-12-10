# WMV3 / WMA2 软件解码

Only Player 从 MKV 的 VFW / ACM 轨道提取 WMV3 和 WMA2 所需参数，并通过 Media3 播放解码后的画面和 PCM。普通缩略图路径取不到画面时，本组件也可从 MKV 抽取 WMV3 缩略图。Nextlib 继续处理其他编码及字幕。

Gradle 使用 Android SDK 中的 NDK 28.2.13676358 和 CMake 3.22.1 编译 `arm64-v8a`、`x86_64`。Windows 使用 Git for Windows 自带的 Bash；Linux 和 macOS 使用系统 Bash。首次编译由 CMake 下载并按 SHA-256 校验 FFmpeg 源码，不需要预编译的第三方 JNI 库。

本组件使用 [FFmpeg 9.0.1](https://ffmpeg.org/releases/ffmpeg-9.0.1.tar.xz) 中的 `libavformat`、`libavcodec`、`libavutil`、`libswresample` 和 `libswscale`，仅启用 Matroska 解复用及 WMV3、WMA2 解码。FFmpeg 按 [LGPL 2.1 或更高版本](https://ffmpeg.org/legal.html)构建；上述源码包和本目录的构建脚本可用于重建及重新链接。发行包的开源许可清单包含对应源码链接与许可证全文，更新 FFmpeg 时同步维护 [`app/about-libraries`](../../../../../../app/about-libraries/)。

## 依赖升级检查

升级 Media3 或 Nextlib 时，先运行 `./gradlew --max-workers=12 :feature:player:checkWindowsMediaDependencies`。此检查也由 CI 执行，校验实际解析的 AAR 中 Matroska 提取器所用的反射字段和 `DrainingDecoder` 的接口签名。升级后同时核对应用的 R8 保留规则，并用 WMV3 / WMA2 MKV 验证出帧、seek 和 EOS 排空。
