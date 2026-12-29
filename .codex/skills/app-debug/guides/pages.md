# 页面指令

统一入口示例：`python <skill_dir>/scripts/run.py page.open settings.appearance --device <device_id>`。返回成功表示导航请求已受理；页面内容通过 UI 树和截图验证。

| method | arg | 作用 |
|---|---|---|
| `page.open` | `local` | 打开本地视频根页，浏览媒体库（默认首位与启动页） |
| `page.open` | `profile` | 打开资料页，查看存储细条、快捷入口、工具与右上角设置入口 |
| `page.open` | `search` | 打开媒体搜索页 |
| `page.open` | `recycle_bin` | 打开回收站页面 |
| `page.open` | `favorites` | 打开收藏夹页面 |
| `page.open` | `playlists` | 打开播放列表页面 |
| `page.open` | `history` | 打开观看历史页面 |
| `page.open` | `cloud` | 打开云端服务器首页；与本地、收藏、观看历史和播放列表相同，可见时选中对应标签，隐藏时打开独立页面 |
| `page.open` | `settings` | 打开独立设置页，返回来源页 |
| `page.open` | `settings.appearance` | 打开外观设置页 |
| `page.open` | `settings.navigation` | 打开外观下的自定义导航栏页面 |
| `page.open` | `settings.media_library` | 打开媒体库设置页 |
| `page.open` | `settings.folders` | 打开媒体文件夹管理页 |
| `page.open` | `settings.thumbnails` | 打开缩略图设置页 |
| `page.open` | `settings.player` | 打开播放器设置页 |
| `page.open` | `settings.player_controls` | 打开播放器自定义控件页 |
| `page.open` | `settings.gestures` | 打开手势设置页 |
| `page.open` | `settings.decoder` | 打开解码与视频处理设置页 |
| `page.open` | `settings.audio` | 打开音频设置页 |
| `page.open` | `settings.subtitle` | 打开字幕设置页 |
| `page.open` | `settings.mcp` | 打开 MCP 配置页 |
| `page.open` | `settings.general` | 打开通用设置页 |
| `page.open` | `settings.about` | 打开关于设置页 |
| `page.open` | `settings.libraries` | 打开开源库页面 |
| `page.open` | `settings.logs` | 打开日志页面 |
