# Only Player 项目约定

## 项目结构与架构

Android 本地视频播放器，使用 Kotlin、Jetpack Compose、Hilt、Media3、Room 与 DataStore。Gradle 工程位于仓库根，采用多模块分层和单向数据流。

| 模块 | 职责 |
|---|---|
| `app` | Application、主 Activity、导航图与应用组装 |
| `core/common` | 日志、调度器与平台扩展 |
| `core/model` | 纯 Kotlin 数据模型、模型不变量、序列化与轻量派生逻辑 |
| `core/database` | Room 数据库、DAO 与 Entity |
| `core/datastore` | DataStore 数据源与序列化 |
| `core/data` | Repository 接口、实现与 Mapper |
| `core/domain` | Use Case 与业务编排 |
| `core/media` | 媒体扫描、同步与服务 |
| `core/ui` | 共享 Compose 组件、主题与界面资源 |
| `feature/player` | 播放器 Activity、界面、播放流程与服务 |
| `feature/settings` | 设置页面 |
| `feature/videopicker` | 媒体库浏览、搜索、云端、收藏与快捷设置 |
| `scripts` | 环境准备、APK 构建及共享支持代码 |

### 依赖与状态边界

- `app` 负责组装所需模块；`feature/*` 可依赖 `core/*`，feature 之间通过回调或公共契约通信，不直接依赖彼此。
- `core/domain` 依赖 `core/data`、`core/model`、`core/common`。
- `core/data` 依赖 `core/database`、`core/datastore`、`core/media`、`core/model`、`core/common`。
- `core/media` 依赖 `core/common`、`core/database`、`core/datastore`、`core/model`；`core/datastore` 依赖 `core/common`、`core/model`。
- `core/ui` 依赖 `core/model`；`core/common`、`core/database` 不依赖其他 core 模块；`core/model` 不依赖 Android 或其他 core 模块，不执行 IO。
- 依赖保持单向，禁止循环。核心 Repository 的接口与实现位于 `core/data`，通过 Hilt 绑定；feature 内的 IO helper 仅服务本 feature。
- 界面订阅只读状态并提交事件，ViewModel 与 Use Case 编排业务，Repository 管理数据访问。异步任务归属实际生命周期，IO 不在 UI 主线程执行。
- 调度器和应用级协程作用域由 `core/common` 注入；核心数据加载与错误使用 `DataState<T>` 传递给展示层。

### 组件生命周期

主入口 `MainActivity` 使用默认 `standard` 启动模式，应用导航由 `app` 组装。播放器通过 Activity / Intent 进入，`PlayerActivity` 及横、竖屏变体使用 `singleTask`，新播放请求由 `onNewIntent` 处理。

播放会话由 `feature/player` 的 `PlayerService` 持有，可在界面进入后台后继续运行；Activity 关闭与播放服务退出分别按当前播放策略处理。崩溃展示与文件提供器使用独立 `:crash` 进程。Debug 命令入口位于 `app/src/debug`，校验调用 UID，Release 不暴露该 Provider。

## 配置来源

| 事实 | 实际来源与消费者 |
|---|---|
| 模块与依赖仓库 | [settings.gradle.kts](settings.gradle.kts)、各模块 `build.gradle.kts`；根 [build.gradle.kts](build.gradle.kts) 管理共享插件与检查任务 |
| 应用身份与唯一版本 | [app/build.gradle.kts](app/build.gradle.kts) 的 `applicationId`、`namespace`、`versionName`、`versionCode` 与构建变体；APK、运行时和发布流程读取同一来源 |
| 工具链与依赖 | [gradle/libs.versions.toml](gradle/libs.versions.toml) 管理 SDK、JVM 字节码目标、插件与库版本；[wrapper 配置](gradle/wrapper/gradle-wrapper.properties) 管理 Gradle；[prebuild.py](scripts/prebuild.py) 管理便携 JDK 要求与 SDK 定位 |
| 启动与组件声明 | [应用 Manifest](app/src/main/AndroidManifest.xml)、[播放器 Manifest](feature/player/src/main/AndroidManifest.xml)、[Debug Manifest](app/src/debug/AndroidManifest.xml) |
| 显示名称与多语言资源 | [core/ui/src/main/res](core/ui/src/main/res/)；应用 Manifest 引用 `app_name`，构建脚本据此生成产物名称 |
| 界面主题与共享控件 | [主题](core/ui/src/main/java/one/only/player/core/ui/theme/)、[共享控件](core/ui/src/main/java/one/only/player/core/ui/components/) |
| 设置模型与持久化 | [ApplicationPreferences](core/model/src/main/java/one/only/player/core/model/ApplicationPreferences.kt)、[PlayerPreferences](core/model/src/main/java/one/only/player/core/model/PlayerPreferences.kt)；[DataStoreFiles](core/datastore/src/main/java/one/only/player/core/datastore/DataStoreFiles.kt) 与 [DataStoreModule](core/datastore/src/main/java/one/only/player/core/datastore/di/DataStoreModule.kt) 管理文件及序列化来源 |
| 数据库与迁移 | [MediaDatabase](core/database/src/main/java/one/only/player/core/database/MediaDatabase.kt)、[DatabaseModule](core/database/src/main/java/one/only/player/core/database/DatabaseModule.kt)、[Room schemas](core/database/schemas/) |
| 外部存储路径语义 | [StoragePath](core/model/src/main/java/one/only/player/core/model/StoragePath.kt) 与 [文件边界扩展](core/common/src/main/java/one/only/player/core/common/extensions/File.kt) |
| 日志与导出 | [Logger](core/common/src/main/java/one/only/player/core/common/Logger.kt) 统一记录并脱敏；[FileLogStore](core/common/src/main/java/one/only/player/core/common/FileLogStore.kt) 管理应用私有日志和缓存导出文件 |
| 构建与并发 | [build.py](scripts/build.py) 管理实际 Gradle 调用与 APK 收纳；[concurrency.py](scripts/build_support/concurrency.py) 管理额度与校验；[gradle.properties](gradle.properties) 管理 Gradle 执行配置 |
| 格式 | [.editorconfig](.editorconfig) 与根 Gradle 的 ktlint 配置 |
| 发布渠道与日志 | 日常通道 `beta`，正式通道 `main`；实际条件见 [test.yaml](.github/workflows/test.yaml)、[publish-beta.yaml](.github/workflows/publish-beta.yaml)、[publish.yaml](.github/workflows/publish.yaml)，当期日志位于 [.github/CHANGELOG.md](.github/CHANGELOG.md) |
| 助手规范与技能 | [CLAUDE.md](CLAUDE.md) 仅含 `@AGENTS.md`；[.codex/skills](.codex/skills/) 为主源，[.claude/skills](.claude/skills/) 为单向镜像，[.pi/settings.json](.pi/settings.json) 引用主源 |
| 技能同步与本地证据 | [sync_skills.py](scripts/build_support/sync_skills.py) 独立于 SDK 和构建，同步基线及备份位于 `build/skills-sync/`；方案、记录与附件位于 `build/docs/`、`build/record/`，记录规程见本文 [方案与记录](#方案与记录) |

## 持续代码约束

- 在真实输入、文件与网络边界校验，错误沿实际调用边界传播；数据访问层捕获 IO 错误并通过 `Logger.error()` 记录，不使用 `printStackTrace()`。
- 程序自有错误返回、异常与诊断日志使用英文；展示层按错误类型、错误码或操作上下文选择当前语言的提示。
- 单个自有代码文件最多 2400 行，含注释与空行；超限按职责拆分，不压行或按编号分片规避。
- 注释使用简体中文，中英文之间空一格；使用目标语言原生语法，只说明意图、约束和边界，同段最多 2 行。
- 所有可交互 Compose 控件提供稳定 `testTag` 或 `contentDescription`，使业务验证与真实控件交互可分别定位。
- 界面控件通过 `core/ui` 的设计系统门面取用（`AppText`、`AppIcon`、`AppButton`、`AppPreference*` 等），页面不直接引用 Miuix 或 COUI 组件；门面自身的各套实现、仅用于 MIUIX 的视觉效果以及第三方组件的过渡性接入除外。
- 共享文件采用仓库相对路径或运行时定位；账号、凭据、设备标识、本机独特路径与会话材料保存在本地。

### 外部存储路径

`/storage/emulated/0` 的媒体路径可能以不同大小写进入应用。比较由路径类型承载，访问和展示保留原写法。

1. 外部媒体路径统一使用 `StoragePath`；Intent、MediaStore、文件遍历与 DataStore 反序列化等边界先 `canonicalPathOrSelf()` 解析真实位置，再 `StoragePath.of()` 归一分隔符并建立比较语义，之后传递该类型。
2. 相等、前缀与去重使用类型能力；包含关系用 `isInside()`，名称用 `name`，单级名称匹配用 `StoragePath.namesEqual()`。比较键折叠 ASCII 大小写。
3. 访问文件、写入数据库和展示用 `value`；持久化字段直接声明为 `StoragePath`，序列化为裸字符串。
4. Room 路径列使用 `collate = ColumnInfo.NOCASE`；未声明 collation 的表在按路径查询时加 `COLLATE NOCASE`。
5. 批量路径查询使用 `getAllByPaths` 一次取回，再按 `StoragePath` 建映射。
6. `/data` 等大小写敏感挂载点的路径使用 `String`，不套用外部存储路径语义。

## 修改与提交

- 每次提交对应一个完整逻辑目标，关联实现、配置和文档一起提交；独立目标分开提交。
- 独立修改完成且必要验证通过后及时创建本地提交；依赖尚未完成的关联改动保留到同一目标完成。
- `.gitignore` 默认忽略，目录只放行遍历，源码、资源与支持脚本按用途和类型放行，关键配置按文件放行。新增类型或目录时核对源码/构建输入的正向探针与产物/缓存/私人文件的负向探针，不整树放行文件。
- 构建产物、本地配置、方案、记录与备份不入库，不使用 `git add -f`。清理生成物时保留 `build/docs/`、`build/record/` 及有效验收证据。

## 技能使用

- 编写、修改、重构或审查代码时，阅读 code-style skill。
- 新增或修改界面文案、翻译键或多语言资源时，阅读 translation skill。
- 创建、修改或整理提交时，阅读 commit skill。
- 推送 Git 提交、分支或标签到远端时，阅读 git-push skill。
- 更新版本号、整理发布日志或准备发布版本时，阅读 version-bump skill。
- 准备、创建、更新、描述、审查或合并 PR 时，阅读 pull-request skill。
- 业务逻辑新增或变更、补充业务调试指令，以及调试应用、验证功能、操作页面或控件、启停调试应用或截图时，阅读 app-debug skill。

## 方案与记录

按复现、验收和交接需要创建方案与记录；普通修改用提交与回复说明，完整工具输出保存在附件中。`build/` 整体不入库；构建清理保留 `build/docs/`、`build/record/` 和需要保留的验证证据。

### 命名与阶段

- 方案保存为 `build/docs/YYYYMMDD-简体中文标题.md`，同一任务维护一份。
- 记录保存为 `build/record/YYYYMMDD-简体中文标题-序号.md`，附件放在同名目录；文件首行使用与文件名一致的 H1 标题，不含 `.md` 后缀。
- 日期取任务开始日，标题用简体中文概括目标，跨天和跨会话保持相同日期与标题。
- 同一日期和标题下，序号从 1 连续递增。每个序号对应一个独立探索或实施目标，至少包含一项可复核的验收条件。
- 同一目标的重试、修正、补编和恢复继续更新原文件；切换到独立目标时才增加序号，保留前一阶段的实际完成或受阻状态。
- 每个阶段记录最多 300 行，含空行；超过时合并重复内容，将完整工具输出保存为附件，不按篇幅另开阶段。

### 内容与证据

- 顶部写任务目标、本阶段目标、状态、更新时间、分支与提交、工作区、未提交改动、下一步；没有的项写“无”。
- 状态为进行中、受阻、已完成、已终止；对应验收条件全部通过后标记已完成，终止时说明原因。
- 验收项逐项标记未执行、通过或失败，附证据路径或失败原因；截图和日志有固定输出位置时引用原位置。
- 用户约束和决定只保留当前有效内容；存在跨阶段依赖时，维护唯一覆盖清单或索引、已核对的前置条件、已通过门槛和剩余项。
- 本地要求、私人环境与对话过程保存在本地记录，公开提交和 PR 聚焦实现与相关验证。
- 记录正在运行的作业及句柄、当前执行者、临时设置、测试数据、备份和恢复要求；结论变化、暂停或交接前更新。
- worktree 任务沿用相同命名和格式，在顶部注明对应工作区。

### 记录结构

按当前目标填写以下结构；跨阶段依赖、覆盖清单和专项现场按实际需要补充。

```markdown
# YYYYMMDD-简体中文标题-序号

- 任务目标：填写任务目标
- 本阶段目标：填写当前独立目标
- 状态：进行中
- 更新时间：填写实际时间
- 分支与提交：无
- 工作区：填写对应工作区
- 未提交改动：无
- 下一步：填写下一步

## 用户约束与有效决定

- 无

## 验收条件与证据

| 条件 | 状态（未执行/通过/失败） | 证据路径或失败原因 |
|---|---|---|
| 填写可复核条件 | 未执行 | 无 |

## 阶段衔接

- 唯一覆盖清单或索引：无
- 已通过门槛与证据：无
- 剩余项与前置依赖：无

## 当前结果与下一步

- 当前结果：无
- 剩余工作：无

## 现场与恢复

- 运行作业、句柄与当前执行者：无
- 临时设置、测试数据或备份：无
- 恢复要求：无

## 附件

- 无
```

### 恢复

1. 按开始日与中文标题定位任务，先阅读该任务最大数值序号的记录。
2. 核对记录状态、证据、当前分支、提交和工作区差异，判断后续改动是否影响已有验收；继承已完成且未受影响的结果，只重验受影响范围。
3. 核对原作业句柄、应用或设备的真实状态，按依赖继续剩余工作；需要时回溯方案和旧阶段。等待超时后沿用原作业句柄确认终态。
4. 清理或恢复本任务实际创建的作业和临时状态，更新记录后交接。

## 工程入口

在仓库根目录执行，构建模式与 ABI 按目标显式选择。

| 操作 | 命令 |
|---|---|
| 查看准备参数 | `python scripts/prebuild.py --help` |
| 准备缺失的 wrapper、便携 JDK 并检查 SDK | `python scripts/prebuild.py` |
| 查看构建参数 | `python scripts/build.py build-apk --help` |
| 构建 Debug | `python scripts/build.py build-apk --abi arm64-v8a --build-type debug --jobs 12` |
| 构建 Release | `python scripts/build.py build-apk --abi arm64-v8a --build-type release --jobs 12` |

APK、AAB 与原生库的支持 ABI 统一由 [gradle.properties](gradle.properties) 的 `onlyplayer.supportedAbis` 定义；构建脚本的 `--abi` 和 Gradle 的 `-PabiFilter` 可从中选择目标。构建优先使用已准备的便携 JDK，CI 可使用符合要求的 `JAVA_HOME`；直接调用 wrapper 时也须选择符合项目要求的 JDK。Release 签名由构建脚本读取环境变量，发布工作流从仓库 Secret 提供；最终 APK 收纳至 `build/apk/`。

### 验证范围

- 已通过且未受本次改动影响的验证直接继承；按实际代码、接口、依赖、环境变化确定最小验证范围。
- 除非明确要求，不新增或调整 test 文件。已有测试须核对实际报告，`NO-SOURCE` 不计作测试用例通过。
- Kotlin、Gradle、资源、Manifest 等代码或格式相关修改提交前，先运行 `ktlintFormat`，成功后另行运行 `ktlintCheck`；可限定受影响模块。
- 纯文档、更新日志、提交信息和版本说明按内容、引用与配置一致性检查，不因此运行构建或应用测试。
- 影响构建、运行逻辑、依赖、资源或 APK 行为时，按实际影响选择构建、已有测试或应用调试；新增失败或证据只重开受影响的验收项。

```bash
./gradlew --max-workers=12 ktlintFormat
./gradlew --max-workers=12 ktlintCheck
```

### 构建并发

- `scripts/build.py build-apk --jobs N` 接受 1～64 的整数，省略时默认 12；参数校验先于环境检查与构建。
- 用户指定后，本次会话后续构建显式沿用该值，跨上下文压缩保持；用户更改时更新，恢复默认或新会话使用 12。
- 会话覆盖只通过命令传入，不修改脚本默认值或共享配置。实际 Gradle 调用传入 `--max-workers=N`，跨模块并行沿用 `gradle.properties`。
- 单次构建的 ABI 与模块共用一个调度额度；独立阶段串行时各用 N，并发阶段的额度合计不超过 N，同一输出目录的构建串行执行。
- 直接调用 wrapper 时同样显式传入当前额度；格式化与检查分两次串行调用，避免一边修改一边检查。
