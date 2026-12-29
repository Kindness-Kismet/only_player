---
name: ui-design
description: 设计、新增、调整或审查 Only Player 界面布局、弹窗与共享控件时使用，统一 Miuix / HyperOS 视觉层次、尺寸量化与交互约束。
---

# 界面设计

共享组件与主题位于 `core/ui/src/main/java/one/only/player/core/ui/`。按当前任务只阅读对应专题指南，界面规则分专题查阅；编写代码配合 `code-style` skill，新增或调整文案配合 `translation` skill。

## 指南索引

| 任务 | 指南 |
|---|---|
| 弹窗标题对齐、底部按钮上限、右上角扩展操作量化布局与折叠菜单 | [对话框规范](guides/dialog.md) |
| 弹出菜单与对话框选型阈值（≤ 7 / > 7 / > 15 搜索框）、单值状态右置与紧凑锚点约定 | [选择控件规范](guides/selection.md) |

## 执行流程

1. 按改动范围查阅对应指南，并检查 `core/ui` 既有共享组件（如 `AppDialog`、`AppPopupMenu`、`PreferenceGroup`），优先复用或扩展统一入口，共享控件集中维护。
2. 逐项核对指南中的尺寸、对齐、按钮数量上限、深浅色对比及无障碍标识（`testTag`、`contentDescription`）。
3. 涉及实际渲染与交互的界面改动完成后，结合 `app-debug` skill 在设备或模拟器上截图核对深浅色与窄屏排版。

## 完成与维护

新增界面设计约定按专题拆入 `guides/*.md` 并在上表登记索引；`AGENTS.md` 仅保留技能触发条件，具体视觉细则留在本技能。

`.codex/skills` 为主源；修改前核对镜像与同步基线，修改后执行 `python scripts/build_support/sync_skills.py --sync`，再执行 `--check` 确认主源与 `.claude/skills` 镜像一致。纯技能文档变更只做内容、链接与镜像核对。
