# Kotlin 风格

适用于项目 Kotlin、Jetpack Compose 和 Gradle Kotlin DSL。格式配置以根 `.editorconfig` 为准。

## 命名

| 类别 | 规则 | 示例 |
|---|---|---|
| 类、接口、对象、类型别名 | PascalCase | `PlayerViewModel`、`MediaRepository` |
| 函数、属性、参数、局部变量 | camelCase | `getVideoByUri`、`folderPath` |
| 编译期常量 | UPPER_SNAKE_CASE，定义在 companion object 或顶层 | `private const val TAG = "Player"` |
| 包名 | 全小写，点分隔 | `one.only.player.core.data.repository` |
| Composable 函数 | PascalCase | `VideoItem`、`MediaPlayerScreen` |
| 回调参数 | `on` + 事件名 | `onClick`、`onNavigateUp`、`onPlayVideo` |
| 其他函数类型参数 | 动词或名词短语 | `transform: suspend (T) -> T` |
| Boolean 属性、参数与返回 Boolean 的函数 | 可直接判断真假的短语，按语义使用 `is`、`has`、`can`、`should` 前缀 | `isLoading`、`hasPermission`、`canDelete`、`shouldRetry` |

- `is` 表示状态、特征或分类，`has` 表示拥有、包含或存在，`can` 表示能力或当前允许条件，`should` 表示策略、推荐或派生决策。
- 布尔命名优先正向，避免双重否定；禁止 `loading`、`permission`、`visible` 这类没有谓词的项目自有布尔名，也不使用 `flag`、`state` 等无语义参数名。
- 同一语义使用同一表达，不同时使用 `canDelete` 与 `isDeleteEnabled` 指代同一条件。
- 多状态优先用 enum 或 sealed type，非必要不使用 `Boolean?`。
- 公开只读状态与私有可变存储可配对使用 `entries`、`_entries`。挂起函数按操作命名，如 `readEntry`，不添加无意义的异步后缀。
- 重写函数、Java 互操作与框架回调保留原 API 签名；运算符使用语言规定名称。重命名公共参数时检查 Kotlin 命名调用，布尔属性重命名时核对 JVM getter 和 Java 调用。

## 语法

- 简短逻辑用单表达式函数 `=`，复杂逻辑用块体。
- 密封类型用 `when` 穷举所有分支，不加 `else` 兜底。
- Nullable 优先用 `?.`、`?:`、`takeIf`，复杂场景显式检查。
- `let` 用于 null 链式操作，`apply` 用于初始化，`use` 用于资源管理。
- 扩展函数按接收者放独立文件，如 `Context.kt`、`Uri.kt`、`File.kt`。
- 禁止通配符导入；导入按包名字母顺序排列。

## 卫语句

先处理无效输入、空值和空集合，再进入主逻辑；最大嵌套不超过 3 层，超过 3 分支的 `if-else` 链改用 `when`。

```kotlin
fun moveItem(fromIndex: Int, toIndex: Int) {
    if (fromIndex == toIndex) return
    if (fromIndex !in playlist.indices || toIndex !in playlist.indices) return
    // 仅处理有效且不同的索引。
}

fun process(data: Data?) {
    if (data == null) return
    if (!data.isValid) return
    if (data.items.isEmpty()) return
    // 前置条件满足后执行处理。
}
```

## 格式

- 缩进 4 空格；行长不硬性限制，建议 120 字符内。
- ktlint 使用 `android_studio`；Composable 函数跳过函数命名检查。
- 多参数函数声明每个参数独占一行；所有多行参数和属性列表使用尾随逗号。
- 链式调用超过 2 层时换行，续行缩进 4 空格。
- `when` 单行分支写在同一行，多行分支用块体。
- 方法之间留一个空行，逻辑段落之间用空行分隔。

```kotlin
data class Video(
    val id: Long,
    val path: String,
    val durationMs: Long,
)
```

## 分层实现

项目模块职责与依赖方向以 `AGENTS.md` 为准，Kotlin 实现采用下列约定。

| 层或用途 | 写法 |
|---|---|
| Model | 使用 `data class`、`enum`、`sealed` 或值对象；可实现 `Serializable` 或使用 `@Serializable`，保持纯 Kotlin 与模型边界 |
| Repository | 流式查询返回 `Flow<T>`，状态订阅返回 `StateFlow<T>`；单次查询与写入使用 `suspend`，接口通过 Hilt `@Binds` 绑定 |
| Use Case | 每个用例独立 class，无公共基类；以 `operator fun invoke()` 为唯一公开方法；流式返回 `Flow<T>`，一次性操作使用 `suspend` |
| ViewModel | 使用 `@HiltViewModel` 与 `@Inject constructor`；异步任务在 `viewModelScope.launch` 中执行 |
| UI State | 使用 `@Stable data class` 或 `sealed interface`；加载与错误使用 `DataState<T>` 的 Loading、Success、Error |
| Event | 使用 `sealed interface`，子类为 `data class` 或 `data object`；优先通过 `onEvent(event)` 分发，播放器高频控制可用专用方法 |
| Navigation | 路由使用 `@Serializable data class` 或 `data object`；Compose 页面提供 `NavGraphBuilder.xxxScreen()` 与 `NavController.navigateTo*()` 扩展 |

- ViewModel 内部持有 `MutableStateFlow`，公开 `asStateFlow()`；需要从 Flow 派生时使用 `.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue)`。
- Use Case 通过 `@Inject constructor` 注入 Repository、其他 Use Case 与 Dispatcher，Flow 使用 `flowOn(dispatcher)` 切换上下文。
- `feature/player` 使用 Activity / Intent 播放入口，不强制套 Compose Navigation 扩展；feature 之间传回调，不直接引用彼此。

## 依赖注入与协程

- Module 使用 `@InstallIn(SingletonComponent::class)`；接口绑定采用 `@Binds` 的 interface Module，实例提供采用 `@Provides` 的 object Module。
- Dispatcher 使用 `@Dispatcher(DispatcherType.IO/Default)` 注入，不直接在业务代码引用 `Dispatchers.*`；应用级 CoroutineScope 使用 `@ApplicationScope`。
- Flow 操作链使用 `flowOn(dispatcher)` 控制上下文，ViewModel 任务归 `viewModelScope`；遵守实际生命周期和取消语义。

## 错误处理

- DataSource / Repository 在实际 IO 边界捕获错误，使用 `Logger.error()` 记录，保留调用所需上下文。
- 展示层通过 `DataState<T>` 传递加载与错误状态，用户提示使用对应字符串资源，不直接展示异常文本。
- 程序诊断语言与错误传播遵守 `AGENTS.md`，不使用 `exception.printStackTrace()`。

## 验证

代码格式相关修改提交前按 `AGENTS.md` 的额度串行执行 `ktlintFormat`、`ktlintCheck`。重命名同时检查调用方和外部契约；只修改技能文档时检查内容与配置一致性。
