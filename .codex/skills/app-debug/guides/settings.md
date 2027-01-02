# 设置指令

设置相关命令统一归在 `settings.*` 域：`settings.set` 写入确定状态，`settings.toggle` 只用于开关快速切换，`settings.action` 执行设置页里的清理、重置这类副作用动作。

本地媒体列表的视图、布局、排序、字段显示属于快捷设置，使用 `quick_settings.*`，见 [快捷设置指令](quick_settings.md)。

## set：写入确定状态

开关用 `--enabled true/false`，数字、固定选项和文字用 `--value <value>`；原有 `--extra enabled:b:true/false` 和 `--extra value:s:<value>` 同样支持。`player.control_slot` 需要同时给 `--extra name:s:<control>` 和 `--value <slot>`，`audio.equalizer_band` 同样要 `name` 填频段、`--extra value:i:<gain>` 填增益。

示例：`python <skill_dir>/scripts/run.py settings.set appearance.top_bar_style --value HYPER_OS_4 --device <device_id>`。其他设置的合法取值见下表，执行格式与返回规则见 [运行与截图](runtime.md)。

| method | arg | 作用 |
|---|---|---|
| `settings.set` | `appearance.theme` | 设置主题：`SYSTEM`/`OFF`/`ON` |
| `settings.set` | `appearance.language` | 设置应用语言，空字符串为系统默认 |
| `settings.set` | `appearance.dynamic_colors` | 设置动态取色开关 |
| `settings.set` | `appearance.title_long_press_home` | 设置长按本地或云端文件夹标题返回存储根目录；云端以当前服务器配置的根目录为准。单击标题展开路径树，不受此开关影响 |
| `settings.set` | `appearance.top_bar_style` | 设置顶栏样式：`STANDARD`（标准）/`HYPER_OS_4`（HyperOS 4 玻璃） |
| `settings.set` | `appearance.navigation_bar_style` | 设置底栏样式：`STANDARD`（标准）/`MIUIX`（Miuix 原生悬浮，仅图标）/`HYPER_OS_4`（HyperOS 4 玻璃） |
| `settings.set` | `appearance.hyperos_bottom_bar_width` | 设置 HyperOS 4 底栏宽度比例：`70..100`，默认 `100`；切换其他样式时保留数值 |
| `settings.set` | `appearance.hyperos_bottom_bar_height` | 设置 HyperOS 4 底栏最小高度：`54..88` dp，默认 `54`；字体放大时按内容增加实际高度 |
| `settings.set` | `appearance.top_bar_blur` | 设置顶部标题栏模糊开关 |
| `settings.set` | `appearance.navigation_bar_blur` | 设置底栏模糊开关；标准、悬浮和 HyperOS 4 样式生效，需 Android 13 及以上；切换到原生样式时保留设置 |
| `settings.set` | `appearance.predictive_back` | 设置预测性返回手势开关，重启应用后生效 |
| `settings.set` | `appearance.app_scale` | 设置全应用缩放：`0.8..1.2`，步进 `0.05`；保存后自动重建当前页面，`1.0` 恢复默认，保留系统字体倍率 |
| `settings.set` | `appearance.navigation_tabs` | `--value LOCAL,CLOUD,FAVORITES,PROFILE`；`PROFILE` 固定显示（默认末位、不可隐藏），其余从 `LOCAL,CLOUD,FAVORITES,HISTORY,PLAYLISTS` 选取，合计 2～5 项，不重复。移除启动页时优先回到 `LOCAL` 或首个可见页 |
| `settings.set` | `appearance.start_page` | `--value LOCAL`；只接受当前底栏中的页面，下次正常启动生效 |
| `settings.set` | `media.mark_last_played` | 设置标记最近播放媒体 |
| `settings.set` | `media.restore_last_played_in_folders` | 设置文件夹恢复最近播放 |
| `settings.set` | `media.ignore_nomedia` | 设置忽略 `.nomedia` |
| `settings.set` | `media.recycle_bin` | 设置回收站开关 |
| `settings.set` | `media.exclude_folder` | 添加/移除排除文件夹，`value` 为路径，`enabled` 控制添加或移除 |
| `settings.set` | `thumbnail.strategy` | 设置缩略图策略：`FIRST_FRAME`/`FRAME_AT_PERCENTAGE`/`HYBRID` |
| `settings.set` | `thumbnail.frame_position` | 设置缩略图帧位置：`0.0..1.0` |
| `settings.set` | `player.controller_timeout` | 设置控制栏自动隐藏：`disabled`/`15s`/`1m`、`custom_<秒数>` 或 `value:i:<秒数>` |
| `settings.set` | `player.controller_timeout_preset` | 设置控制栏自动隐藏预设：`DISABLED`/`FIFTEEN_SECONDS`/`ONE_MINUTE`/`CUSTOM` |
| `settings.set` | `player.controls_layout` | 设置控制栏样式：`CLASSIC`（经典底栏）/`CENTERED_MINIMAL`（居中极简通透） |
| `settings.set` | `player.centered_bottom_time_style` | 设置居中模式底栏时间样式：`STACKED`（双行堆叠）/`INLINE`（单行并排）/`SEEKBAR_SIDES`（进度条两侧） |
| `settings.set` | `player.centered_buffering_style` | 设置居中模式缓冲样式：`OUTER_RING`（外环包裹）/`REPLACE_ICON`（替换中心图标） |
| `settings.set` | `player.hide_single_video_skip_controls` | 设置单视频时是否隐藏居中上一项/下一项 |
| `settings.set` | `player.screen_orientation` | 设置播放器方向，支持 `AUTOMATIC`、`PORTRAIT_FIXED`（默认竖屏）、`LANDSCAPE_AUTO`、`LANDSCAPE`、`LANDSCAPE_REVERSE`、`VIDEO_ORIENTATION` |
| `settings.set` | `player.video_landscape_orientation` | 按视频方向播放时的横屏方向，`SENSOR` 跟随传感器，`LANDSCAPE` 顶部朝左，`REVERSE_LANDSCAPE` 顶部朝右 |
| `settings.set` | `player.remember_orientation` | 设置记住旋转方向 |
| `settings.set` | `player.resume` | 设置恢复播放：`YES`/`NO` |
| `settings.set` | `player.default_speed` | 设置默认播放速度：`0.2..4.0` |
| `settings.set` | `player.autoplay` | 设置自动播放 |
| `settings.set` | `player.smart_skip` | 设置跳过片头片尾全局总开关 |
| `settings.set` | `player.smart_skip_intro_ms` | 设置全局默认跳过片头时长（毫秒或 `90s`，`0..300000`） |
| `settings.set` | `player.smart_skip_outro_ms` | 设置全局默认跳过片尾时长（毫秒或 `90s`，`0..300000`） |
| `settings.set` | `player.pause_at_end_of_queue` | 设置播完最后一个视频时是否暂停 |
| `settings.set` | `player.auto_pip` | 设置自动进入画中画 |
| `settings.set` | `player.pip_mode` | 设置画中画样式：`NATIVE`/`CUSTOM` |
| `settings.set` | `player.custom_pip_style` | 设置自绘悬浮播放器样式：`DOCK_MORPH`（灵动伸缩托盘）/`MICRO_EXPAND_HUD`（双态微扩浮层）/`DETACHED_ISLAND`（分离悬浮胶囊）/`SPLIT_SHUTTER`（影院双翼开合） |
| `settings.set` | `player.background_play` | 设置后台播放 |
| `settings.set` | `player.remember_brightness` | 设置记住亮度 |
| `settings.set` | `player.volume_brightness_bar_style` | 设置音量与亮度调节条样式：`DEFAULT`（默认）/`MD3_EXPRESSIVE`（MD3 Expressive 波浪）/`MECHANICAL_DIAL`（边缘机械拨轮） |
| `settings.set` | `player.indicator_alpha` | 设置顶部与左右侧指示器背景不透明度：`0.0..1.0`（或 `0..100` 百分比），默认 `0.55` |
| `settings.set` | `player.control_slot` | 把播放器控件移到指定位置，`name` 为 `PlayerControl` 枚举名，`value` 为 `TOP_RIGHT`/`BOTTOM_RIGHT`/`MENU`/`HIDDEN`；角落控件超出当前方向的可见容量后可以横向滚动 |
| `settings.set` | `gesture.seek` | 设置滑动快进快退手势 |
| `settings.set` | `gesture.seek_preview_frame` | 设置拖动时预览目标帧 |
| `settings.set` | `gesture.seek_sensitivity` | 设置快进快退灵敏度 |
| `settings.set` | `gesture.brightness` | 设置亮度手势 |
| `settings.set` | `gesture.brightness_sensitivity` | 设置亮度手势灵敏度 |
| `settings.set` | `gesture.volume` | 设置音量手势 |
| `settings.set` | `gesture.volume_sensitivity` | 设置音量手势灵敏度 |
| `settings.set` | `gesture.double_tap` | 设置双击手势模式 |
| `settings.set` | `gesture.long_press` | 设置长按倍速手势 |
| `settings.set` | `gesture.long_press_variable_speed` | 设置长按变速 |
| `settings.set` | `gesture.long_press_speed` | 设置长按倍速速度 |
| `settings.set` | `gesture.zoom` | 设置缩放手势 |
| `settings.set` | `gesture.pan` | 设置平移手势 |
| `settings.set` | `gesture.seek_increment` | 设置跳转增量秒数 |
| `settings.set` | `decoder.priority` | 设置解码器优先级 |
| `settings.set` | `decoder.video_filters` | 设置视频滤镜总开关 |
| `settings.set` | `decoder.brightness` | 设置亮度滤镜值 |
| `settings.set` | `decoder.contrast` | 设置对比度滤镜值 |
| `settings.set` | `decoder.saturation` | 设置饱和度滤镜值 |
| `settings.set` | `decoder.hue` | 设置色相滤镜值 |
| `settings.set` | `decoder.gamma` | 设置 Gamma 滤镜值 |
| `settings.set` | `decoder.sharpening` | 设置锐化滤镜值 |
| `settings.set` | `audio.language` | 设置首选音频语言 |
| `settings.set` | `audio.require_focus` | 设置播放时是否抢占声音输出 |
| `settings.set` | `audio.pause_on_headset_disconnect` | 设置拔掉耳机后是否暂停 |
| `settings.set` | `audio.system_volume_panel` | 设置调音量时是否弹出系统音量面板 |
| `settings.set` | `audio.remember_volume` | 设置是否记住上次音量 |
| `settings.set` | `audio.remember_track` | 设置是否记住音轨 |
| `settings.set` | `audio.initial_volume_limit` | 设置刚开始播放时的最高音量 |
| `settings.set` | `audio.normalization` | 设置是否让忽大忽小的声音更平稳 |
| `settings.set` | `audio.boost` | 设置是否允许把音量放得更大 |
| `settings.set` | `audio.spatial` | 设置空间音频 |
| `settings.set` | `audio.equalizer` | 设置均衡器总开关 |
| `settings.set` | `audio.equalizer_band` | 设置单个频段增益，`name` 为 `AudioEqualizerBand` 枚举名或 `0..9` 频段下标，`value:i:` 为 `-12..12` 的 dB 值 |
| `settings.set` | `audio.equalizer_preset` | 应用内置均衡器预设，`value` 为 `FLAT`/`VOCAL`/`BASS_BOOST`/`TREBLE_BOOST`/`CINEMA`/`NIGHT`/`POP`/`ROCK`/`JAZZ`/`CLASSICAL`/`ELECTRONIC`/`ACOUSTIC` |
| `settings.set` | `subtitle.auto_load` | 设置字幕自动加载 |
| `settings.set` | `subtitle.remember_track` | 设置是否记住字幕 |
| `settings.set` | `subtitle.language` | 设置首选字幕语言 |
| `settings.set` | `subtitle.font` | 设置内置字幕字体，同时取消外部字体选择，保留已导入集合 |
| `settings.set` | `subtitle.bold` | 设置粗体字幕 |
| `settings.set` | `subtitle.size` | 设置字幕字号 |
| `settings.set` | `subtitle.background` | 设置字幕背景 |
| `settings.set` | `subtitle.embedded_styles` | 设置嵌入样式 |
| `settings.set` | `subtitle.encoding` | 设置字幕编码；空字符串为自动检测，界面用 `item_subtitle_encoding_auto` 选择 |
| `settings.set` | `subtitle.system_caption_style` | 设置系统字幕样式 |
| `settings.set` | `subtitle.color` | 设置字幕颜色 |
| `settings.set` | `subtitle.edge_style` | 设置字幕边缘样式 |
| `settings.set` | `subtitle.outline_thickness` | 设置普通字幕描边粗细 |
| `settings.set` | `subtitle.shadow_strength` | 设置普通字幕阴影强度 |
| `settings.set` | `subtitle.bottom_padding` | 设置字幕底部间距 |
| `settings.set` | `subtitle.scale` | 设置 ASS/PGS 字幕缩放：`0.5..3.0` |
| `settings.set` | `privacy.prevent_screenshots` | 设置防截图 |
| `settings.set` | `privacy.hide_in_recents` | 设置最近任务隐藏 |
| `settings.set` | `about.check_updates_on_startup` | 设置启动时检查更新 |
| `settings.set` | `about.update_channel` | 设置更新通道：`STABLE`/`TEST` |

## toggle：快速切换

`settings.toggle` 支持普通开关类 `settings.set` 目标；快捷设置字段开关改用 `quick_settings.set field.* --extra enabled:b:true/false`。

| method | arg | 作用 |
|---|---|---|
| `settings.toggle` | 开关类设置键 | 切换当前值，例如 `appearance.top_bar_blur`；需要确定状态时用 `settings.set --enabled true/false` |

## action：执行设置动作

这些命令也属于设置指令，归在 `clear`、`reset` 等独立动作，直接清理缓存、重置设置或清除资源，没有可复查的目标值。

| method | arg | 作用 |
|---|---|---|
| `settings.action` | `general.clear_thumbnail_cache` | 清除缩略图缓存 |
| `settings.action` | `general.clear_video_cache` | 清除缩略图、媒体列表快照、字幕转换和 MKV Cues seek 缓存，保留已下载字幕 |
| `settings.action` | `general.reset_settings` | 重置设置 |
| `settings.action` | `subtitle.clear_external_font` | 清除导入的外部字幕字体 |
| `settings.action` | `media.layout_scale_reset` | 重置文件夹与视频默认网格缩放为 `1.0`，保留目录覆盖 |
| `settings.action` | `player.reset_controls` | 把播放器控件编排恢复默认 |
| `settings.action` | `decoder.save_filter_preset` | 把当前滤镜参数保存为预设（value=名称） |
| `settings.action` | `decoder.apply_filter_preset` | 应用指定名称的滤镜预设（value=名称） |
| `settings.action` | `decoder.delete_filter_preset` | 删除指定名称的滤镜预设（value=名称） |
| `settings.action` | `audio.save_equalizer_preset` | 把当前均衡器曲线保存为预设（value=名称） |
| `settings.action` | `audio.apply_equalizer_preset` | 应用指定名称的均衡器预设（value=名称） |
| `settings.action` | `audio.delete_equalizer_preset` | 删除指定名称的均衡器预设（value=名称） |

新增 `settings.action` 指令时必须在本表追加用途说明。

字幕设置首页分为 `item_settings_subtitle_management` 与 `item_settings_subtitle_style`，与播放面板共用内容和偏好。管理内含目录、加载与搜索来源；样式内含字体集合和外观。新增可编排控件为 `SUBTITLE_STYLE`，原 `SUBTITLE` 对应字幕管理。字体清理动作清空导入集合并恢复系统字体选择。
