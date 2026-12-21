package com.test.app.democode.launcher.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.test.app.democode.launcher.LauncherModel
import com.test.app.democode.launcher.model.AppInfo
import com.test.app.democode.launcher.model.FolderInfo
import com.test.app.democode.launcher.model.ItemInfo
import com.test.app.democode.launcher.model.LauncherSettings
import com.test.app.democode.launcher.model.WorkspaceItemInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * LauncherScreen 的 UI 状态与交互逻辑。
 * 把原来堆在 Composable 里的状态变量和事件处理拆出来，界面只负责渲染。
 */
@Stable
class LauncherScreenState(
    private val model: LauncherModel,
    private val scope: CoroutineScope
) {
    var showAllApps by mutableStateOf(false)
    var editMode by mutableStateOf(false)
    var openedFolderId by mutableStateOf<Long?>(null)
    var selectedItem by mutableStateOf<ItemInfo?>(null)
    var draggingItem by mutableStateOf<ItemInfo?>(null)
    var dragPosition by mutableStateOf(Offset.Zero)
    var dragTargetCell by mutableStateOf<Pair<Int, Int>?>(null)
    var statusMessage by mutableStateOf("长按图标进入编辑/拖动；点「编辑」可批量整理桌面")
    var pendingAddApp by mutableStateOf<AppInfo?>(null)
    var pendingHotseatApp by mutableStateOf<AppInfo?>(null)

    fun toggleEditMode() {
        editMode = !editMode
        selectedItem = null
        draggingItem = null
        statusMessage = if (editMode) {
            "编辑模式：点选图标后可删除/改名/移入Hotseat，点空格可移动"
        } else {
            "已退出编辑模式"
        }
    }

    fun addPage() {
        scope.launch {
            model.addPage()
            statusMessage = "已新增一页"
        }
    }

    fun onCellClick(screenId: Long, x: Int, y: Int) {
        val pending = pendingAddApp
        if (pending != null) {
            scope.launch {
                val ok = model.addAppToWorkspace(pending, screenId)
                statusMessage = if (ok) "已添加 ${pending.label} 到桌面" else "该页已满"
                pendingAddApp = null
            }
            return
        }
        val moving = selectedItem
        if (moving != null && moving.container == LauncherSettings.CONTAINER_DESKTOP) {
            scope.launch {
                model.moveItem(moving, x, y)
                statusMessage = "已移动 ${moving.title} 到 ($x, $y)"
                selectedItem = null
            }
        } else if (editMode) {
            selectedItem = null
        }
    }

    fun onItemClick(item: ItemInfo) {
        if (!editMode) {
            if (item is FolderInfo) {
                openedFolderId = item.id
            } else {
                scope.launch { model.launchApp(item) }
            }
            return
        }
        val first = selectedItem
        when {
            first == null -> {
                selectedItem = item
                statusMessage = "已选中 ${item.title}：再点另一个可建文件夹，或点空格移动"
            }
            first.id == item.id -> {
                selectedItem = null
                statusMessage = "已取消选中"
            }
            first is WorkspaceItemInfo && item is WorkspaceItemInfo &&
                first.container == item.container && first.screenId == item.screenId -> {
                scope.launch {
                    model.createFolder(first, item)
                    statusMessage = "已创建文件夹：${first.title} + ${item.title}"
                }
                selectedItem = null
            }
            else -> {
                selectedItem = item
                statusMessage = "已选中 ${item.title}"
            }
        }
    }

    fun onDragStart(item: ItemInfo, rootPosition: Offset) {
        editMode = true
        draggingItem = item
        selectedItem = item
        dragPosition = rootPosition
        dragTargetCell = null
        statusMessage = "拖动中：${item.title}"
    }

    fun onDragMove(delta: Offset, targetCell: Pair<Int, Int>?) {
        dragPosition += delta
        dragTargetCell = targetCell
    }

    fun onDrop(screenItems: List<ItemInfo>, item: ItemInfo, x: Int, y: Int) {
        if (draggingItem != null) {
            val occupant = screenItems.firstOrNull { it.cellX == x && it.cellY == y }
            when {
                occupant is FolderInfo && item is WorkspaceItemInfo -> {
                    scope.launch {
                        model.addToFolder(occupant, item)
                        statusMessage = "已移入文件夹 ${occupant.title}"
                    }
                }
                else -> {
                    scope.launch {
                        model.moveItem(item, x, y)
                        statusMessage = "已移动 ${item.title} 到 (${x + 1}, ${y + 1})"
                    }
                }
            }
        }
        draggingItem = null
        dragTargetCell = null
    }

    fun onDragCancel() {
        draggingItem = null
        dragTargetCell = null
    }

    fun deleteSelected() {
        val item = selectedItem ?: return
        scope.launch {
            model.removeItem(item)
            statusMessage = "已删除 ${item.title}"
        }
        selectedItem = null
    }

    fun renameSelected() {
        val item = selectedItem ?: return
        scope.launch {
            model.renameItem(item, item.title + "_新")
            statusMessage = "已重命名 ${item.title}"
        }
        selectedItem = null
    }

    fun moveSelectedToHotseat() {
        val item = selectedItem as? WorkspaceItemInfo ?: return
        val component = item.component ?: return
        if (item.container != LauncherSettings.CONTAINER_DESKTOP) {
            selectedItem = null
            return
        }
        val slot = model.state.value.hotseatItems()
            .size.coerceAtMost(LauncherSettings.HOTSEAT_SIZE - 1)
        scope.launch {
            model.setHotseatItem(AppInfo(component, item.title, item.intentUri), slot)
            statusMessage = "已移入 Hotseat 第 ${slot + 1} 格"
        }
        selectedItem = null
    }

    fun clearSelection() {
        selectedItem = null
    }

    fun onHotseatItemClick(item: ItemInfo) {
        when {
            editMode -> selectedItem = item
            item is FolderInfo -> openedFolderId = item.id
            else -> scope.launch { model.launchApp(item) }
        }
    }

    fun onHotseatItemLongClick(item: ItemInfo) {
        editMode = true
        selectedItem = item
        statusMessage = "已进入编辑模式，选中 ${item.title}"
    }

    fun onHotseatEmptySlotClick(slot: Int) {
        val pending = pendingHotseatApp
        if (pending != null) {
            scope.launch {
                model.setHotseatItem(pending, slot)
                statusMessage = "已设置 Hotseat 第 ${slot + 1} 格：${pending.label}"
                pendingHotseatApp = null
            }
        } else {
            statusMessage = "从应用抽屉选择「放Hotseat」后再点空格"
        }
    }

    fun resetToDefaultLayout() {
        scope.launch {
            model.resetToDefaultLayout()
            statusMessage = "已恢复默认桌面布局"
        }
    }

    fun onAllAppsOpen(app: AppInfo) {
        scope.launch { model.launchApp(app) }
    }

    fun onAllAppsAddToDesktop(app: AppInfo) {
        pendingAddApp = app
        showAllApps = false
        statusMessage = "点击桌面空格放置：${app.label}"
    }

    fun onAllAppsAddToHotseat(app: AppInfo) {
        pendingHotseatApp = app
        showAllApps = false
        statusMessage = "点击 Hotseat 的空格放置：${app.label}"
    }

    fun onFolderAppClick(item: WorkspaceItemInfo) {
        scope.launch { model.launchApp(item) }
    }

    fun onFolderRemove(item: WorkspaceItemInfo) {
        scope.launch {
            model.removeItem(item)
            statusMessage = "已从文件夹移除 ${item.title}"
        }
    }

    fun closeFolder() {
        openedFolderId = null
    }
}
