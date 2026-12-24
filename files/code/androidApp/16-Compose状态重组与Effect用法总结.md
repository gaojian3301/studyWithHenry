# Compose 状态、重组与 Effect 用法总结

> 基于 `ComposeDemo.kt` / `DemoViewModel.kt` 讨论整理：State 持有与订阅、跳过与重组、Stable、Effect 选择。

---

## 1. 状态定义与订阅

| 用法 | 特点 | Compose 中怎么用 |
|---|---|---|
| `mutableStateOf` | Compose 快照状态，非线程安全，可 `by` 委托 | 直接读 `model.state` 或 `by`，自动订阅并触发重组 |
| `MutableStateFlow` | 协程 Flow，线程安全，可 `combine/map` | 不能直接读 `.value`（lint 会报 `StateFlowValueCalledInComposition`），需 `collectAsStateWithLifecycle()` |
| `asStateFlow()` | 只读视图，外部不可修改 | ViewModel 推荐：`private val _state` + `val state = _state.asStateFlow()` |

```kotlin
// ViewModel
private val _movies = MutableStateFlow<List<Movie>>(emptyList())
val moviesState = _movies.asStateFlow()

// Composable
val movies by model.moviesState.collectAsStateWithLifecycle()
```

要点：
- `collectAsStateWithLifecycle()` 在页面 STOPPED 时停止收集，回到前台恢复。
- 列表要赋新对象才会通知（`list.add` 原地修改不触发）。
- `by` 是属性委托：表达式返回 `State<T>` 且有 `getValue` 扩展时，`val x by state` 等价于读 `state.value`；普通 lambda 没有 `getValue`，只能用 `=`。

---

## 2. 重组、跳过与 Stability

### 重组 / 跳过
- **重组**：读取的 `State` 变化或其作用域被 invalid，重新执行 Composable 函数体。
- **跳过（skip）**：参数没变且类型 stable 时，完全跳过函数体（日志、`remember`、effect 都不会执行）。
- 跳过以“可重启作用域（restart scope）”为单位，通常是 `@Composable` 函数体；`Box/Column` 等 inline 不单独形成作用域。

### `key` 与列表复用
```kotlin
for (movie in movies) {
    key(movie.id) { MovieOverview(movie) }
}
```
- 有 `key`：按身份匹配，顺序变化/前面插入时节点可移动复用，内容没变可跳过，`remember` 状态跟随数据。
- 无 `key`：按位置匹配，列表结构变化时身份不可靠，副作用会重启、状态会错位。
- `key` 在同一父作用域内必须唯一。

### Stable 与 `@Stable`
- 编译器会自动推断 stable：`data class Movie(val id: String, val url: String)` 天然 stable。
- stable 契约：`equals` 可靠、属性变化能通知 Composition、属性类型也 stable。
- `mutableStateOf` 的属性变化能通知，所以类可以“可变且 stable”（如 `LauncherScreenState`）。
- **`@Stable` 主要影响类型作为 Composable 参数时的跳过判断**；若类含 `model/scope` 等不稳定字段，不加会被判为 unstable，但 `mutableStateOf` 的读取与重组不受影响。
- 比较规则：stable 参数按 `equals`（`==`）比较；unstable 在 Strong Skipping（Kotlin 2.x 默认）下按引用相等 `===` 比较，旧模式下直接不可跳过。

---

## 3. Effect 用法速查

| API | 作用 | 生命周期 / 说明 |
|---|---|---|
| `SideEffect {}` | 每次**成功组合并应用后**同步执行（同步外部对象，如埋点属性、日志） | 每次重组成功都执行；不能挂起；组合被丢弃时不执行 |
| `LaunchedEffect(key) {}` | 在组合中启动协程 | key 变则取消并重启；离开组合取消；可挂起、可切 IO |
| `DisposableEffect(key) { onDispose {} }` | 注册/清理成对资源（监听器、观察者） | key 变或离开组合执行 `onDispose` |
| `rememberCoroutineScope()` | 拿到绑定组合生命周期的 scope | 不自动执行，给点击等回调 `scope.launch` 用 |
| `rememberUpdatedState(value)` | 长生命周期 effect 里读取最新值/回调 | 不重启 effect，避免闭包捕获旧值 |
| `produceState(initial, key) {}` | 把异步/挂起数据源转成 `State<T>` | 等价于 `remember { mutableStateOf } + LaunchedEffect(key)`；key 变重启，但不自动重置为初始值 |
| `snapshotFlow {}` | 把 State 读取转换成 Flow，在协程中观察变化 | 不经过重组；配合 `LaunchedEffect` 收集，可用 `map/distinctUntilChanged/filter` 等 |
| `derivedStateOf {}` | 由其他 State 派生 State | 只在**派生结果变化**时触发重组；配合 `remember` 使用；适合高频输入、低频输出 |

### 典型选择
- 需要显示/渲染的派生值 → `remember { derivedStateOf { ... } }`。
- 响应变化做副作用（埋点、滚动事件、防抖）→ `LaunchedEffect(key) { snapshotFlow { ... }.collect { } }`。
- 一次性进入页面请求 → `LaunchedEffect(key)`。
- 注册监听/观察者 → `DisposableEffect(lifecycleOwner)` + `onDispose`。
- 长 effect 里调用外部回调 → `rememberUpdatedState(onCallback)`。
- 异步下载/加载成状态 → `produceState`（或直接用 Coil 等图片库）。
- `remember { LauncherScreenState(...) }`：**无 key 时重组不会重新创建**，初始化只执行一次。

---

## 4. Effect key（重启效应）原则

```kotlin
EffectName(restartIfThisKeyChanges, orThisKey, ...) { block }
```

- **该放的 key**：影响 effect 是否必须重来的对象，如 `userId`、`url`、`lifecycleOwner`、`listState`。
- **不该放的 key**：会变化但只需读最新值的回调 → 用 `rememberUpdatedState` 包装，避免每次重组取消重启。
- **无需放 key**：被 `remember` 固定不变的对象、常量（`Unit/true` 等价于只启动一次）。
- key 太少：使用旧值/过期逻辑，导致 bug。
- key 太多：effect 被频繁取消重启，任务被打断、性能浪费。

---

## 5. 常见坑

1. 在 Composable 函数体里直接读 `StateFlow.value` → UI 不更新，lint 报错。
2. 无 `key` 的列表在插入/删除/重排后依赖位置复用，effect 重启、`remember` 状态错位。
3. 在函数体里直接做副作用（请求、Toast、改全局状态）→ 重组/重试时重复执行。
4. 把每次重组新建的 lambda 当作 `LaunchedEffect` key → `delay` 永远走不完。
5. `produceState` 的默认参数创建新对象并作为 key → 每次重组重启 producer。
6. `derivedStateOf` 忘了包 `remember` → 每次重组重建，优化失效。
7. `SideEffect` 里做耗时/挂起操作或写日志在高频重组下会产生大量同步执行。
8. `LaunchedEffect(showButton) { if (showButton) ... }` 也能达到去重触发，但每次翻转都会取消重启协程，耗时任务要谨慎。
