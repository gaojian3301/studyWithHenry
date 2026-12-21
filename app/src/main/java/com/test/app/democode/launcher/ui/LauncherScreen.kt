package com.test.app.democode.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.test.app.democode.launcher.LauncherAppState
import com.test.app.democode.launcher.model.FolderInfo
import kotlin.math.roundToInt

/**
 * Launcher 主界面：只负责整体布局与组装各个子组件。
 * 交互逻辑在 LauncherScreenState，桌面页/常驻栏/抽屉/文件夹各自独立文件。
 */
@Composable
fun LauncherScreen() {
    val context = LocalContext.current
    val model = remember { LauncherAppState.getModel(context) }
    val state by model.state.collectAsState()
    val scope = rememberCoroutineScope()
    val ui = remember { LauncherScreenState(model, scope) }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { state.screens.size.coerceAtLeast(1) }
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // 模拟壁纸
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1E2A38))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp, bottom = 12.dp, start = 8.dp, end = 8.dp)
        ) {
            LauncherTopBar(
                loading = state.loading,
                editMode = ui.editMode,
                onBack = { (context as? android.app.Activity)?.finish() },
                onToggleEdit = ui::toggleEditMode,
                onAddPage = ui::addPage
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 桌面分页区
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { pageIndex ->
                    val screenId = state.screens.getOrNull(pageIndex) ?: 1L
                    val screenItems = state.itemsOnScreen(screenId)
                    WorkspacePage(
                        screenId = screenId,
                        items = screenItems,
                        editMode = ui.editMode,
                        cellClickEnabled = ui.editMode || ui.pendingAddApp != null,
                        selectedId = ui.selectedItem?.id,
                        draggingItemId = ui.draggingItem?.id,
                        dragTargetCell = ui.dragTargetCell,
                        onCellClick = { x, y -> ui.onCellClick(screenId, x, y) },
                        onItemClick = ui::onItemClick,
                        onDragStart = ui::onDragStart,
                        onDragMove = ui::onDragMove,
                        onDrop = { item, x, y -> ui.onDrop(screenItems, item, x, y) },
                        onDragCancel = ui::onDragCancel
                    )
                }

                if (state.screens.size > 1) {
                    PageIndicator(
                        count = state.screens.size,
                        currentPage = pagerState.currentPage,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp)
                    )
                }
            }

            ui.selectedItem?.let { item ->
                EditActionBar(
                    item = item,
                    onDelete = ui::deleteSelected,
                    onRename = ui::renameSelected,
                    onMoveToHotseat = ui::moveSelectedToHotseat,
                    onCancel = ui::clearSelection
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            ui.pendingAddApp?.let { app ->
                InfoBar(
                    text = "点击桌面空格放置：${app.label}",
                    actionText = "取消",
                    onAction = { ui.pendingAddApp = null }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            HotseatBar(
                items = state.hotseatItems(),
                selectedId = ui.selectedItem?.id,
                onItemClick = ui::onHotseatItemClick,
                onItemLongClick = ui::onHotseatItemLongClick,
                onEmptySlotClick = ui::onHotseatEmptySlotClick
            )

            Spacer(modifier = Modifier.height(6.dp))

            LauncherBottomBar(
                statusMessage = ui.statusMessage,
                onReset = ui::resetToDefaultLayout,
                onOpenAllApps = { ui.showAllApps = true }
            )
        }

        // 拖拽跟随图标
        ui.draggingItem?.let { item ->
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (ui.dragPosition.x - 28.dp.toPx()).roundToInt(),
                            (ui.dragPosition.y - 28.dp.toPx()).roundToInt()
                        )
                    }
                    .shadow(8.dp, CircleShape)
            ) {
                DesktopItemIcon(item, sizeDp = 56)
            }
        }

        if (ui.showAllApps) {
            AllAppsOverlay(
                apps = state.allApps,
                onDismiss = { ui.showAllApps = false },
                onOpen = ui::onAllAppsOpen,
                onAddToDesktop = ui::onAllAppsAddToDesktop,
                onAddToHotseat = ui::onAllAppsAddToHotseat
            )
        }

        val folder = ui.openedFolderId?.let { id ->
            state.items.filterIsInstance<FolderInfo>().firstOrNull { it.id == id }
        }
        if (folder != null) {
            FolderOverlay(
                folder = folder,
                editMode = ui.editMode,
                onDismiss = ui::closeFolder,
                onAppClick = ui::onFolderAppClick,
                onRemove = ui::onFolderRemove
            )
        }
    }
}

@Composable
private fun LauncherTopBar(
    loading: Boolean,
    editMode: Boolean,
    onBack: () -> Unit,
    onToggleEdit: () -> Unit,
    onAddPage: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeaderButton("< 返回", onBack)
        Spacer(modifier = Modifier.width(8.dp))
        BasicText(
            text = if (editMode) "编辑模式" else "Launcher3 核心功能演示",
            style = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.weight(1f)
        )
        if (loading) {
            BasicText("加载中…", style = TextStyle(color = Color.White, fontSize = 12.sp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        HeaderButton(if (editMode) "完成" else "编辑", onToggleEdit)
        Spacer(modifier = Modifier.width(6.dp))
        HeaderButton("加一页", onAddPage)
    }
}

@Composable
private fun LauncherBottomBar(
    statusMessage: String,
    onReset: () -> Unit,
    onOpenAllApps: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = statusMessage,
            style = TextStyle(color = Color(0xCCFFFFFF), fontSize = 11.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        PillButton("恢复默认", onReset)
        Spacer(modifier = Modifier.width(6.dp))
        PillButton("应用抽屉", onOpenAllApps)
    }
}

@Composable
private fun PageIndicator(
    count: Int,
    currentPage: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .size(if (index == currentPage) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (index == currentPage) Color.White else Color(0x66FFFFFF)
                    )
            )
        }
    }
}
