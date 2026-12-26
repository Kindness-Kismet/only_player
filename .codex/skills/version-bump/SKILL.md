---
name: version-bump
description: 更新 Only Player 版本号、整理更新日志并创建版本提交。用户说「更新版本号」「提高版本号」「版本号提升」或「version bump」时使用。
---
## ⚠️ 两条最容易被忘记的规则

1. **CHANGELOG.md 默认整体重写。** 它是“这次发布”的说明书，只写本次区间的变更。**用户在本次对话中明确要求“这次用追加”时改为追加**，该选择只对本次生效，下次执行仍按默认整体重写。
2. **每条日志写功能现在的最终样子。** 同一功能/bug 在区间内被改了不止一次时只写一条，描述改完之后的最终效果，按功能汇总。

## 流程
1. 读取 `app/build.gradle.kts` 中的 `versionCode` 和 `versionName`
2. 检查是否存在未提交内容；如果有，先根据其更改内容执行格式化、校验并提交，提交只包含这些业务改动，版本号与 changelog 留到第 12 步单独提交
3. 执行 `./gradlew --max-workers=N versionCatalogUpdate`（N 按 AGENTS 的当前会话并发额度，默认 12），更新 `gradle/libs.versions.toml` 中可升级的版本与插件声明
4. 检查 `gradle/libs.versions.toml` 是否仍保留构建脚本依赖的自定义版本别名；`versionCatalogUpdate` 删除了 `android-compileSdk`、`android-targetSdk`、`android-minSdk`、`android-jvm` 这类项目自定义键时立即补回，保证构建脚本访问器有效
5. 确定新版本号：
   - 默认：patch +1（如 1.0.3 → 1.0.4），`versionCode` +1
   - 用户指定了具体版本号时，使用用户指定的版本
6. 通过 `git log` 查找上一次版本号提升的 commit，收集此后所有变更
7. 归纳为面向用户的功能描述，只保留影响普通用户体验的改动；纯重构、CI 修复、GitHub Action、发布脚本、代码风格、调试指令等略过。同一功能被多次改动时合并为一条最终效果描述，按功能汇总
8. 识别本次版本涉及的 GitHub issue。**步骤以 open issue 列表为准**：开发时往往没写编号，只看 commit 信息会漏掉本次实际解决的 issue。
   - 先用 `gh issue list --state open --limit 100 --json number,title` 列出全部未关闭 issue
   - 拿第 7 步归纳出的每条用户可见改动，与每个 open issue 的标题逐一比对，挑出主题相关的候选
   - 对每个候选用 `gh issue view <编号> --json title,body,state` 读原文，再核对本次改动是否**完整满足**其要求
   - issue 要求被本次改动完整满足时，在提交信息追加 `Closes #xxxx`
   - 只部分满足、实现方式与 issue 期望不一致或缺少完整满足的证据时，保留普通变更说明，`Closes #xxxx` 留给真正满足的 issue
   - 得出「本次无关联 issue」前，先列过全部 open issue 并逐条比对；仅凭 commit 里没有编号不足以得出结论
9. 修改 `app/build.gradle.kts` 的 `versionCode` 和 `versionName`
10. 更新 `.github/CHANGELOG.md`：
    - 默认**整体重写**：清空旧内容，只保留上一次版本号提升 commit 之后到当前版本的变更
    - 用户本次明确要求追加时，保留旧内容并把本次变更追加进去；其余情况一律整体重写，结果只取决于本次指令
11. 执行自动格式化与校验指令，按当前会话并发额度，先运行 `./gradlew --max-workers=N ktlintFormat`，成功后另行运行 `./gradlew --max-workers=N ktlintCheck`
12. 版本号与 changelog 更新后及时提交，提交信息基础格式：`chore: bump version to {version} and update changelog`
    - 第 8 步确认完整满足某个 issue 时，在提交信息末尾追加 `Closes #xxxx`
13. **提交前自检**：
    - [ ] 本次是重写还是追加？用户未明确要求追加时整体重写，文件只含本次区间的条目
    - [ ] 每条日志均描述最终效果？重复/互相修正的条目合并成一条
    - [ ] 中英文条目一一对应、数量一致
    - [ ] `Closes #xxxx` 均已对照 `gh` 读到的 issue 原文核实
    - [ ] 已执行 `gh issue list` 并把每条改动与 open issue 标题比对过？仅 grep commit 编号无法代替第 8 步
    - 任一项未通过时，回到对应步骤重做

## 更新日志格式
```markdown
- English change 1
- English change 2

---

- 中文改动描述 1
- 中文改动描述 2
```
规则：
- 英文在上，中文在下，中间用单独一行 `---` 分隔
- 版本号标题、日期和分类小节由发布标题承载，正文只写条目
- 条目平铺、单行、无 emoji、末尾无标点
- 更新日志面向普通用户，用自然拟人的语气来写
- 中英文一一对应
- 每条以动词开头，简洁描述用户可感知的变化；同一改动只写最终效果，净效果为零时略过
- GitHub Action、发布脚本、构建产物命名、CI 调整、调试指令变更等内部改动只留在提交记录
- 末尾无空行
- issue 校验基于 `gh` 返回的原文，`Closes #xxxx` 以原文为准
- issue 关联以功能主题匹配为准，commit 是否写了编号仅作线索
- 版本号更新默认处理本地改动与本地提交；用户请求推送时阅读同级 `../git-push/SKILL.md`，按该技能核对范围、明确确认与会话授权次数。
- 发布准备通常在 `beta` 更新版本及日志，晋升采用 `beta → main` 并按 pull-request 技能另行处理；合并需要单独授权。

## 两端同步

`.codex/skills` 为主源。修改前核对镜像与同步基线，修改后运行 `python scripts/build_support/sync_skills.py --sync`，再运行 `--check` 核对文件集合与字节一致。
