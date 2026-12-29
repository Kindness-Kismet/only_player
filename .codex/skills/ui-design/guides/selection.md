# 选择控件规范

应用内单选条目按集合规模与可变性统一在弹出菜单与选择对话框之间选型，共享实现位于 `core/ui/src/main/java/one/only/player/core/ui/components/`（`PopupMenuPreferenceItem.kt`、`AppPopupMenu.kt`、`PreferenceItem.kt`、`OptionsDialog.kt`）。

## 1. 控件选型阈值

| 选项特征 | 控件形态 | 共享入口 |
|---|---|---|
| 条目数 **≤ 7** 且集合**静态封闭**（枚举或运行时不可增删的固定列表） | 弹出菜单 | `PopupMenuPreferenceItem` / `AppPopupMenu` |
| 条目数 **> 7**，或集合**可动态增长**（系统语言/字符集、用户导入或自定义项、含行尾操作） | 选择对话框 | `OptionsDialog` / `AppDialog` |
| 选择对话框总条目数 **> 15** | 带固定搜索框的选择对话框 | `OptionsDialog` + `OptionsDialogSearchField` |

- 阈值集中定义于 `OptionsDialogDefaults.SEARCH_THRESHOLD = 15`，通过 `shouldShowOptionsSearch(itemCount)` 统一判断。
- 集合即使当前不足 8 项，只要允许用户新增条目或带行尾删除按钮（如字幕字体、均衡器预设、滤镜预设），一律使用对话框，避免菜单误触删除。

## 2. 单值状态右置（右侧当前值 / Trailing Value）

- 展示单一简洁当前值或状态（如选项名称、语言、编码、架构、版本、预设名、超时时长）的设置行，统一将当前值放在**标题行右侧（`value` 参数）**，与右侧指示箭头同行对齐；`summary` / `description` 仅用于解释性说明或副文本，避免无谓拉高行高。
- 右侧当前值使用 `body2`、`onSurfaceVariantActions`（禁用时降低透明度），单行显示、超出省略（`widthIn(max = 180.dp)`），防止挤压左侧标题。
- 右侧当前值与 `BarStyleIcons.ArrowUpDown`（或 `ArrowPreference` 右箭头）保持 Miuix 原生 `8.dp` 间距；`PreferenceTrailingValue` 不额外叠加 `end` 内边距，无箭头行直接贴齐行内边距 `16.dp`。

## 3. 弹出菜单交互与紧凑锚点

- 单选设置行优先复用 `PopupMenuPreferenceItem(title, value, menuItems)`，右侧显示 `value` 与紧凑上下箭头 `BarStyleIcons.ArrowUpDown`（`10.dp × 16.dp`，与 Miuix `rc02` / SRX 一致），与跳转子页或打开弹窗的右箭头区分。
- `HyperOS 4` 玻璃样式与默认样式统一复用 `c001apk`（Miuix `GlassDropdownPopup` / `GlassPopup`）动效：
  - 设置行 `PopupMenuPreferenceItem` 使用弧线展开动画（`arcBounds` / `arcPosition` 双速弹簧、`ARC_START_WIDTH = 0.69f`、`ARC_START_RATIO = 0.2f`、`4.dp → 24.dp`、展开 `50ms` 淡入、收起 `200ms` 淡出并模糊至 `30.dp`），锚定并覆盖右侧值区域；展开/收起期间右侧 `value` 与箭头通过 `GlassMotion.default()`（`damping = 0.95f`、`response = 0.35f`）联动 `4.dp` 柔焦模糊平滑淡出淡入（并设 `LayerOutsets` 防止模糊裁边），避免硬切或圆角后露出半截箭头。
  - 通用 `AppPopupMenu` / `AppPopupPanel` 使用边缘形变展开动画（`popupMorph`、`POPUP_START_WIDTH = 0.15f`、`POPUP_START_RATIO = 0.2f`、`4.dp → 24.dp`、`200ms`/`150ms` 淡入淡出及 `40px` 模糊）。
- 在 `AppDialog` 内打开 `AppPopupMenu` 时显式传入 `useWindowHost = true`（见 [对话框规范](dialog.md)）。
- 菜单项沿用稳定的 `testTag` 并正确标记 `isSelected`（当前生效项）。

## 4. 可搜索选择对话框

- 搜索框固定置于 `LazyColumn` 外侧上方（通过 `OptionsDialog(headerContent = ...)` 传入），不随列表滚动；与列表卡片保持 `12.dp` 间距。
- 输入框复用 `OptionsDialogSearchField`：单行输入、占位文案 `R.string.search_options`、左侧 `AppIcons.Search`、右侧仅在非空时显示 `32.dp` 圆形清除按钮（`18.dp` `AppIcons.Close`、`padding(end = 6.dp)`、`R.string.clear_search`）。
- 搜索词使用 `rememberSaveable` 保存，随对话框卸载自然清空；匹配逻辑统一调用 `matchesOptionSearch(query, ...)`，忽略大小写并同时匹配显示文本与编码关键词（如语言代码、字符集名）。
- 所有条目（含“无”、“自动检测”等默认选项）跟随搜索词正常过滤；无匹配结果时展示 `OptionsDialogEmptyState`（`R.string.no_results_found`），保留搜索框与底部 `DoneButton`。
- 双分组预设弹窗（内置 / 自定义）在搜索时隐藏无匹配项的分组卡片，两组均为空时展示空状态提示。

## 5. 适用边界与豁免

- 含复合表单或二级输入的弹窗不属于纯选项选择，保持 `AppDialog`。
- 页面内联单选列表（如缩略图策略）不属于弹层选择，按页面布局保留。

## 6. 核对清单

- [ ] 单一简洁当前值/状态统一置于行右侧（`value`），`summary` / `description` 仅承载解释性文案。
- [ ] 静态封闭且 ≤ 7 项的选项已使用 `PopupMenuPreferenceItem` / `AppPopupMenu`，默认与 `HyperOS 4` 样式均紧贴右侧触发区域（默认 `verticalMargin = 0.dp`，`HyperOS 4` 使用 `GlassPopup` 紧凑锚点）。
- [ ] > 7 项或可动态增长的选项使用对话框，且总条数 > 15 时通过 `shouldShowOptionsSearch` 自动显示固定搜索框。
- [ ] 搜索框支持关键词清除、代码/名称匹配、正常过滤全部条目及空结果提示，软键盘弹出时搜索框与底部按钮仍可见。
- [ ] 触发行、菜单项、搜索框与清除按钮均提供稳定 `testTag` 与多语言 `contentDescription`。
