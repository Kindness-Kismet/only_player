# WMV3 / WMA2 软件解码

Only Player 从 MKV 的 VFW / ACM 轨道提取 WMV3 和 WMA2 所需参数，并通过 Media3 播放解码后的画面和 PCM。只有这两种编码使用本组件。Nextlib 继续处理其他编码及字幕。

Gradle 使用 Android SDK 中的 NDK 28.2.13676358 和 CMake 3.22.1 编译 `arm64-v8a`、`x86_64`。Windows 使用 Git for Windows 自带的 Bash；Linux 和 macOS 使用系统 Bash。首次编译由 CMake 下载并按 SHA-256 校验 FFmpeg 源码，不需要预编译的第三方 JNI 库。

本组件使用 [FFmpeg 9.0.1](https://ffmpeg.org/releases/ffmpeg-9.0.1.tar.xz) 中的 `libavcodec`、`libavutil`、`libswresample` 和 `libswscale`。FFmpeg 按 [LGPL 2.1 或更高版本](https://ffmpeg.org/legal.html)构建；上述源码包和本目录的构建脚本可用于重建及重新链接。
