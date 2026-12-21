package com.test.app.democode.launcher

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import com.test.app.democode.launcher.data.LauncherProvider
import com.test.app.democode.launcher.model.AppInfo
import com.test.app.democode.launcher.model.FolderInfo
import com.test.app.democode.launcher.model.ItemInfo
import com.test.app.democode.launcher.model.LauncherSettings
import com.test.app.democode.launcher.model.LauncherState
import com.test.app.democode.launcher.model.WorkspaceItemInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 对应 AOSP 的 LauncherModel：
 *  - 工作线程上执行 LoaderTask（首次全量加载）
 *  - 监听 LauncherApps 的应用变化（增量更新）
 *  - 维护 BgDataModel / AllAppsList 的内存状态，通过 StateFlow 通知 UI
 *  - 通过 ContentResolver 读写 LauncherProvider 的数据库
 */
class LauncherModel(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val loadMutex = Mutex()

    private val _state = MutableStateFlow(LauncherState())
    val state: StateFlow<LauncherState> = _state

    @Volatile
    private var modelLoaded = false

    private val launcherApps: LauncherApps =
        appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    private val launcherAppsCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refreshPackages()
        override fun onPackageAdded(packageName: String, user: UserHandle) = refreshPackages()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refreshPackages()
        override fun onPackagesAvailable(
            packageNames: Array<String>,
            user: UserHandle,
            replacing: Boolean
        ) = refreshPackages()

        override fun onPackagesUnavailable(
            packageNames: Array<String>,
            user: UserHandle,
            replacing: Boolean
        ) = refreshPackages()
    }

    init {
        launcherApps.registerCallback(launcherAppsCallback, mainHandler)
    }

    /**
     * 对应 Launcher.onResume 里的 mModel.startLoader()：
     * 没加载过就起 LoaderTask 全量加载；加载过则只刷新应用列表。
     */
    fun startLoader(forceReload: Boolean = false) {
        scope.launch {
            loadMutex.withLock {
                if (!modelLoaded || forceReload) {
                    loadWorkspace()
                    loadAllApps()
                    modelLoaded = true
                    _state.value = _state.value.copy(loading = false)
                } else {
                    loadAllApps()
                }
            }
        }
    }

    /**
     * 对应 LoaderTask.loadWorkspace()：
     * 数据库为空时先写默认布局，然后分别读 workspaceScreens 和 favorites。
     */
    private fun loadWorkspace() {
        val resolver = appContext.contentResolver
        val existing = resolver.query(
            LauncherProvider.favoritesUri(appContext), null, null, null, null
        )?.use { it.count } ?: 0
        if (existing == 0) {
            writeDefaultLayout()
        }

        val screens = mutableListOf<Long>()
        resolver.query(
            LauncherProvider.screensUri(appContext),
            null, null, null, "screenRank ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                screens += cursor.getLong(cursor.getColumnIndexOrThrow("_id"))
            }
        }

        val desktopItems = mutableListOf<ItemInfo>()
        val folderChildren = mutableMapOf<Long, MutableList<WorkspaceItemInfo>>()
        val folders = mutableListOf<FolderInfo>()

        resolver.query(
            LauncherProvider.favoritesUri(appContext),
            null, null, null,
            "container, screen, cellY, cellX, _id"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow("_id"))
                val title = cursor.getString(cursor.getColumnIndexOrThrow("title")).orEmpty()
                val intent = cursor.getString(cursor.getColumnIndexOrThrow("intent"))
                val itemType = cursor.getInt(cursor.getColumnIndexOrThrow("itemType"))
                val container = cursor.getInt(cursor.getColumnIndexOrThrow("container"))
                val screen = cursor.getLong(cursor.getColumnIndexOrThrow("screen"))
                val cellX = cursor.getInt(cursor.getColumnIndexOrThrow("cellX"))
                val cellY = cursor.getInt(cursor.getColumnIndexOrThrow("cellY"))

                if (container <= CONTAINER_FOLDER_START) {
                    val folderId = folderIdFromContainer(container)
                    folderChildren.getOrPut(folderId) { mutableListOf() }.add(
                        WorkspaceItemInfo(
                            id = id,
                            container = container,
                            screenId = screen,
                            cellX = 0,
                            cellY = 0,
                            title = title,
                            intentUri = intent.orEmpty(),
                            component = componentFrom(intent)
                        )
                    )
                    continue
                }

                if (itemType == LauncherSettings.ITEM_TYPE_FOLDER) {
                    folders += FolderInfo(
                        id = id,
                        container = container,
                        screenId = screen,
                        cellX = cellX,
                        cellY = cellY,
                        title = title
                    )
                } else {
                    desktopItems += WorkspaceItemInfo(
                        id = id,
                        container = container,
                        screenId = screen,
                        cellX = cellX,
                        cellY = cellY,
                        title = title,
                        intentUri = intent.orEmpty(),
                        component = componentFrom(intent)
                    )
                }
            }
        }

        val filledFolders = folders.map { folder ->
            folder.copy(contents = folderChildren[folder.id].orEmpty())
        }
        _state.value = _state.value.copy(screens = screens, items = desktopItems + filledFolders)
    }

    /**
     * 对应 LoaderTask.loadAllApps()：
     * 应用列表不存数据库，每次从系统的 LauncherApps 查询。
     */
    private fun loadAllApps() {
        val apps = mutableListOf<AppInfo>()
        for (user in launcherApps.profiles) {
            val activities: List<LauncherActivityInfo> = launcherApps.getActivityList(null, user)
            for (activity in activities) {
                val component = activity.componentName
                val label = activity.label?.toString()?.takeIf { it.isNotBlank() }
                    ?: activity.applicationInfo.loadLabel(appContext.packageManager).toString()
                apps += AppInfo(
                    component = component,
                    label = label,
                    intentUri = Intent.makeMainActivity(component).toUri(Intent.URI_INTENT_SCHEME)
                )
            }
        }
        apps.sortBy { it.label.lowercase() }
        _state.value = _state.value.copy(allApps = apps)
    }

    private fun refreshPackages() {
        scope.launch {
            loadMutex.withLock {
                loadAllApps()
            }
        }
    }

    /**
     * 对应 LoaderTask 里“数据库为空 -> 生成默认桌面布局”。
     * 默认布局：第 0 页放前 12 个应用，Hotseat 放前 5 个应用。
     */
    private fun writeDefaultLayout() {
        val resolver = appContext.contentResolver
        val screenId = 1L
        resolver.insert(
            LauncherProvider.screensUri(appContext),
            ContentValues().apply {
                put("_id", screenId)
                put("screenRank", 0)
            }
        )

        val apps = queryLauncherActivities()
        if (apps.isEmpty()) return

        val values = mutableListOf<ContentValues>()
        apps.take(12).forEachIndexed { index, app ->
            values += ContentValues().apply {
                put("title", app.label)
                put("intent", app.intentUri)
                put("itemType", LauncherSettings.ITEM_TYPE_APPLICATION)
                put("container", LauncherSettings.CONTAINER_DESKTOP)
                put("screen", screenId)
                put("cellX", index % LauncherSettings.GRID_COLUMNS)
                put("cellY", index / LauncherSettings.GRID_COLUMNS)
                put("rank", index)
            }
        }
        apps.take(LauncherSettings.HOTSEAT_SIZE).forEachIndexed { index, app ->
            values += ContentValues().apply {
                put("title", app.label)
                put("intent", app.intentUri)
                put("itemType", LauncherSettings.ITEM_TYPE_APPLICATION)
                put("container", LauncherSettings.CONTAINER_HOTSEAT)
                put("screen", 0)
                put("cellX", index)
                put("cellY", 0)
                put("rank", index)
            }
        }
        resolver.bulkInsert(LauncherProvider.favoritesUri(appContext), values.toTypedArray())
    }

    private fun queryLauncherActivities(): List<AppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = appContext.packageManager.queryIntentActivities(
            intent,
            PackageManager.ResolveInfoFlags.of(0)
        )
        return resolveInfos
            .filter { it.activityInfo.packageName != appContext.packageName }
            .map {
                val component = ComponentName(it.activityInfo.packageName, it.activityInfo.name)
                AppInfo(
                    component = component,
                    label = it.loadLabel(appContext.packageManager).toString(),
                    intentUri = Intent.makeMainActivity(component).toUri(Intent.URI_INTENT_SCHEME)
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    private fun componentFrom(intentUri: String?): ComponentName? {
        if (intentUri.isNullOrEmpty()) return null
        return try {
            val intent = Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME)
            intent.component ?: intent.resolveActivity(appContext.packageManager)
        } catch (_: Exception) {
            null
        }
    }

    // ---------------------------------------------------------------
    // 桌面编辑相关：对应 ModelWriter / 增量更新任务
    // ---------------------------------------------------------------

    /**
     * 从应用抽屉把一个应用添加到指定页面的第一个空格子，写库并刷新模型。
     */
    suspend fun addAppToWorkspace(app: AppInfo, screenId: Long): Boolean = loadMutex.withLock {
        val occupied = _state.value.itemsOnScreen(screenId)
            .map { it.cellY to it.cellX }
            .toSet()
        var targetX = -1
        var targetY = -1
        outer@ for (y in 0 until LauncherSettings.GRID_ROWS) {
            for (x in 0 until LauncherSettings.GRID_COLUMNS) {
                if ((y to x) !in occupied) {
                    targetX = x
                    targetY = y
                    break@outer
                }
            }
        }
        if (targetX < 0) return@withLock false

        val values = ContentValues().apply {
            put("title", app.label)
            put("intent", app.intentUri)
            put("itemType", LauncherSettings.ITEM_TYPE_APPLICATION)
            put("container", LauncherSettings.CONTAINER_DESKTOP)
            put("screen", screenId)
            put("cellX", targetX)
            put("cellY", targetY)
            put("rank", 0)
        }
        val uri = appContext.contentResolver.insert(
            LauncherProvider.favoritesUri(appContext), values
        )
        if (uri == null) return@withLock false
        loadWorkspace()
        true
    }

    /**
     * Hotseat 指定位置设置应用；已有则替换。
     */
    suspend fun setHotseatItem(app: AppInfo, slot: Int) = loadMutex.withLock {
        if (slot !in 0 until LauncherSettings.HOTSEAT_SIZE) return@withLock
        val resolver = appContext.contentResolver
        resolver.delete(
            LauncherProvider.favoritesUri(appContext),
            "container = ? AND cellX = ?",
            arrayOf(LauncherSettings.CONTAINER_HOTSEAT.toString(), slot.toString())
        )
        val values = ContentValues().apply {
            put("title", app.label)
            put("intent", app.intentUri)
            put("itemType", LauncherSettings.ITEM_TYPE_APPLICATION)
            put("container", LauncherSettings.CONTAINER_HOTSEAT)
            put("screen", 0)
            put("cellX", slot)
            put("cellY", 0)
            put("rank", slot)
        }
        resolver.insert(LauncherProvider.favoritesUri(appContext), values)
        loadWorkspace()
    }

    /**
     * 删除桌面 / Hotseat / 文件夹内的一个 item。删除文件夹时连同子项一起删除。
     */
    suspend fun removeItem(item: ItemInfo) = loadMutex.withLock {
        val resolver = appContext.contentResolver
        if (item is FolderInfo) {
            resolver.delete(
                LauncherProvider.favoritesUri(appContext),
                "container = ?",
                arrayOf(containerForFolder(item.id).toString())
            )
        }
        resolver.delete(
            LauncherProvider.favoritesUri(appContext),
            "_id = ?",
            arrayOf(item.id.toString())
        )
        loadWorkspace()
    }

    /**
     * 移动 item 到目标格子：按网格顺序插入，原位置与目标位置之间的图标依次挪动一格。
     */
    suspend fun moveItem(item: ItemInfo, targetCellX: Int, targetCellY: Int) = loadMutex.withLock {
        val cols = LauncherSettings.GRID_COLUMNS
        if (targetCellX !in 0 until cols) return@withLock
        if (targetCellY !in 0 until LauncherSettings.GRID_ROWS) return@withLock
        if (item.cellX == targetCellX && item.cellY == targetCellY) return@withLock

        val originIndex = item.cellY * cols + item.cellX
        val targetIndex = targetCellY * cols + targetCellX
        val sameScreen = _state.value.items.filter {
            it.container == item.container && it.screenId == item.screenId && it.id != item.id
        }
        val affected = if (originIndex < targetIndex) {
            sameScreen.filter {
                val index = it.cellY * cols + it.cellX
                index in (originIndex + 1)..targetIndex
            }
        } else {
            sameScreen.filter {
                val index = it.cellY * cols + it.cellX
                index in targetIndex until originIndex
            }
        }.sortedBy { it.cellY * cols + it.cellX }

        val resolver = appContext.contentResolver
        fun updateCell(id: Long, x: Int, y: Int) {
            resolver.update(
                LauncherProvider.favoritesUri(appContext),
                ContentValues().apply {
                    put("cellX", x)
                    put("cellY", y)
                },
                "_id = ?",
                arrayOf(id.toString())
            )
        }

        if (originIndex < targetIndex) {
            var previous = item.cellX to item.cellY
            for (moved in affected) {
                updateCell(moved.id, previous.first, previous.second)
                previous = moved.cellX to moved.cellY
            }
        } else {
            val cells = affected.map { it.cellX to it.cellY }
            affected.forEachIndexed { index, moved ->
                val destination = if (index == affected.lastIndex) {
                    item.cellX to item.cellY
                } else {
                    cells[index + 1]
                }
                updateCell(moved.id, destination.first, destination.second)
            }
        }
        updateCell(item.id, targetCellX, targetCellY)
        loadWorkspace()
    }

    /**
     * 把桌面上的一个应用拖进文件夹。
     */
    suspend fun addToFolder(folder: FolderInfo, item: WorkspaceItemInfo) = loadMutex.withLock {
        if (item.container <= CONTAINER_FOLDER_START) return@withLock
        appContext.contentResolver.update(
            LauncherProvider.favoritesUri(appContext),
            ContentValues().apply {
                put("container", containerForFolder(folder.id))
                put("screen", folder.screenId)
                put("cellX", 0)
                put("cellY", 0)
            },
            "_id = ?",
            arrayOf(item.id.toString())
        )
        loadWorkspace()
    }

    /**
     * 新建文件夹：把两个应用合并到一个文件夹里。
     */
    suspend fun createFolder(
        first: WorkspaceItemInfo,
        second: WorkspaceItemInfo,
        title: String = "文件夹"
    ) = loadMutex.withLock {
        val resolver = appContext.contentResolver
        val folderValues = ContentValues().apply {
            put("title", title)
            put("itemType", LauncherSettings.ITEM_TYPE_FOLDER)
            put("container", first.container)
            put("screen", first.screenId)
            put("cellX", first.cellX)
            put("cellY", first.cellY)
            put("rank", 0)
        }
        val folderId = resolver.insert(
            LauncherProvider.favoritesUri(appContext), folderValues
        )?.lastPathSegment?.toLongOrNull() ?: return@withLock
        val folderContainer = containerForFolder(folderId)
        for (child in listOf(first, second)) {
            resolver.update(
                LauncherProvider.favoritesUri(appContext),
                ContentValues().apply {
                    put("container", folderContainer)
                    put("screen", first.screenId)
                    put("cellX", 0)
                    put("cellY", 0)
                },
                "_id = ?",
                arrayOf(child.id.toString())
            )
        }
        loadWorkspace()
    }

    /**
     * 重命名桌面 item（应用图标或文件夹）。
     */
    suspend fun renameItem(item: ItemInfo, newTitle: String) = loadMutex.withLock {
        appContext.contentResolver.update(
            LauncherProvider.favoritesUri(appContext),
            ContentValues().apply { put("title", newTitle) },
            "_id = ?",
            arrayOf(item.id.toString())
        )
        loadWorkspace()
    }

    /**
     * 在最后追加一页。
     */
    suspend fun addPage(): Long = loadMutex.withLock {
        val nextId = (_state.value.screens.maxOrNull() ?: 0L) + 1
        val rank = _state.value.screens.size
        appContext.contentResolver.insert(
            LauncherProvider.screensUri(appContext),
            ContentValues().apply {
                put("_id", nextId)
                put("screenRank", rank)
            }
        )
        loadWorkspace()
        nextId
    }

    /**
     * 恢复默认布局：清库重写。
     */
    suspend fun resetToDefaultLayout() = loadMutex.withLock {
        val resolver = appContext.contentResolver
        resolver.delete(LauncherProvider.favoritesUri(appContext), null, null)
        resolver.delete(LauncherProvider.screensUri(appContext), null, null)
        writeDefaultLayout()
        loadWorkspace()
    }

    fun launchApp(item: ItemInfo) {
        val intentUri = when (item) {
            is WorkspaceItemInfo -> item.intentUri
            is FolderInfo -> return
        }
        if (intentUri.isEmpty()) return
        try {
            val intent = Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            appContext.startActivity(intent)
        } catch (_: Exception) {
            // 应用可能已被卸载，忽略即可；下一次回调会刷新列表
        }
    }

    fun launchApp(app: AppInfo) {
        try {
            val intent = Intent.parseUri(app.intentUri, Intent.URI_INTENT_SCHEME).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            appContext.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun containerForFolder(folderId: Long): Int = CONTAINER_FOLDER_START - folderId.toInt()

    private fun folderIdFromContainer(container: Int): Long = (CONTAINER_FOLDER_START - container).toLong()

    companion object {
        private const val CONTAINER_FOLDER_START = -1000
    }
}
