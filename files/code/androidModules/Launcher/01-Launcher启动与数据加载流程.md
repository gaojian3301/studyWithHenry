# Launcher 启动与数据加载流程：从点击 HOME 到桌面显示

> 目标：搞清楚 Launcher 进程是怎么起来的、桌面图标是从哪里来的、`LauncherModel` / `LauncherProvider` / `BgDataModel` / `Workspace` 之间是怎么协作的。
>
> 说明：本文以 AOSP Launcher3（Android 11~14，Launcher3QuickStep 变体）为基准。Launcher3 迭代快，具体方法签名在各版本会有差异，文中会标出容易变化的地方，重点是**流程和职责边界**。

---

## 目录

1. [一句话版本](#1-一句话版本)
2. [全局地图：从点击 HOME 到桌面显示](#2-全局地图从点击-home-到桌面显示)
3. [整个流程涉及的核心类](#3-整个流程涉及的核心类)
4. [阶段一：进程启动与 LauncherAppState 初始化](#4-阶段一进程启动与-launcherappstate-初始化)
5. [阶段二：Activity 启动与视图初始化](#5-阶段二activity-启动与视图初始化)
6. [阶段三：LauncherModel.startLoader 与 LoaderTask](#6-阶段三-launchermodelstartloader-与-loadertask)
7. [阶段四：LauncherProvider 与数据库](#7-阶段四-launcherprovider-与数据库)
8. [阶段五：从 BgDataModel 绑定到 UI](#8-阶段五从-bgdatamodel-绑定到-ui)
9. [数据模型：ItemInfo 家族与 BgDataModel](#9-数据模型iteminfo-家族与-bgdatamodel)
10. [首次加载完成后的增量更新](#10-首次加载完成后的增量更新)
11. [完整时序图](#11-完整时序图)
12. [调试与验证手段](#12-调试与验证手段)
13. [常见问题 FAQ](#13-常见问题-faq)

---

## 1. 一句话版本

如果只记六句话：

| 问题 | 答案 |
|---|---|
| Launcher 怎么被启动？ | 系统解析 `ACTION_MAIN + CATEGORY_HOME`，启动声明为 HOME 的 Activity（`Launcher` / `QuickstepLauncher`），它是 `singleTask` |
| 进程里先做什么？ | `LauncherApplication.onCreate()` 创建 `LauncherAppState` 单例：算设备配置（IDP）、建 `IconCache`、建 `LauncherModel` 并注册应用变化监听 |
| 桌面数据存在哪？ | SQLite `launcher.db`，由 `LauncherProvider`（ContentProvider）管理，核心表是 `favorites`（图标/文件夹/小组件）和 `workspaceScreens`（页） |
| 数据怎么加载？ | `Launcher.onResume` 调 `LauncherModel.startLoader()`，工作线程跑 `LoaderTask`：读数据库 + 查 `LauncherApps` 应用列表 + 查 Widget/快捷方式，填进 `BgDataModel` 和 `AllAppsList` |
| 数据怎么显示？ | 加载完切回主线程，通过 `LauncherModel.Callbacks`（`startBinding` → `bindItems`/`bindAllApplications`/`bindWidgets` → `finishBindingItems`）把数据交给 `Workspace` 等 View |
| 之后应用变化怎么办？ | `LauncherApps.Callback` 监听安装/卸载/更新，转成 `ModelUpdateTask` 增量修改 `BgDataModel`/`AllAppsList`，再主线程绑定差异 |

一句话：**Provider 存"用户摆了什么"，LauncherApps 给"系统里有什么"，LauncherModel 把两者合并成内存模型，Workspace 负责画出来。**

---

## 2. 全局地图：从点击 HOME 到桌面显示

### 2.1 冷启动路径

```
开机 / 点击 HOME 键
        │
        ▼
  ActivityTaskManagerService 解析 Intent
  ACTION_MAIN + CATEGORY_HOME + CATEGORY_DEFAULT
        │  找到当前默认 Launcher 的 Activity（Launcher3 / QuickstepLauncher）
        ▼
  Zygote fork -> 创建 Launcher 进程
        │
        ▼
  LauncherApplication.onCreate()
        └─ LauncherAppState.getInstance()
             ├─ InvariantDeviceProfile（网格列行数、图标大小、边距…）
             ├─ IconCache（图标缓存）
             ├─ LauncherModel（数据加载器，注册 LauncherApps.Callback）
             └─ WidgetManagerHelper / WallpaperColorsViewModel 等
        │
        ▼
  Launcher.onCreate()
        ├─ setupViews()：inflate launcher.xml
        │     DragLayer -> Workspace / Hotseat / PageIndicator / AllAppsContainerView
        │                 -> RecentsView(QuickStep) / 各种覆盖层
        ├─ 初始化 DeviceProfile、DragController、StateManager、LauncherState
        └─ mModel.addCallbacks(this)   // 注册数据绑定回调
        │
        ▼
  Launcher.onResume()
        └─ mModel.startLoader(...)
              ├─ 若 mModelLoaded == false → 起 LoaderTask（工作线程）
              └─ 若 mModelLoaded == true  → 只做增量更新（enqueueModelUpdateTask）
        │
        ▼
  ┌──────────── 工作线程 LoaderTask.run() ────────────┐
  │ 1. loadWorkspace():                                │
  │      provider.loadDefaultFavoritesIfNecessary()    │
  │        └─ 数据库为空 → 生成默认桌面布局             │
  │      读 workspaceScreens 表 → 页面列表              │
  │      读 favorites 表 → 图标/文件夹/小组件           │
  │      填充 BgDataModel                               │
  │ 2. loadAllApps():                                  │
  │      LauncherApps.getActivityList() → AllAppsList  │
  │ 3. loadWidgets(): WidgetManagerHelper → WidgetsModel│
  │ 4. loadDeepShortcuts(): 固定快捷方式                │
  └──────────────────────┬─────────────────────────────┘
                         │ 切回主线程
                         ▼
  LauncherModel.Callbacks（Launcher 实现）
     startBinding()
     bindWorkspaceScreens(screens)
     bindItems(items) / bindFolders(folders) / bindWidgets()
     bindAllApplications(apps)
     finishBindingItems()
        └─ Workspace 结束绑定、恢复上次所在页、隐藏加载态、进入 NORMAL 状态
                         │
                         ▼
                   桌面显示完成
```

### 2.2 三个"状态"要分清

| 状态 | 谁维护 | 含义 |
|---|---|---|
| `LauncherModel.mModelLoaded` | `LauncherModel` | 首次全量加载是否已经完成 |
| `LauncherModel.mIsLoading` | `LauncherModel` | 当前是否有 LoaderTask 在跑 |
| `LauncherState`（NORMAL/ALL_APPS/OVERVIEW/EDIT…） | `StateManager` | UI 处于哪种交互状态，影响布局与动画 |
| `Workspace.mWorkspaceLoading` | `Workspace` | 桌面正在绑定数据，暂时不响应某些操作 |

---

## 3. 整个流程涉及的核心类

| 类 | 所在位置（包名） | 职责 |
|---|---|---|
| `LauncherApplication` | `com.android.launcher3` | 进程入口，创建 `LauncherAppState` |
| `LauncherAppState` | `com.android.launcher3` | 进程级单例：持有 IDP、IconCache、LauncherModel、WidgetManagerHelper |
| `InvariantDeviceProfile`（IDP） | `com.android.launcher3` | 设备无关的配置：默认网格 5x5、图标尺寸、行列数候选等 |
| `DeviceProfile` | `com.android.launcher3` | 当前屏幕/方向下的实际布局参数：列数、行数、边距、图标大小、Hotseat 高度等 |
| `Launcher`（QuickStep 下是 `QuickstepLauncher`） | `com.android.launcher3` / `.uioverrides` | 桌面主 Activity，实现 `LauncherModel.Callbacks`，管理视图和状态 |
| `LauncherModel` | `com.android.launcher3` | 数据加载器：启动/停止 LoaderTask、接收系统回调、调度增量更新任务 |
| `LoaderTask` | `LauncherModel` 内部类 | 工作线程上的全量加载流程 |
| `ModelUpdateTask` | `com.android.launcher3.model` | 增量更新任务基类/接口，如 `PackageUpdatedTask` |
| `BgDataModel` | `com.android.launcher3.model` | 后台模型：内存中的桌面数据快照 |
| `AllAppsList` | `com.android.launcher3.model` | 应用抽屉数据列表 |
| `LauncherProvider` | `com.android.launcher3` | ContentProvider，管理 `launcher.db`，负责建表/升级/默认布局 |
| `LauncherSettings` | `com.android.launcher3` | 数据库表名、列名、itemType/container 常量 |
| `DefaultLayoutProvider` / `DefaultLayoutParser` | `com.android.launcher3.model` | 解析 `res/xml/default_workspace_*.xml`，生成默认桌面 |
| `IconCache` | `com.android.launcher3.icons` / `.graphics` | 图标缓存（DB + 内存），按包名/用户/分辨率缓存 |
| `WidgetManagerHelper` / `WidgetsModel` | `com.android.launcher3.widget` / `.model` | 查询系统 Widget 提供者 |
| `LauncherApps`（系统服务） | `android.content.pm` | 系统提供的应用列表/图标/快捷方式查询服务 |

---

## 4. 阶段一：进程启动与 LauncherAppState 初始化

### 4.1 Manifest 里的入口

`AndroidManifest.xml` 中 Launcher 的 Activity 具有这些关键属性（不同版本字段略有出入）：

```xml
<activity
    android:name="com.android.launcher3.uioverrides.QuickstepLauncher"
    android:launchMode="singleTask"
    android:stateNotNeeded="true"
    android:excludeFromRecents="true"
    android:clearTaskOnLaunch="true"
    android:resumeWhilePausing="true"
    android:screenOrientation="unspecified"
    android:configChanges="keyboard|keyboardHidden|mcc|mnc|navigation|orientation|screenSize|screenLayout|smallestScreenSize|uiMode|density"
    android:windowSoftInputMode="adjustPan"
    android:theme="@style/LauncherTheme">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.HOME" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
    <meta-data android:name="com.android.launcher3.grid_control" ... />
</activity>
```

几个属性值得注意：

- `CATEGORY_HOME`：决定它是桌面；系统设置里"默认桌面"就是选哪个应用能响应这个 Intent。
- `singleTask`：按 Home 键回到已有实例，走 `onNewIntent()`，不会重建。
- `stateNotNeeded="true"`：Launcher 不需要系统保存/恢复 View 状态（它从数据库恢复自己的状态）。
- `configChanges`：屏幕旋转/语言切换等不重建 Activity，由 Launcher 自己处理（`onConfigurationChanged`/`onLocaleChanged`）。
- `clearTaskOnLaunch`：从最近任务清掉后再启动，Task 是干净的。

> 有的版本用 `com.android.launcher3.Launcher` 作为 Activity，`Launcher3QuickStep` 通过 manifest overlay / 资源替换成 `QuickstepLauncher`。排查时以设备上的 `dumpsys activity` 为准。

### 4.2 Application.onCreate

```java
public class LauncherApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        LauncherAppState app = LauncherAppState.getInstance(this);
        ...
    }
}
```

`LauncherAppState` 是进程级单例，构造时主要做这些事（简化）：

```java
private LauncherAppState(Context context) {
    mContext = context;
    mInvariantDeviceProfile = new InvariantDeviceProfile(context);   // 读 config_* 资源
    mIconCache = new IconCache(context, mInvariantDeviceProfile);    // 图标缓存
    mModel = new LauncherModel(context, this, mIconCache);           // 数据模型 + 注册系统监听
    mWidgetManager = new WidgetManagerHelper(context);
    ...
}
```

`LauncherModel` 构造时拿到系统 `LauncherApps`，并注册回调：

```java
mLauncherApps = (LauncherApps) appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE);
mLauncherApps.registerCallback(mLauncherAppsCallback);
```

回调内容：

| 回调 | 触发 | 后续 |
|---|---|---|
| `onPackageAdded` | 安装新应用 | `PackageUpdatedTask(OP_ADD)` |
| `onPackageRemoved` | 卸载应用 | `PackageUpdatedTask(OP_REMOVE)` |
| `onPackageChanged` | 应用更新/组件变化 | `PackageUpdatedTask(OP_UPDATE)` |
| `onPackagesAvailable` / `onPackagesUnavailable` | SD/外部存储挂载卸载 | `PackageUpdatedTask(OP_AVAILABLE/OP_UNAVAILABLE)` |
| `onPackageLoadingProgressChanged` | 安装加载进度 | 忽略/日志 |

此外 `LauncherModel` 还会监听：

- `UserManager` 的用户切换/锁定（多用户、Work Profile）
- `Locale` 变化（应用名称要重新本地化）
- `AppWidgetManager` 的 widget 变化（`WidgetManagerHelper`）

这些监听发出来的事件最终都会转换成 `enqueueModelUpdateTask(...)`。

### 4.3 IDP 与 DeviceProfile

这是 Launcher 适配不同屏幕的核心：

- **InvariantDeviceProfile (IDP)**：从 `res/values/config.xml` 的 `config_*`（如 `config_num_columns`、`config_num_rows`、`config_icon_bitmap_size`、`config_folderColumns` 等）读出来的基准配置，决定这个设备的"默认网格形态"。
- **DeviceProfile**：`IDP.getDeviceProfile(context)` 按当前窗口尺寸、方向、密度算出实际参数：每页列数/行数、图标大小、文字大小、Hotseat 格子数、边距、CellLayoutPadding 等。

你改桌面网格（设置里的"网格大小"）时，实际保存的是 `GridSize`，`DeviceProfile` 会重新计算，然后触发布局重建。入口在 `InvariantDeviceProfile` 和 `DeviceProfile`，做定制时先看这两个类。

---

## 5. 阶段二：Activity 启动与视图初始化

### 5.1 onCreate 做了什么（简化）

```java
@Override
protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    LauncherAppState app = LauncherAppState.getInstance(this);
    mModel = app.getModel();
    mDeviceProfile = app.getInvariantDeviceProfile().getDeviceProfile(this);
    ...
    setupViews();                   // 1. 解析布局、绑定视图
    mModel.addCallbacks(this, ...); // 2. 注册数据回调
    ...
}
```

`setupViews()` 是视图装配的总入口，核心是：

```java
setContentView(getLayoutID());   // 默认 R.layout.launcher
```

布局大致结构：

```
DragLayer (com.android.launcher3.views.DragLayer)
├── LauncherRootView
│   ├── Workspace (可分页的桌面)
│   │     ├── CellLayout (第 1 页，内含 BubbleTextView / FolderIcon / AppWidgetHostView)
│   │     ├── CellLayout (第 2 页)
│   │     └── PageIndicator / PageIndicatorDots
│   ├── Hotseat (底部常驻栏，本质也是 CellLayout 容器)
│   ├── AllAppsContainerView (应用抽屉，默认 INVISIBLE/GONE)
│   ├── RecentsView (QuickStep 的最近任务，位于 DragLayer 上层)
│   ├── HoverLayer / DragView (拖拽浮层)
│   └── 各种覆盖层：Folder 打开层、Widget 选择器、Popup 菜单、DropTarget 等
```

`setupViews()` 里还会：

- 创建 `DragController`，注册各个 `DragTarget`（`Workspace`、`Hotseat`、`Folder`、`Trash` 等）。
- 创建 `StateManager` / `LauncherStateManager`，注册 `LauncherState`（`NORMAL`、`ALL_APPS`、`OVERVIEW`、`EDIT`、`SPRING_LOADED`、`OVERVIEW_SPLIT_SELECT` 等）。
- 初始化 `Workspace` 的空页监听、翻页监听、长按进入编辑模式。
- `AllAppsContainerView` 懒加载，等 `bindAllApplications` 时才有数据。

### 5.2 onResume 触发加载

`Launcher.onResume()` 中的关键调用（简化）：

```java
@Override
protected void onResume() {
    super.onResume();
    mStateManager.moveToRestState();     // 进入 NORMAL 或上次的静息状态
    mModel.startLoader(...);             // 核心：启动/检查数据加载
    ...
}
```

为什么放在 `onResume` 而不是 `onCreate`？

- 冷启动时进程里还没有模型 → `startLoader` 起 `LoaderTask` 全量加载。
- 从其他应用返回时（`singleTask` 回到已有实例，走 `onNewIntent` → `onResume`），模型已经在内存 → `startLoader` 发现 `mModelLoaded == true`，只检查是否需要增量同步（比如应用列表、当前用户变化），不会重新全量读库。
- 这样保证"每次回到桌面，看到的是最新的"。

`startLoader()` 的逻辑可以概括为：

```java
public void startLoader(int currentScreen) {
    synchronized (mLock) {
        if (mStopped) return;
        if (mLoaderTask != null) {
            // 已有加载任务在跑
            return;
        }
        if (mModelLoaded) {
            // 已加载过：交给增量更新/校验逻辑
            ...
            return;
        }
        mLoaderTask = new LoaderTask(mApp.getContext(), currentScreen, flags);
        mIsLoading = true;
        sWorker.post(mLoaderTask);   // 工作线程执行
    }
}
```

> 版本差异：Android 12+ 的 `startLoader` / `LoaderTask` 细节（`LOADER_FLAG_SKIP_ICON_RELOAD`、`mLoaderTask.start()` 等）有调整，但"未加载 → LoaderTask；已加载 → 增量"这个判断不变。

---

## 6. 阶段三：LauncherModel.startLoader 与 LoaderTask

### 6.1 LoaderTask 的四个加载步骤

`LoaderTask.run()` 在 `LauncherModel.sWorker`（单线程 Executor）里执行。核心步骤：

```java
public void run() {
    if (mIsLoading) return;               // 防重入
    mIsLoading = true;
    try {
        // 1. 加载桌面（最重的一步）
        loadWorkspace();
        if (mStopped) return;

        // 2. 加载应用列表
        loadAllApps();
        if (mStopped) return;

        // 3. 加载 Widget 列表
        loadWidgets();
        if (mStopped) return;

        // 4. 加载固定快捷方式（deep shortcuts）
        loadDeepShortcuts();
        if (mStopped) return;

        // 5. 切回主线程：绑定数据到 UI
        runOnMainThread(() -> {
            if (mStopped) return;
            mModelLoaded = true;
            bindWorkspace(...);
            bindAllApps();
            finishBinding();
        });
    } finally {
        mIsLoading = false;
        mLoaderTask = null;
    }
}
```

四个步骤的先后关系可以理解为：**桌面骨架 → 应用数据 → 桌面小组件可选数据 → 快捷方式**。其中 `loadWorkspace` 和 `loadAllApps` 互不依赖，但 Launcher 先让桌面能显示，再补全应用抽屉。

### 6.2 loadWorkspace：读数据库的详细过程

`loadWorkspace()` 的职责是把 `launcher.db` 里的数据转换成 `BgDataModel` 里的对象。

#### 第 1 步：确保默认布局存在

```java
// LauncherProvider 里：如果数据库是空的，先写入默认桌面
mApp.getLauncherProvider().loadDefaultFavoritesIfNecessary();
```

触发时机：

- 首次开机（新用户、新设备）数据库为空。
- 升级版本后，`LauncherProvider` 的 DB 版本变化、或 `empty` 标记为真，可能重新生成默认布局。
- 用户"恢复默认布局"（设置里或开发者选项）。

内部会走 `DatabaseHelper` 事务，解析 `res/xml/default_workspace_*.xml`（例如 `default_workspace_5x5.xml`）：

```xml
<favorites xmlns:launcher="http://schemas.android.com/apk/res-auto">
    <favorite launcher:className="com.android.dialer/.DialtactsActivity"
              launcher:packageName="com.android.dialer"
              launcher:screen="1" launcher:x="0" launcher:y="0" />
    <folder launcher:title="@string/folder_tools" launcher:screen="1" launcher:x="2" launcher:y="0">
        <favorite ... />
    </folder>
    <appwidget launcher:packageName="com.android.deskclock"
               launcher:className="com.android.alarmclock.AnalogAppWidgetProvider"
               launcher:screen="1" launcher:x="0" launcher:y="2"
               launcher:spanX="3" launcher:spanY="2" />
    <search launcher:screen="1" launcher:x="0" launcher:y="4" ... />
</favorites>
```

解析器是 `DefaultLayoutParser`（旧）或 `DefaultLayoutProvider`（新），它把标签分别映射成：

| XML 标签 | 数据库 itemType | 说明 |
|---|---|---|
| `<favorite>` | `ITEM_TYPE_APPLICATION` / `ITEM_TYPE_SHORTCUT` | 应用或快捷方式 |
| `<folder>` | `ITEM_TYPE_FOLDER` | 文件夹，子项 container 指向文件夹 |
| `<appwidget>` | `ITEM_TYPE_APPWIDGET` | 小组件 |
| `<shortcut>` | `ITEM_TYPE_SHORTCUT` | 自定义快捷方式 |
| `<search>` | 搜索条 QSB（特殊 item） | 桌面搜索框 |

#### 第 2 步：读 workspaceScreens（页面）

```sql
SELECT _id, screenRank FROM workspaceScreens ORDER BY screenRank ASC;
```

结果是一组递增的 `screenId`，放到 `BgDataModel.workspaceScreens`。桌面第 0 页、第 1 页……不是按页号，而是按 `screenId` 对应的 rank 排列。

#### 第 3 步：读 favorites（图标/文件夹/小组件）

```sql
SELECT _id, itemType, container, screen, cellX, cellY, spanX, spanY,
       title, intent, icon, restored, profileId, rank, options,
       appWidgetId, appWidgetProvider, appWidgetProviderProfile
FROM favorites
ORDER BY container, screen, cellY, cellX, spanX, spanY, _id;
```

注意排序不是随意的：按容器、页、格子位置排序，保证后面的绑定和布局稳定。

遍历 Cursor 时根据 `container` / `itemType` 分流：

| 数据 | 判断条件 | 生成对象 | 放入 BgDataModel |
|---|---|---|---|
| 桌面图标/快捷方式 | `container == CONTAINER_DESKTOP` | `WorkspaceItemInfo` / `AppInfo` | `workspaceItems`、`itemsIdMap` |
| Hotseat 图标 | `container == CONTAINER_HOTSEAT` | `WorkspaceItemInfo` | `workspaceItems`、`itemsIdMap` |
| 文件夹 | `itemType == ITEM_TYPE_FOLDER` | `FolderInfo` | `folders`、`itemsIdMap` |
| 文件夹子项 | `container <= CONTAINER_FOLDER_START` | `WorkspaceItemInfo` | 挂到对应 `FolderInfo.contents` |
| 小组件 | `itemType == ITEM_TYPE_APPWIDGET` / `ITEM_TYPE_CUSTOM_APPWIDGET` | `LauncherAppWidgetInfo` | `appWidgets`、`itemsIdMap` |
| 搜索框/特殊 item | 特殊 itemType | `SearchItemInfo` 等 | `workspaceItems` |

同时还要做的校验和修正：

- **Intent 校验**：解析 `intent` URI，检查目标包是否已安装、Activity 是否还存在；已卸载的图标标记为需要清理或从数据库删除（`ItemInfo.FLAG_RESTORE_IN_PROGRESS` / `requiresDbUpdate` 等机制）。
- **组件改名**：应用升级后 Activity 类名变化（`PackageManager` 的 `ACTION_PACKAGE_CHANGED` 或 `LauncherApps` 的 `getActivityList` 映射），老图标 intent 可能需要映射到新的 component（`LauncherModel` 里有 component 映射/修复逻辑）。
- **恢复状态**：`restored` 列 = 0 的 item（还没被用户/系统恢复到可用状态）要处理；备份恢复过程中还有"待恢复"标记。
- **用户校验**：多用户/Work Profile 下校验 `profileId` 是否仍然存在、是否已解锁（用户锁定状态由 `UserManager` 管理）。
- **Widget 校验**：`LauncherAppWidgetInfo` 通过 `AppWidgetManager` 检查 `appWidgetId` 是否还有效；无效的 widget 会被删除，触发 `onWidgetRestored` 等恢复逻辑。

#### 第 4 步：构建文件夹与页面关联

- 先读到 `FolderInfo`，再把它的子项（`container` 指向文件夹 id）按 `rank` 放进 `FolderInfo.contents`。
- `BgDataModel.folders` 保存所有文件夹，`itemsIdMap` 用 id 索引所有 item，方便 `Workspace` 按 id 查找或做 diff。

> 小细节：`CONTAINER_DESKTOP = -100`，`CONTAINER_HOTSEAT = -101`，文件夹容器 id 通常是 `CONTAINER_FOLDER_START (-1000) - folderId` 之类的负数区间；新版本还新增了预测行、ALL_APPS 容器等常量，以 `LauncherSettings.Favorites` 源码为准。

### 6.3 loadAllApps：构建应用抽屉列表

```java
private void loadAllApps() {
    final LauncherApps launcherApps = mApp.getContext().getSystemService(LauncherApps.class);
    final List<UserHandle> profiles = launcherApps.getProfiles();
    mBgAllAppsList.clear();
    for (UserHandle user : profiles) {
        final List<LauncherActivityInfo> apps = launcherApps.getActivityList(null, user);
        if (apps == null) continue;
        for (LauncherActivityInfo app : apps) {
            // 过滤当前用户、过滤系统隐藏应用、过滤不可用组件
            mBgAllAppsList.add(new AppInfo(app, user, ...), ...);
        }
    }
    mBgAllAppsList.sort();   // 按标题排序（部分版本在 AllAppsList 内部维护）
}
```

要点：

- 应用列表**不存数据库**，每次都从 `LauncherApps` 服务查。数据库只存"用户摆到桌面上的东西"。
- `LauncherActivityInfo` 提供 `applicationInfo`、`label`、`icon`、`componentName`、`user` 等。
- `AppInfo` 的图标是延迟加载的：`AppInfo.getIcon(context)` / `IconCache.getIcon(...)`，加载过程中会触发 `IconCache` 回写。
- 排序规则：默认按 `title` 字母序（`Collator` 本地化排序），可以按"安装时间/最近使用"等策略（Launcher3 支持 `AppInfoComparator` 的不同实现）。
- 过滤规则：`<queries>`/`LauncherApps.getActivityList` 只返回有 `LAUNCHER` category 的 Activity；`isEnabled`、`isSystemApp`、`user` 锁定等条件另算。

### 6.4 loadWidgets 与 loadDeepShortcuts

- `WidgetsModel.update(context, ...)` 通过 `AppWidgetManager.getInstalledProviders()` / `WidgetManagerHelper.getAllProviders(user)` 拿到所有 `AppWidgetProviderInfo`，按包名/组件/用户整理成 `WidgetItem`。这一步和桌面上的 `LauncherAppWidgetInfo` 是两回事：一个是"可选的 widget 目录"，一个是"已经摆到桌面的 widget 实例"。
- `loadDeepShortcuts` 用 `LauncherApps.getShortcuts(...)` 查询当前固定的快捷方式（长按图标弹出的弹出菜单中固定的那些），放到 `BgDataModel.deepShortcutMap`。

### 6.5 工作线程与主线程的切换

- `LoaderTask` 在 `LauncherModel.sWorker` 执行（`Executors.newSingleThreadExecutor` 或 `HandlerThread`，不同版本实现不同），**不能碰 View**。
- 需要更新 UI 时通过 `runOnMainThread(Runnable)`（内部 `Handler(Looper.getMainLooper())` 或 `Executors` 包装）切回主线程。
- 加载过程中 `Launcher` 可能已经 `onStop`/`onDestroy`，所以有 `mStopped` 标志，每个阶段后都 `verifyNotStopped()` / 检查停止，避免把数据绑定到已销毁的 Activity。

---

## 7. 阶段四：LauncherProvider 与数据库

### 7.1 数据库文件与表

- 数据库文件名：`launcher.db`（`LauncherFiles.LAUNCHER_DB`），位于 Launcher 应用私有目录 `/data/data/<launcher包名>/databases/launcher.db`。
- `LauncherProvider` 是 `ContentProvider`，authority 通常是 `com.android.launcher3.settings`（或 `<applicationId>.settings`）。
- 两张核心表：

**favorites（桌面元素表）**

| 列 | 类型 | 含义 |
|---|---|---|
| `_id` | INTEGER | item 唯一 id（自增，新版本是 int 范围） |
| `title` | TEXT | 显示名称（应用可能是空，取 `AppInfo.title`） |
| `intent` | TEXT | 启动 Intent 的 URI 字符串（应用/快捷方式） |
| `itemType` | INTEGER | 见下方 itemType 表 |
| `container` | INTEGER | 所属容器：桌面、Hotseat、文件夹… |
| `screen` | INTEGER | 所在页的 screenId（对应 `workspaceScreens._id`） |
| `cellX` / `cellY` | INTEGER | 在网格中的列/行坐标 |
| `spanX` / `spanY` | INTEGER | 跨列/跨行（widget 和文件夹大小） |
| `icon` | BLOB/TEXT | 图标（旧版本存图标名/自定义图标） |
| `restored` | INTEGER | 是否已从备份恢复完成 |
| `profileId` | INTEGER | 用户/工作资料 id |
| `rank` | INTEGER | 排序（文件夹内子项、Hotseat 顺序等） |
| `options` | BLOB | `WidgetOptions`（widget 的配置项） |
| `appWidgetId` | INTEGER | 系统 `AppWidgetManager` 分配的 widget id |
| `appWidgetProvider` | TEXT | widget 提供者的 ComponentName（扁平化字符串） |

**workspaceScreens（页面表）**

| 列 | 类型 | 含义 |
|---|---|---|
| `_id` | INTEGER | screenId |
| `screenRank` | INTEGER | 页的显示顺序 |

### 7.2 itemType 与 container 常量

`LauncherSettings.Favorites` 中（数值以实际源码为准，版本间可能新增）：

```java
public static final int ITEM_TYPE_APPLICATION   = 0;
public static final int ITEM_TYPE_SHORTCUT      = 1;
public static final int ITEM_TYPE_FOLDER        = 2;
public static final int ITEM_TYPE_APPWIDGET     = 4;
public static final int ITEM_TYPE_CUSTOM_APPWIDGET = 5;
public static final int ITEM_TYPE_DEEP_SHORTCUT = 6;
public static final int ITEM_TYPE_QSB           = 7;   // 搜索条等

public static final int CONTAINER_DESKTOP       = -100;
public static final int CONTAINER_HOTSEAT       = -101;
public static final int CONTAINER_ALL_APPS      = -102; // 新版本
public static final int CONTAINER_WIDGETS       = -103; // 新版本
public static final int CONTAINER_FOLDER_START  = -1000; // 文件夹容器区间
```

为什么 `container` 用负数？因为 item 的 `_id` 是正数，用负数作容器 id 就能在同一个字段里同时表示"桌面/Hotseat/文件夹"而不冲突。

### 7.3 写入路径：UI 操作怎么落库

在 `Workspace` 上拖动图标、添加 widget、新建文件夹后，最终由 `ModelWriter`（`LauncherModel.getWriter()`）或 `LauncherModel.addItemToDatabase` / `DatabaseHelper` 写入：

```
用户操作（拖拽/添加/删除）
   │
   ▼
Workspace / DragController / Folder 等 UI 逻辑
   │ 调用
   ▼
LauncherModel.addItemToDatabase(...) / ModelWriter
   │ 通过 ContentResolver
   ▼
LauncherProvider（insert / update / delete / bulkInsert）
   │
   ▼
launcher.db (favorites / workspaceScreens)
```

注意：写入之后**内存模型也要同步更新**，通常紧接着更新 `BgDataModel` 或等下一次加载；很多操作通过 `ModelWriter` 先把 DB 写入排队，然后在工作线程执行。

### 7.4 迁移与升级

`LauncherProvider.DatabaseHelper.onUpgrade()` 负责版本迁移：

- 旧版本 `launcher.db` 的表结构可能没有 `profileId`、`rank`、`appWidgetProviderProfile` 等列，需要 `ALTER TABLE`。
- 大版本升级时可能有 `convertDatabase`、`addProfileId`、`migrate` 等迁移函数。
- 迁移失败/数据损坏时的兜底：清空重建（会丢桌面布局，所以要有容错）。
- 还可以通过 `LauncherProvider` 的 `call()` 方法做特殊操作（如 `METHOD_LOAD_DEFAULT_FAVORITES`、`METHOD_CLEAR_AND_RELOAD`、`METHOD_GET_COUNT` 等，具体常量看 `LauncherSettings.Settings`）。

---

## 8. 阶段五：从 BgDataModel 绑定到 UI

### 8.1 回调接口

`LauncherModel.Callbacks` 是 Model 与 Launcher 之间的契约。简化后的方法集合：

```java
public interface Callbacks {
    void startBinding();
    void bindItems(List<ItemInfo> shortcuts, boolean forceAnimateIcons);
    void bindWorkspaceScreens(ArrayList<Long> workspaceScreens);   // 新版本签名可能不同
    void bindFolders(HashMap<Long, FolderInfo> folders);
    void bindWidgets();
    void bindAllApplications(ArrayList<AppInfo> apps);
    void bindDeepShortcuts();
    void finishBindingItems(boolean isUpgrade);
    ...
}
```

`Launcher` 实现这些方法，核心工作是把数据分发给各个 View：

| 回调 | Launcher 中做的事情 |
|---|---|
| `startBinding()` | 标记开始绑定，防止用户操作；`mWorkspace.setBinding(true)` |
| `bindWorkspaceScreens(screens)` | 给 `Workspace` 设置页面列表，创建/删除 `CellLayout` |
| `bindItems(items)` | 把 `WorkspaceItemInfo` 转成 `BubbleTextView`，把 `FolderInfo` 转成 `FolderIcon`，插入 `Workspace`/`Hotseat` |
| `bindFolders(folders)` | 更新文件夹对象内容（文件夹可能已经通过 bindItems 创建了图标） |
| `bindWidgets()` | 对 `LauncherAppWidgetInfo` 调用 `AppWidgetHost.createView(...)` 创建 `AppWidgetHostView` 并放置到桌面 |
| `bindAllApplications(apps)` | `mAppsView.setApps(apps)`，更新应用抽屉列表 |
| `bindDeepShortcuts()` | 更新 `ShortcutManager` 相关的固定快捷方式 |
| `finishBindingItems(isUpgrade)` | 结束绑定：恢复页面、刷新页指示器、通知 `Workspace` 加载完成、隐藏进度、`mStateManager` 回到静息状态 |

### 8.2 Workspace 如何"摆"图标

绑定过程中，`Workspace.bindItems` / `addInScreen` 大致做：

1. 计算目标位置：`container`、`screenId`、`cellX/cellY`、`spanX/spanY`。
2. 检查该格子是否被占用（`CellLayout.isOccupied`），处理重叠/越界的情况（`findEmptyCell` 挪位或丢弃）。
3. 创建对应的 View：
   - 应用/快捷方式 → `BubbleTextView`（`IconCache` 提供图标）。
   - 文件夹 → `FolderIcon`。
   - Widget → `AppWidgetHostView`（`AppWidgetHost.createView`）。
4. 设置 `LayoutParams`，`addView` 到 `CellLayout`。
5. 设置 `ItemInfo` 与 View 的关联（`view.getTag()` 存 `ItemInfo` 或 `view.setTag(R.id.tag_item_info, ...)`），为后续点击、长按、拖拽提供数据。

### 8.3 首次加载完成后的动作

`Launcher.finishBindingItems(boolean isUpgrade)` 里：

- `mWorkspace.onFinishBindingItems()`：结束加载态，允许拖拽/长按。
- 恢复页面：
  - 如果是 `onCreate` 之后第一次加载，用 Intent 带来的 page（如从 Google 搜索/设置跳转指定页）或上次保存的 `restorePage`。
  - 从其他应用返回：保持 `Workspace` 当前页，不重置。
  - `Overview`（最近任务）状态下返回桌面：由 `StateManager` 处理过渡。
- 重新计算页指示器、刷新 `Hotseat`、更新 Shortcuts。
- 触发 `LauncherState` 结束加载动画（loading 遮罩消失）。

---

## 9. 数据模型：ItemInfo 家族与 BgDataModel

### 9.1 ItemInfo 继承体系

```
ItemInfo                     （id, itemType, container, screenId, cellX, cellY, spanX, spanY,
 │                            title, user, status, requiresDbUpdate…）
 ├── ItemInfoWithIcon        （icon, iconColor）
 │    ├── WorkspaceItemInfo  （intent, contentDescription, options, isWidget…）
 │    └── AppInfo            （componentName, intent, targetComponent, title, icon）
 ├── FolderInfo              （contents: ArrayList<ItemInfo>, previewItems, folderLabel…）
 ├── LauncherAppWidgetInfo   （appWidgetId, hostView, providerName, bindOptions, restoreStatus…）
 └── SearchItemInfo / 其他特殊类型（QSB 等）
```

- `ItemInfo` 的 `screenId` 是页面 id（不是页索引！从 `workspaceScreens` 表来）。
- `AppInfo` 与 `WorkspaceItemInfo` 的区别：`AppInfo` 是从 `LauncherApps` 查出来的"应用目录条目"；`WorkspaceItemInfo` 是"放在桌面上的一个快捷方式/图标"，两者都可以通过 `componentName`/`intent` 关联，但生命周期不同。

### 9.2 BgDataModel 关键字段

```java
public class BgDataModel {
    public final SparseArray<ItemInfo> itemsIdMap = new SparseArray<>();     // id -> item
    public final ArrayList<ItemInfo> workspaceItems = new ArrayList<>();     // 桌面 + Hotseat + 文件夹子项
    public final ArrayList<LauncherAppWidgetInfo> appWidgets = new ArrayList<>();
    public final ArrayList<FolderInfo> folders = new ArrayList<>();
    public final ArrayList<Long> workspaceScreens = new ArrayList<>();       // 页面 screenId
    public final HashMap<ComponentName, List<WorkspaceItemInfo>> deepShortcutMap = new HashMap<>();
    public final WidgetsModel widgetsModel = new WidgetsModel();
}
```

`BgDataModel` 是**工作线程写、主线程读**的共享数据。读取前要 `synchronized (mBgDataModel)`（或者依赖 `LauncherModel` 的锁），写入前也要加锁。这是排查"数据不一致/并发修改异常"时要特别注意的地方。

### 9.3 AllAppsList

- 维护 `ArrayList<AppInfo> data`，以及按 package 分类的 `ArrayList<String> packages`。
- 方法：`add(AppInfo, ...)`、`updatePackage(...)`、`removePackage(...)`、`addPackage(...)`、`clear()`、`setFlags(...)`。
- 应用安装/卸载/更新时，`PackageUpdatedTask` 通过 `LauncherApps.getActivityList(pkg, user)` 查询该包的所有 Activity，再对 `AllAppsList` 做 add/update/remove。

---

## 10. 首次加载完成后的增量更新

### 10.1 LauncherApps 回调 → ModelUpdateTask

应用变化不会重新跑 `LoaderTask`，而是走增量任务：

```java
// LauncherModel 内部
private final LauncherApps.Callback mLauncherAppsCallback = new LauncherApps.Callback() {
    @Override
    public void onPackageAdded(String packageName, UserHandle user) {
        enqueueModelUpdateTask(new PackageUpdatedTask(PackageUpdatedTask.OP_ADD, user, packageName));
    }
    @Override
    public void onPackageRemoved(String packageName, UserHandle user) {
        enqueueModelUpdateTask(new PackageUpdatedTask(PackageUpdatedTask.OP_REMOVE, user, packageName));
    }
    @Override
    public void onPackageChanged(String packageName, UserHandle user) {
        enqueueModelUpdateTask(new PackageUpdatedTask(PackageUpdatedTask.OP_UPDATE, user, packageName));
    }
    ...
};
```

`enqueueModelUpdateTask(ModelUpdateTask task)` 的流程：

1. 任务排队到 `sWorker`（工作线程）。
2. 执行前在主线程等待 `ensureRunningOnMainThread`/`waitForIdle`（如果 LoaderTask 还在跑，会等它完成）。
3. `task.init(app, dataModel, appsList)` 注入当前模型。
4. `task.run()` 修改模型（可能也会写 DB）。
5. 通过 `runOnMainThread` 切回主线程，调用 `Callbacks` 的通知方法（如 `bindAllApplications`、`bindItems`）更新 UI。

### 10.2 常见增量任务

| 任务 | 触发 | 作用 |
|---|---|---|
| `PackageUpdatedTask` | 应用安装/卸载/更新/存储可用性变化 | 更新 `AllAppsList`；更新桌面上指向该包的 item；卸载时移除对应图标/文件夹子项/widget |
| `AppWidgetsUpdatedTask` | widget 提供者增删 | 更新 `WidgetsModel`，通知 widget 选择器 |
| `WidgetsRestoredTask` | 系统备份恢复 widget | 把 `pending` widget 绑定到 `AppWidgetHost` |
| `BindWorkspaceItemsTask` | 局部 item 变化 | 只绑定变化的 item |
| `AddWorkspaceItemsTask` | 添加 item 到桌面/Hotseat | 更新模型 + 写 DB + 绑定 |
| `RemoveItemsTask` | 删除 item | 更新模型 + 写 DB + 通知 UI 移除 |
| `LoadFolderIconTask` | 文件夹图标需要重绘 | 重新生成文件夹预览图标 |
| `ShortcutChangedTask` / `DeepShortcutUpdatedTask` | 固定快捷方式变化 | 更新固定快捷方式 |
| `UserLockChangedTask` | 用户解锁/锁定 | 刷新该用户的应用与图标 |

> 类名在不同版本可能调整（例如 `PackageUpdatedTask` 在 `LauncherModel` 内部类还是 `com.android.launcher3.model` 包下），在 Android Studio 里全局搜索 `enqueueModelUpdateTask` 就能看到所有任务。

### 10.3 主线程绑定：只更新变化部分

增量更新不会调用 `finishBindingItems`，而是只通知受影响的回调：

- 只改了应用抽屉 → `bindAllApplications(mBgAllAppsList.data)`
- 只改了桌面几个图标 → `bindItems(changedItems, false)` 或 `bindWorkspaceItems(...)`
- 只改了 widget → `bindWidgets()`
- 删除 → `removeItems` / `bindWorkspaceComponentsRemoved`

---

## 11. 完整时序图

```
System/AMS        Launcher(进程)        LauncherModel         LauncherProvider       工作线程(LoaderTask)
   │                  │                     │                      │                      │
   │  HOME Intent     │                     │                      │                      │
   ├─────────────────▶│                     │                      │                      │
   │                  │ Application.onCreate│                      │                      │
   │                  │ getInstance()       │                      │                      │
   │                  ├────────────────────▶│ register LauncherApps│                      │
   │                  │                     │ callbacks            │                      │
   │                  │                     │                      │                      │
   │                  │ Launcher.onCreate   │                      │                      │
   │                  ├─ setupViews()       │                      │                      │
   │                  ├─ addCallbacks(this) ┤                      │                      │
   │                  │                     │                      │                      │
   │                  │ Launcher.onResume   │                      │                      │
   │                  ├─ startLoader()─────▶│                      │                      │
   │                  │                     │ new LoaderTask       │                      │
   │                  │                     ├──────────────────────┼─────────────────────▶│
   │                  │                     │                      │  loadWorkspace()     │
   │                  │                     │                      │◀────query────────────┤
   │                  │                     │                      │  favorites/screens   │
   │                  │                     │                      │  (empty→默认布局)     │
   │                  │                     │                      │                      │
   │                  │                     │                      │  loadAllApps()       │
   │                  │                     │                      │  LauncherApps.getActivityList()
   │                  │                     │                      │                      │
   │                  │                     │                      │  loadWidgets/Shortcuts
   │                  │                     │                      │                      │
   │                  │                     │  runOnMainThread()   │                      │
   │                  │◀────────────────────┤  startBinding()      │                      │
   │                  │◀────────────────────┤  bindWorkspace...    │                      │
   │                  │◀────────────────────┤  bindAllApplications │                      │
   │                  │◀────────────────────┤  finishBindingItems()│                      │
   │                  │                     │                      │                      │
   │  (后续事件)       │                     │                      │                      │
   │  应用安装/更新    │                     │  enqueueModelUpdateTask                     │
   │                  │                     ├──────────────────────┼─────────────────────▶│
   │                  │◀────────────────────┤  bindAllApplications/bindItems              │
```

---

## 12. 调试与验证手段

### 12.1 看当前桌面是哪个 Launcher / 哪个 Activity

```bash
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
# 或
adb shell dumpsys activity activities | grep -i -A3 "launcher"
adb shell dumpsys activity top | head -n 20
```

### 12.2 强制重启 Launcher / 模拟冷启动

```bash
adb shell am force-stop com.android.launcher3
adb shell am start -n com.android.launcher3/.Launcher      # 包名/Activity 按实际设备替换
# Home 键：
adb shell input keyevent KEYCODE_HOME
```

### 12.3 看 Launcher 数据库

```bash
# 需要 root 或 debuggable 版本
adb shell run-as com.android.launcher3 ls databases/
adb shell run-as com.android.launcher3 sqlite3 databases/launcher.db "select _id,itemType,container,screen,cellX,cellY,title,intent from favorites limit 20;"
adb shell run-as com.android.launcher3 sqlite3 databases/launcher.db "select * from workspaceScreens;"

# 也可以直接 pull 出来
adb exec-out run-as com.android.launcher3 cat databases/launcher.db > launcher.db
```

用 DB Browser for SQLite 打开 `launcher.db`，查看 `favorites` 的 `container`、`screen`、`cellX/cellY` 会非常直观。

### 12.4 通过 ContentProvider 查询

```bash
adb shell content query --uri content://com.android.launcher3.settings/favorites
```

（authority 以实际设备为准；部分版本有权限限制。）

### 12.5 日志

Launcher3 关键 log tag：

| tag | 内容 |
|---|---|
| `Launcher` | Activity 相关 |
| `LauncherModel` | LoaderTask、模型加载、增量任务 |
| `LauncherProvider` | DB 操作 |
| `LoaderTask` | 加载步骤（部分版本用 `LauncherModel` 输出） |
| `IconCache` | 图标缓存 |
| `Launcher.Workspace` / `Workspace` | 绑定、拖拽、页面切换 |

```bash
adb logcat -s LauncherModel Launcher LauncherProvider DbIconCache
```

### 12.6 看 View 树 / 是否加载完成

```bash
adb shell dumpsys activity top | grep -A 80 "View Hierarchy" | head -n 100
```

或用 Layout Inspector（Android Studio）查看 `Workspace`、`CellLayout` 的子 View 与绑定的 `ItemInfo`。

### 12.7 常见"桌面异常"的定位思路

| 现象 | 优先排查 |
|---|---|
| 桌面空白/只有壁纸 | 是否卡在加载中？看 `LauncherModel` 日志；DB 是否损坏/为空；`LoaderTask` 是否异常退出；`bindItems` 是否抛异常 |
| 图标显示默认机器人 | 图标缓存/包被卸载/图标资源读取失败；检查 `IconCache` 日志、`PackageManager` 状态 |
| 桌面布局错乱 | `DeviceProfile`/IDP 配置变更、`favorites` 里 `cellX/cellY` 越界或重叠、升级迁移失败 |
| 换了 Launcher 后旧数据不生效 | 数据库是各自应用私有的；不同 Launcher 不共享 `launcher.db` |
| 新装应用桌面不出现 | 正常：新应用默认只在应用抽屉；需要拖到桌面才写 `favorites` |
| 卸载应用后桌面残留图标 | 检查 `PackageUpdatedTask` 是否处理了 `OP_REMOVE`，以及应用是否还能在 `LauncherApps` 查到（残留包/禁用） |

---

## 13. 常见问题 FAQ

### Q1：为什么桌面图标能存在数据库里，但应用抽屉里没存？

因为桌面是**用户自定义布局**，必须持久化；应用抽屉是**系统中已安装应用的投影**，由 `LauncherApps` 实时查询，不需要也不应该持久化（否则安装/卸载/更新后数据会过期）。

### Q2：`LauncherModel` 和 `LauncherProvider` 的正确分工？

- `LauncherProvider`：纯粹的持久化层（SQLite + ContentProvider），不关心 View，也不主动加载应用列表。
- `LauncherModel`：加载和协调层，读 DB、查系统服务、维护内存模型、调度增量更新，并通过 `Callbacks` 通知 UI。
- `BgDataModel`：内存模型，工作线程与主线程共享，必须加锁访问。

### Q3：为什么 Launcher 启动有"加载中"延迟？怎么优化？

首次加载耗时主要是：

1. 数据库查询 + 反序列化 `ItemInfo`；
2. `LauncherApps.getActivityList()` 返回所有应用（应用多时耗时）；
3. 图标加载（`IconCache` 首次解析 `LauncherActivityInfo.getIcon`）；
4. Widget 列表查询、快捷方式查询。

优化方向：

- 常用图标提前缓存、`IconCache` DB 命中；
- 延迟加载应用抽屉（设为 GONE，需要时再绑定）；
- `LoaderTask` 分阶段绑定：先绑定桌面，再绑应用抽屉（`bindItems` 可在 `bindAllApplications` 之前）；
- 减少数据库查询列、避免在主线程做 IO。

### Q4：桌面图标位置存在哪？旋转屏幕后为什么布局变了？

`favorites` 的 `cellX/cellY/screen`。旋转后 `DeviceProfile` 重新计算行列数（横屏列数更多），`Workspace` 会重新布局；超出新网格的 item 可能被挪位或放入"溢出"页。相关逻辑在 `DeviceProfile`、`Workspace.onConfigurationChanged`、`CellLayout` 中。

### Q5：多用户 / Work Profile 下数据怎么区分？

`favorites` 的 `profileId` 列区分用户；`UserHandle` 用于 `LauncherApps.getActivityList` 和 `IconCache` 的 key。用户锁定（未解锁）时，该用户的数据不能加载（`UserManager.isUserUnlocked`）。

### Q6：备份恢复时桌面怎么恢复？

- 系统 `BackupManager`/`FullBackup` 会备份 `launcher.db` 与相关文件。
- 恢复完成后，Launcher 启动时加载 DB，但 widget 等需要重新绑定：`LauncherModel` 里有 `WidgetsRestoredTask` / `restore` 相关逻辑，把 `restored=0` 的 pending widget 绑定到 `AppWidgetHost`。
- 应用图标在恢复时可能还没安装完，所以 `launcher.db` 里的 item 先以 `restored` 标记存在，待包可用时再由增量任务修复。

### Q7：如何快速验证"多文件/模块"相关的改动有没有生效？

以 Launcher 为例，没有 AOSP 整编环境时，常见做法：

- 把 Launcher3 源码作为 Android Studio 的 module 引入，配置 `productFlavors`（`aosp`/`quickstep`）与依赖；
- 或通过 `adb install` 一个可独立编译的 Launcher 变体（注意系统签名/权限）；
- 查看改动是否生效：`adb shell dumpsys package com.android.launcher3 | grep versionName`、`adb logcat` 看日志、`adb shell am force-stop` 后重新启动。

### Q8：想看"某个应用被卸载后桌面做了什么"，从哪里入手？

1. `LauncherModel.mLauncherAppsCallback.onPackageRemoved` → `PackageUpdatedTask(OP_REMOVE)`；
2. 任务里从 `AllAppsList` 移除该包的应用；
3. 遍历 `BgDataModel.workspaceItems` / `folders` / `appWidgets`，删除属于该包/用户的 item；
4. 通过 `ModelWriter` 删除 DB 中的对应行；
5. 主线程调用 `bindAllApplications` / `removeItems` 更新 View。

从这个链路能串起 Model、DB、View 三层。
