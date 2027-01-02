# 播放器指令

播放器指令统一使用 `player.<action>`。时间可以写毫秒数字，也可以写 `1500ms`、`15s`、`2m`。

数值范围：
- `seek_to`：`0` 到当前视频总时长。
- `seek_by`：负数后退，正数前进，最终会停在 `0` 到当前视频总时长之间。
- `long_press_speed` 的 `value`：`0.2..4.0`。
- `long_press_speed` 的 `duration_ms`：至少 `1ms`，建议控制在 `2500ms` 以内。
- `shuffle` 的 `enabled`：`true` 或 `false`，省略时切换当前状态。
- `loop` 的 `value`：`off`、`one`、`all`，省略时切换到下一个模式。

| method | arg | 作用 |
|---|---|---|
| `player.play` | 空 | 开始播放 |
| `player.pause` | 空 | 暂停播放 |
| `player.toggle_play_pause` | 空 | 切换播放和暂停 |
| `player.previous` | 空 | 播放上一个视频 |
| `player.next` | 空 | 播放下一个视频 |
| `player.seek_to` | 时间 | 连接播放器服务执行跳转，并等待位置落稳；也可用 `value` 填时间 |
| `player.seek_by` | 时间 | 连接播放器服务按指定时间前进或后退，并等待位置落稳；也可用 `value` 填正数或负数时间 |
| `player.stress_seek` | 次数 | 在拖动预览模式下快速往返 seek；`value:s:` 填次数（默认 100），`interval_ms:s:` 填间隔毫秒（默认 120），总时长最多 15 秒；返回后检查画面、状态及错误日志 |
| `player.long_press_speed` | 倍速 | 临时倍速一段时间，也可用 `value` 填倍速，`duration_ms` 填持续时间 |
| `player.stop` | 空 | 停止播放 |
| `player.shuffle` | 空 | 设置或切换随机播放，`enabled` 可选 |
| `player.loop` | 模式 | 设置或切换循环模式，`arg` 或 `value` 可填 `off`/`one`/`all` |
| `player.rotate` | 空 | 触发旋转按钮 |
| `player.toggle_ambience` | 空 | 打开或关闭氛围模式 |
| `player.toggle_mirror` | 空 | 打开或关闭视频镜像 |
| `player.show_controls` | 空 | 显示播放器控制器 |
| `player.hide_controls` | 空 | 隐藏播放器控制器 |
| `player.buffering_preview` | 空 | 预览或关闭播放器缓冲指示器（`--enabled true\|false`，省略时切换） |
| `player.show_playlist` | 空 | 打开播放列表面板 |
| `player.show_speed` | 空 | 打开播放速度面板 |
| `player.show_audio` | 空 | 打开音频轨道面板 |
| `player.audio.add` | 路径/URI | 为当前视频挂载外挂音频轨并等待选中；`arg` 或 `value` 为本地文件路径或 URI，可选 `--extra label:s:<显示名>` |
| `player.audio.remove` | 路径/URI/ID | 移除当前视频已挂载的外挂音频轨并等待轨道刷新 |
| `player.show_subtitle` | 空 | 打开字幕管理面板 |
| `player.show_subtitle_style` | 空 | 打开独立字幕样式面板 |
| `player.subtitle.save` | 轨道索引 | 按从 0 开始的字幕轨道索引打开“字幕另存为”系统文件选择器；也可用 `value`，仅支持已添加的外部字幕。返回成功表示请求已受理，文件选择、保存结果和文件内容须另行核对 |
| `player.lock` | 空 | 锁定播放器控制按钮 |
| `player.unlock` | 空 | 解锁播放器控制按钮 |
| `player.toggle_lock` | 空 | 切换控制按钮锁定状态 |
| `player.cycle_scale` | 空 | 切换下一个画面缩放方式 |
| `player.show_scale` | 空 | 打开画面缩放面板 |
| `player.show_decoder` | 空 | 打开解码器选择框 |
| `player.show_video_filters` | 空 | 打开视频滤镜面板 |
| `player.show_audio_equalizer` | 空 | 打开均衡器面板 |
| `player.pip` | 空 | 进入画中画，没权限时打开系统设置 |
| `player.screenshot` | 空 | 触发播放器截图按钮 |
| `player.background` | 空 | 触发后台播放按钮 |
| `player.show_sleep_timer` | 空 | 打开睡眠定时选择框 |
| `player.show_marks` | 空 | 打开播放标记面板 |
| `player.show_chapters` | 空 | 打开章节面板，当前视频没有章节时显示空状态 |
| `player.chapter.seek` | 索引 | 按从 0 开始的章节索引跳转，并等待位置稳定 |
| `player.chapter.next` | 空 | 跳转到下一章，并等待位置稳定 |
| `player.chapter.previous` | 空 | 跳转到上一章，并等待位置稳定 |
| `player.chapter.swipe_next` | 空 | 走真实双指左滑的界面路径切到下一章，并显示章节反馈 |
| `player.chapter.swipe_previous` | 空 | 走真实双指右滑的界面路径切到上一章，并显示章节反馈 |
| `player.mark.add` | 空 | 按当前播放位置添加播放标记 |
| `player.mark.list` | 空 | 返回当前媒体播放标记，`value` 形如 `id@positionMs|id@positionMs` |
| `player.mark.seek` | id/时间 | 跳转到播放标记；`id` 可填标记 id，`arg` 或 `value` 可填标记 id 或毫秒位置 |
| `player.mark.delete` | id | 删除播放标记；`id` 或 `value` 可填标记 id，省略时删除第一条 |
| `player.show_menu` | 空 | 打开播放器一级菜单 |
| `player.menu_back` | 空 | 在播放器菜单中回到上一级 |
| `player.stress_pan_zoom` | 空 | 连续触发 zoom 与 pan；`value` 填循环次数，`interval_ms` 填间隔 |
| `player.panel_resize` | 尺寸 | 缩放播放器悬浮面板；`arg` 或 `value` 可填 `max`/`min`/`default`/`height_max`/`width_max`，成功后 `value` 返回当前布局快照 |
| `player.panel_move` | 位置 | 移动播放器悬浮面板；`arg` 或 `value` 可填 `center`/`default`，成功后 `value` 返回当前布局快照 |
| `player.panel_state` | 空 | 读取悬浮面板布局快照，`value` 形如 `w=360,h=720,x=24,y=80,...` |
| `player.ab_loop.enable` | 空 | 以当前播放位置初始化并开启区间循环，返回状态快照 |
| `player.ab_loop.disable` | 空 | 关闭区间循环并返回状态快照 |
| `player.ab_loop.set` | 参数串 | 设置区间循环参数，`value` 形如 `start=5000,end=10000,collapsed=false` |
| `player.ab_loop.state` | 空 | 读取区间循环状态快照，`value` 形如 `active=true,startMs=...,endMs=...,activeEnd=...,iteration=...,collapsed=...,positionMs=...,isPlaying=...,dragging=...` |
| `player.ab_loop.collapse` | 布尔值 | 切换或指定区间循环折叠态（`true`/`false`，省略则翻转；`true` 同步确认并收起） |
| `player.show_smart_skip` | 空 | 打开智能跳过面板并返回状态快照 |
| `player.smart_skip.state` | 空 | 读取跳过片头片尾状态快照，`value` 含 `enabled`/`globalEnabled`/`folder`/`ruleIntroMs`/`ruleOutroMs`/`globalIntroMs`/`globalOutroMs`/`sessionOverride`/`intro`/`introSource`/`outro`/`outroSource`/`introSuppressed`/`outroSuppressed`/`undoKind` 等字段 |
| `player.smart_skip.set_folder` | 参数串 | 设置或清除当前文件夹默认片头片尾时长，`value` 形如 `intro=20000,outro=20000` 或 `clear` |
| `player.smart_skip.undo` | 空 | 撤销最近一次自动跳过并抑制本集该段再次触发 |
| `player.smart_skip.set_session` | 参数串 | 设置或清除仅当前播放会话生效的片头片尾时长，`value` 形如 `intro=20000,outro=20000` 或 `clear` |
| `player.back` | 空 | 退出播放器并结束当前播放 |
| `player.state` | 空 | 读取播放器完整状态，返回播放进度、来源、缓冲、错误及卡顿统计；同时返回 `queue_size`、`current_media_index`、`current_media_title`、`subtitle_track_count`、`selected_subtitle_index`、`selected_subtitle_id`、`selected_subtitle_label`、`audio_track_count`、`selected_audio_index`、`selected_audio_id`、`selected_audio_label`。轨道索引从 0 开始，未选中为 -1；选中标识用于核对重开或轨道重排后的字幕与音轨身份 |
| `player.position` | 空 | 读取当前位置，返回 `current_position_ms` |
| `player.duration` | 空 | 读取总时长，返回 `media_duration_ms` |
| `player.cues` | 空 | 读取当前字幕 cue 数量和文本 |
| `player.video_format` | 空 | 读取 decoder、尺寸、色彩、HDR 判定和 video effects 状态 |
| `player.chapters` | 空 | 读取章节数量和列表；`message` 中每项格式为 `index@startMs@endMs@title` |

播放、暂停、上一集、下一集、跳转、长按倍速、随机播放和循环模式会直接连到播放器服务；面板和界面按钮需要播放器页面正在前台。区间循环由播放服务持有。启用或编辑完成时，当前进度到达或超过 B 则立即回到 A；当前进度在 A 前或区间内时继续原进度，保留播放或暂停状态。A/B 手柄拖动过程仅调整边界，松手后判断位置；进度条用于跳转，更换视频时清除区间。

播放列表与字幕记忆验收先调用 `player.state` 核对队列数量和选中字幕，再通过 `player.show_playlist` 或 `player.show_subtitle` 检查控件。示例：`python <skill_dir>/scripts/run.py player.show_subtitle --device <device_id> + player.state + player.cues`。字幕选择按稳定标识保存；从系统选择器添加字幕后，重开视频、切换队列再返回和停用字幕都应分别核对。

字幕管理与样式的 `btn_menu_back` 返回播放器菜单，子页返回其上级；右上关闭直接回到画面。字幕管理中 `btn_add_subtitle` 进入本地文件、在线链接和在线搜索，`btn_subtitle_sync` 进入当前字幕的延迟与速度，`btn_subtitle_directory` 设置 SAF 字幕目录，`btn_subtitle_loading` 配置加载规则。

字幕样式中 `btn_subtitle_fonts` 进入字体选择，`btn_subtitle_font_library` 进入增量字体管理。`btn_import_subtitle_fonts` 与 `btn_import_subtitle_font_directory` 打开系统选择器；导入后须检查原字体仍在、当前选择与重启持久化。`btn_subtitle_preview_screen` 临时隐藏面板，`btn_return_subtitle_style` 恢复原页面和滚动位置。最小面板省去固定样字区；图片字幕提供缩放。

字幕列表行尾的 `btn_subtitle_details_<index>` 打开同一悬浮窗内的 `panel_subtitle_details`，保持当前选择；`text_subtitle_details_name` 显示完整名称。已添加的外挂字幕提供 `btn_save_subtitle_library`（默认目录）、`btn_save_subtitle`（另存为）和 `btn_remove_subtitle`，其他轨道只显示详情；`btn_menu_back` 返回列表。选择 `item_subtitle_<index>` 后收起面板，移除成功或视频切换导致详情目标失效时返回列表。`btn_undo_subtitle_remove` 恢复当前视频最近移除的字幕，源文件始终保留。

来源页保留现有提供方，`btn_add_subtitle_source` 配置 HTTPS GET 地址及 JSON 字段映射；`{name}` 替换搜索词，字段路径支持对象和数组下标。`status_online_subtitle_custom_<id>` 显示各自定义来源状态；关闭全部内置来源后仍可搜索启用的自定义来源。

验证字幕效果时，必须让播放器处在字幕应该出现的时间点。可以播放到对应时间，也可以用 `seek_to` 跳过去；需要固定画面看清字幕时，再按实际情况暂停。

截图前优先用 `player.hide_controls` 隐藏控制器；需要观察控制器时优先用 `player.show_controls` 显示，此时以控制器验收为目标。
