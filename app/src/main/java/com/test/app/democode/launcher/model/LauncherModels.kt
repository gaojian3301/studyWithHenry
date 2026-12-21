package com.test.app.democode.launcher.model

import android.content.ComponentName

/**
 * 与 AOSP Launcher3 的 LauncherSettings.Favorites 对应的一组常量。
 */
object LauncherSettings {
    const val ITEM_TYPE_APPLICATION = 0
    const val ITEM_TYPE_FOLDER = 2

    const val CONTAINER_DESKTOP = -100
    const val CONTAINER_HOTSEAT = -101

    const val GRID_COLUMNS = 4
    const val GRID_ROWS = 5
    const val HOTSEAT_SIZE = 5
}

/**
 * 对应 Launcher3 的 ItemInfo：所有桌面元素的基类。
 */
sealed class ItemInfo {
    abstract val id: Long
    abstract val itemType: Int
    abstract val container: Int
    abstract val screenId: Long
    abstract val cellX: Int
    abstract val cellY: Int
    abstract val title: String
}

/**
 * 对应 WorkspaceItemInfo：桌面 / 常驻栏 / 文件夹里的一个应用图标或快捷方式。
 */
data class WorkspaceItemInfo(
    override val id: Long,
    override val container: Int,
    override val screenId: Long,
    override val cellX: Int,
    override val cellY: Int,
    override val title: String,
    val intentUri: String,
    val component: ComponentName?,
    override val itemType: Int = LauncherSettings.ITEM_TYPE_APPLICATION
) : ItemInfo()

/**
 * 对应 FolderInfo：文件夹，contents 里的子项在数据库中的 container = 文件夹 id。
 */
data class FolderInfo(
    override val id: Long,
    override val container: Int,
    override val screenId: Long,
    override val cellX: Int,
    override val cellY: Int,
    override val title: String,
    val contents: List<WorkspaceItemInfo> = emptyList(),
    override val itemType: Int = LauncherSettings.ITEM_TYPE_FOLDER
) : ItemInfo()

/**
 * 对应 AppInfo：从系统 LauncherApps / PackageManager 查出的应用目录条目，不存数据库。
 */
data class AppInfo(
    val component: ComponentName,
    val label: String,
    val intentUri: String
) {
    val packageName: String get() = component.packageName
}

/**
 * 对应 BgDataModel + AllAppsList 的一份不可变快照，供 UI collectAsState。
 */
data class LauncherState(
    val loading: Boolean = true,
    val screens: List<Long> = emptyList(),
    val items: List<ItemInfo> = emptyList(),
    val allApps: List<AppInfo> = emptyList()
) {
    fun itemsOnScreen(screenId: Long): List<ItemInfo> =
        items.filter { it.container == LauncherSettings.CONTAINER_DESKTOP && it.screenId == screenId }

    fun hotseatItems(): List<ItemInfo> =
        items.filter { it.container == LauncherSettings.CONTAINER_HOTSEAT }.sortedBy { it.cellX }
}
