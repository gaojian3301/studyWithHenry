# Android App 开发文档

> 这一组文档按“先能写、再能解释、最后能排查”的顺序组织。每篇讲一个完整主题，先从 App 侧 API 和代码写法入手；需要追系统行为时，再配合 `androidFrameworks` 阅读。

## 阅读入口

如果第一次打开，先看 [App 开发学习顺序](14-App开发学习顺序推荐.md)。如果想按实际问题反查，直接看文末的“按问题找文档”。

| 篇目 | 主题 | 你会得到什么 |
|---|---|---|
| [01](01-Kotlin与协程Flow.md) | Kotlin 与协程 Flow | 用 `suspend`、`Flow`、`StateFlow` 和 `viewModelScope` 组织异步代码 |
| [02](02-Android应用组件与生命周期.md) | 应用组件与生命周期 | 从 `ActivityThread` 追到 Activity、Service、Receiver、Provider |
| [03](03-UI开发-View系统.md) | View 系统 | measure/layout/draw、事件分发、RecyclerView 和 WindowInsets |
| [04](04-UI开发-JetpackCompose.md) | Jetpack Compose | 状态、重组、副作用、列表性能和 Navigation |
| [05](05-App架构-MVVM-MVI-Repository.md) | MVVM / MVI / Repository | 状态应该放哪里、单向数据流怎么落地、ViewModel 如何测试 |
| [06](06-Jetpack核心库.md) | Jetpack 核心库 | Lifecycle、Room、DataStore、WorkManager、Paging、Hilt |
| [07](07-网络与数据存储.md) | 网络与数据存储 | Retrofit、OkHttp、缓存、迁移和 MediaStore / SAF |
| [08](08-权限安全与隐私.md) | 权限、安全与隐私 | 运行时权限、AppOps、PendingIntent、Deep Link、WebView |
| [09](09-后台任务与系统限制.md) | 后台任务与系统限制 | WorkManager、Alarm、前台服务和后台启动限制 |
| [10](10-性能优化与ANR.md) | 性能优化与 ANR | 启动、掉帧、内存、耗电和 trace 排查 |
| [11](11-Gradle构建与工程化.md) | Gradle 构建与工程化 | 任务图、变体、依赖解析、签名和构建提速 |
| [12](12-测试与质量保障.md) | 测试与质量保障 | JVM 单测、协程测试、Room 迁移、UI 测试和 CI 门禁 |
| [13](13-常见业务能力专题.md) | 常见业务能力专题 | 登录、推送、WebView、分享、地图、蓝牙、音视频等专题 |
| [14](14-App开发学习顺序推荐.md) | 学习顺序 | 按阶段给出路线，并按症状反查该读哪篇 |
| [15](15-App编译配置文件详解.md) | 编译配置文件 | 逐文件理解 `settings.gradle.kts`、模块配置和 Version Catalog |

## 本仓库里可以对照的 demo

`app/` 是单模块 Android 工程，不是每篇文档都能在这里找到完整示例。下表只列出已有、可运行验证的对应关系：

| 文档主题 | demo 入口 | 代码位置 | 能观察什么 |
|---|---|---|---|
| Kotlin / Flow / 生命周期 | Lifecycle 列表项 | `app/src/main/java/com/test/app/democode/LifecycleComposeActivity.kt`、`FirstViewModel.kt` | 冷流、StateFlow、SharedFlow、callbackFlow 在主线程与生命周期内的收集 |
| App 架构 | Arch demo | `app/src/main/java/com/test/app/democode/architecture/` | `Intent → reduce → State/Effect`，以及 `ArchReducerTest` 单测 |
| Binder / AIDL | AIDL remote service | `app/src/main/java/com/test/app/democode/binder/`、`src/main/aidl/` | 独立进程 Service、AIDL 接口和回调 |
| 消息机制 | 消息机制列表项 | `app/src/main/java/com/test/app/democode/handler/HandlerActivity.kt` | Looper、Handler、Choreographer 的行为 |
| PMS | PMS 列表项 | `app/src/main/java/com/test/app/democode/pms/PmsActivity.kt` | 应用列表、Intent 和安装卸载相关 API |
| NDK / JNI | NDK 列表项 | `app/src/main/java/com/test/app/democode/ndk/`、`app/src/main/cpp/` | 静态注册、动态注册、原生线程和回调 |

Compose 示例在本仓库以 `ComposeView` 和基础组件为主；文档中的 Navigation、Hilt、Room、Retrofit、WorkManager 等完整工程示例，需要配合对应依赖在项目中落地。

## 按问题找文档

| 你遇到的现象 | 先看 |
|---|---|
| 页面状态混乱、旋转后状态丢失 | [01](01-Kotlin与协程Flow.md)、[04](04-UI开发-JetpackCompose.md)、[05](05-App架构-MVVM-MVI-Repository.md) |
| 生命周期回调顺序不符合预期 | [02](02-Android应用组件与生命周期.md)，再配合 `androidFrameworks` 的 AMS / ATMS |
| Compose 重复请求或重组异常 | [04](04-UI开发-JetpackCompose.md)、[01](01-Kotlin与协程Flow.md) |
| 列表滑动或启动卡顿 | [03](03-UI开发-View系统.md)、[10](10-性能优化与ANR.md) |
| 数据刷新后 UI 不变 | [01](01-Kotlin与协程Flow.md)、[06](06-Jetpack核心库.md)、[07](07-网络与数据存储.md) |
| 权限已给但功能仍不可用 | [08](08-权限安全与隐私.md)，再查 Framework 权限与 AppOps |
| 后台任务没有执行 | [09](09-后台任务与系统限制.md)，再配合 Power / Alarm / JobScheduler |
| release 与 debug 行为不同 | [11](11-Gradle构建与工程化.md)、[12](12-测试与质量保障.md) |
| 看不懂构建文件或依赖冲突 | [15](15-App编译配置文件详解.md)、[11](11-Gradle构建与工程化.md) |

## 学习建议

1. **先跑通最小闭环**：Activity 与生命周期 → 状态建模 → 数据层与 UI 收集。
2. **每篇只追一条主链**：例如从 `viewModelScope` 追到 Job 取消，或从 `setContentView` 追到 `ViewRootImpl`。
3. **按症状复习**：不要从第 1 篇线性背到第 15 篇；遇到真实问题后回来看对应篇目的“问题排查”段。
4. **从 demo 验证 API**：看文档时同时打开 `app/` 中对应的 `Activity`，在真机或模拟器上观察日志和生命周期。

> 文档中的短代码片段主要用于解释概念，不等同于可直接粘贴到任何工程的完整实现。使用 Hilt、Retrofit、Room、WorkManager、MockK、Turbine 等 API 时，需按第 15 篇的依赖管理方式补齐相应库和版本配置。
