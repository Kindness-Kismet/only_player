# 对话框规范

应用内弹窗统一通过 `core/ui` 的 `AppDialog`（配合 `AppDialogHost` 管理退出动效）构建，保持与 Miuix `WindowDialog` 一致的视觉层级与操作密度。

## 1. 标题栏与居中对齐

- 标题**必须居中**，禁止左对齐或因右侧加入按钮而偏移视觉中心。
- 字体固定沿用 `MiuixTheme.textStyles.title4`、`FontWeight.Medium`、`MiuixTheme.colorScheme.onSurface`，最多 2 行，超出使用 `TextOverflow.Ellipsis`。
- 无右上角扩展操作时，不传 `titleAction`，由 `WindowDialog(title = title)` 原生渲染居中标题。
- 有右上角扩展操作时，通过 `AppDialog(titleAction = { ... })` 渲染自定义标题栏，量化布局如下：

| 项 | 量化要求 |
|---|---|
| 标题栏容器 | `Box(Modifier.fillMaxWidth().padding(bottom = 12.dp))` |
| 标题位置 | `Modifier.align(Alignment.Center).padding(horizontal = 44.dp)`，`textAlign = TextAlign.Center` |
| 右上角操作锚点 | `Modifier.align(Alignment.CenterEnd)` |
| 标题与图标最小间隙 | 左右各 `44.dp` 对称留白减去 `36.dp` 按钮宽度，保证 `8.dp` 水平安全间距 |

## 2. 底部按钮数量上限

- 对话框底部**最多允许 2 个按钮**（如 `取消` + `确定`、`取消` + `复制`、`暂不更新` + `前往更新`），通过 `dismissButton` 与 `confirmButton` 等宽均分（间距 `12.dp`，距内容区顶部 `12.dp`）。
- 单按钮确认类弹窗（如纯信息展示）仅保留 `confirmButton`。
- **禁止**在底部追加第 3 个按钮，也**禁止**在内容区表单下方另挂一排独立操作按钮（如“随机生成”“清除”等）。
- 按钮语义：主动作使用 `DoneButton` 或 `ButtonDefaults.textButtonColorsPrimary()`，次动作使用 `CancelButton`。

## 3. 右上角扩展操作（`titleAction`）

所有超出底部 2 个按钮名额的辅助操作或危险操作（如随机生成、删除、重置、更多设置），统一收归标题栏右上角 `titleAction`，且**仅以纯图标形式呈现**（不使用带文字的胶囊按钮）。

### 3.1 单个扩展操作（1 项）

直接显示单个圆形纯图标按钮：

| 项 | 量化要求 |
|---|---|
| 按钮容器尺寸 | `36.dp × 36.dp`，`CircleShape` |
| 图标尺寸 | `19.dp`，居中显示 |
| 常规 / 生成类配色 | 图标 `MiuixTheme.colorScheme.primary`，底色 `primary.copy(alpha = 0.14f)`（如 `AppIcons.Magic`） |
| 破坏性操作配色 | 图标 `#EF4444`，底色 `#EF4444` 14% 透明度（如 `AppIcons.Delete`） |
| 交互与无障碍 | 声明 `Role.Button`、稳定 `testTag` 与多语言 `contentDescription` |

### 3.2 多个扩展操作（2 项及以上）

- **禁止**在右上角横向并排堆放 2 个及以上图标按钮。
- 统一折叠为单个 `36.dp × 36.dp`、`CircleShape` 纯图标触发按钮：
  - 图标使用 `AppIcons.MoreVert`（`19.dp`），图标色 `MiuixTheme.colorScheme.onSurface`，底色 `MiuixTheme.colorScheme.onBackground.copy(alpha = 0.08f)`。
- 点击后使用共享组件 `AppPopupMenu` 以弹出菜单形式展示全部扩展操作：
  - 触发按钮与 `AppPopupMenu` 必须置于同一个父 `Box` 中，确保锚点坐标准确对齐右上角。
  - 在 `AppDialog` 内调用 `AppPopupMenu` 时，**必须**显式传入 **`useWindowHost = true`**，避免 HyperOS 4 样式菜单被当前 Dialog 窗口裁切或遮挡。
  - 普通操作与破坏性操作（如删除、清空）通过 `groups` 分组隔离，破坏性操作置于末组，由 `AppPopupMenu` 自动插入分组分隔线。
  - 每个 `AppPopupMenuItem` 提供清晰文案、对应图标（可选）与稳定 `testTag`。

## 4. 内容区与输入框辅助动作

- 表单或长文本内容区使用 `heightIn(max = AppDialogDefaults.contentMaxHeight)`（`420.dp`）并启用垂直滚动，避免在矮屏或软键盘弹出时挤出底部按钮。
- 输入框的一键清除动作不占用底部或右上角名额，统一收进 `TextField` 的 `trailingIcon`：仅在文本非空时展示，使用 `32.dp` 按钮、`18.dp` `AppIcons.Close`、`padding(end = 6.dp)`。

## 5. 核对清单

- [ ] 标题严格居中，且左右 `44.dp` 留白与右上角按钮无重叠。
- [ ] 底部按钮数量不超过 2 个，内容区下方无游离操作按钮。
- [ ] 右上角单操作采用 `36.dp` 圆形纯图标（`19.dp` 图标）；2 项及以上折叠为 `AppIcons.MoreVert` + `AppPopupMenu(useWindowHost = true)`。
- [ ] 深色与浅色模式下标题、图标底色、文字对比清晰，所有可交互控件含稳定 `testTag` 与 `contentDescription`。
