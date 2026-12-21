package com.test.app.democode.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.test.app.democode.launcher.model.FolderInfo
import com.test.app.democode.launcher.model.ItemInfo
import com.test.app.democode.launcher.model.LauncherSettings
import com.test.app.democode.launcher.model.WorkspaceItemInfo
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * 桌面的一页：4x5 网格。
 * 拖拽经过其他图标时会实时计算插入结果：中间的图标平滑挪到前一格，目标格空出给被拖图标。
 */
@Composable
fun WorkspacePage(
    screenId: Long,
    items: List<ItemInfo>,
    editMode: Boolean,
    cellClickEnabled: Boolean,
    selectedId: Long?,
    draggingItemId: Long?,
    dragTargetCell: Pair<Int, Int>?,
    onCellClick: (Int, Int) -> Unit,
    onItemClick: (ItemInfo) -> Unit,
    onDragStart: (ItemInfo, Offset) -> Unit,
    onDragMove: (Offset, Pair<Int, Int>?) -> Unit,
    onDrop: (ItemInfo, Int, Int) -> Unit,
    onDragCancel: () -> Unit
) {
    val cols = LauncherSettings.GRID_COLUMNS
    val rows = LauncherSettings.GRID_ROWS

    val draggingItem = draggingItemId?.let { id -> items.firstOrNull { it.id == id } }
    val originCell = draggingItem?.let { it.cellX to it.cellY }
    val targetCell = if (draggingItem != null && dragTargetCell != null && dragTargetCell != originCell &&
        dragTargetCell.first in 0 until cols && dragTargetCell.second in 0 until rows
    ) {
        dragTargetCell
    } else null
    val targetOccupant = targetCell?.let { (x, y) ->
        items.firstOrNull { it.cellX == x && it.cellY == y && it.id != draggingItem?.id }
    }
    val previewCells = remember(items, draggingItem?.id, originCell, targetCell, targetOccupant?.id) {
        computeInsertionPreview(items, draggingItem, targetCell, cols)
    }
    val originFilled = originCell != null && previewCells.values.any { it == originCell }

    var pageOrigin by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        // 4x5 网格铺满可用区域，图标在各自格子里居中，不再需要纵向滚动
        val density = LocalDensity.current
        val cellWidthPx = constraints.maxWidth / cols.toFloat()
        val cellHeightPx = constraints.maxHeight / rows.toFloat()
        val cellWidth = with(density) { cellWidthPx.toDp() }
        val cellHeight = with(density) { cellHeightPx.toDp() }

        Box(
            modifier = Modifier
                .size(cellWidth * cols, cellHeight * rows)
                .onGloballyPositioned { pageOrigin = it.boundsInRoot().topLeft }
        ) {
            // 底层：格子背景 / 空位点击区 / 插入占位
            Column {
                for (y in 0 until rows) {
                    Row {
                        for (x in 0 until cols) {
                            val cell = x to y
                            val occupant = items.firstOrNull { it.cellX == x && it.cellY == y }
                            val isOrigin = draggingItem != null && originCell == cell
                            val isTarget = draggingItem != null && targetCell == cell
                            Box(
                                modifier = Modifier
                                    .size(cellWidth, cellHeight)
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    isTarget -> DropPlaceholder(highlighted = true)
                                    isOrigin && !originFilled -> DropPlaceholder(highlighted = false)
                                    occupant == null -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clickable(enabled = cellClickEnabled && draggingItem == null) {
                                                    onCellClick(x, y)
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 上层：所有图标按预览格定位，位移用动画平滑过渡
            items.forEach { item ->
                key(item.id) {
                    val isDragging = item.id == draggingItem?.id
                    val previewCell = if (isDragging) {
                        item.cellX to item.cellY
                    } else {
                        previewCells[item.id] ?: (item.cellX to item.cellY)
                    }
                    val targetOffset = IntOffset(
                        (previewCell.first * cellWidthPx).roundToInt(),
                        (previewCell.second * cellHeightPx).roundToInt()
                    )
                    val animatedOffset by animateIntOffsetAsState(
                        targetValue = targetOffset,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "workspaceItemOffset_${item.id}"
                    )
                    val highlighted = !isDragging && targetCell != null && targetOccupant is FolderInfo &&
                        item.id == targetOccupant.id

                    DesktopItem(
                        item = item,
                        selected = selectedId == item.id,
                        editMode = editMode,
                        highlighted = highlighted,
                        modifier = Modifier
                            .offset { animatedOffset }
                            .size(cellWidth, cellHeight)
                            .graphicsLayer { alpha = if (isDragging) 0f else 1f },
                        onClick = { onItemClick(item) },
                        onDragStart = { pos -> onDragStart(item, pos) },
                        onDrag = { pos, delta ->
                            onDragMove(delta, cellAt(pos, pageOrigin, cellWidthPx, cellHeightPx, cols, rows))
                        },
                        onDragEnd = { pos ->
                            val target = cellAt(pos, pageOrigin, cellWidthPx, cellHeightPx, cols, rows)
                            if (target != null) {
                                onDrop(item, target.first, target.second)
                            } else {
                                onDragCancel()
                            }
                        },
                        onDragCancel = onDragCancel
                    )
                }
            }
        }
    }
}

private fun cellAt(
    position: Offset,
    pageOrigin: Offset,
    cellWidthPx: Float,
    cellHeightPx: Float,
    cols: Int,
    rows: Int
): Pair<Int, Int>? {
    if (cellWidthPx <= 0f || cellHeightPx <= 0f) return null
    val x = floor((position.x - pageOrigin.x) / cellWidthPx).toInt()
    val y = floor((position.y - pageOrigin.y) / cellHeightPx).toInt()
    return if (x in 0 until cols && y in 0 until rows) x to y else null
}

/**
 * 计算拖拽插入预览：被拖图标放到目标格，目标格及其到原位置之间的图标依次挪到前一格。
 * 拖到文件夹上不做插入预览（文件夹保持原位只高亮）。
 */
private fun computeInsertionPreview(
    items: List<ItemInfo>,
    dragging: ItemInfo?,
    targetCell: Pair<Int, Int>?,
    cols: Int
): Map<Long, Pair<Int, Int>> {
    if (dragging == null || targetCell == null) return emptyMap()
    val originIndex = dragging.cellY * cols + dragging.cellX
    val targetIndex = targetCell.second * cols + targetCell.first
    if (originIndex == targetIndex) return emptyMap()
    val occupant = items.firstOrNull {
        it.cellX == targetCell.first && it.cellY == targetCell.second && it.id != dragging.id
    } ?: return emptyMap()
    if (occupant !is WorkspaceItemInfo) return emptyMap()

    val others = items.filter {
        it.id != dragging.id &&
            it.container == dragging.container &&
            it.screenId == dragging.screenId
    }
    val affected = if (originIndex < targetIndex) {
        others.filter {
            val index = it.cellY * cols + it.cellX
            index in (originIndex + 1)..targetIndex
        }
    } else {
        others.filter {
            val index = it.cellY * cols + it.cellX
            index in targetIndex until originIndex
        }
    }.sortedBy { it.cellY * cols + it.cellX }
    if (affected.isEmpty()) return emptyMap()

    val result = mutableMapOf<Long, Pair<Int, Int>>()
    if (originIndex < targetIndex) {
        var previous = dragging.cellX to dragging.cellY
        for (item in affected) {
            result[item.id] = previous
            previous = item.cellX to item.cellY
        }
    } else {
        val cells = affected.map { it.cellX to it.cellY }
        affected.forEachIndexed { index, item ->
            result[item.id] = if (index == affected.lastIndex) {
                dragging.cellX to dragging.cellY
            } else {
                cells[index + 1]
            }
        }
    }
    return result
}

@Composable
private fun DropPlaceholder(highlighted: Boolean) {
    val color by animateColorAsState(
        targetValue = if (highlighted) Color(0x33FFC107) else Color(0x14FFFFFF),
        label = "dropPlaceholderBg"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(10.dp))
            .background(color)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopItem(
    item: ItemInfo,
    selected: Boolean,
    editMode: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset, Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var rootCenter by remember { mutableStateOf(Offset.Zero) }
    var currentCenter by remember { mutableStateOf(Offset.Zero) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInRoot()
                rootCenter = bounds.center
                if (currentCenter == Offset.Zero) currentCenter = rootCenter
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    currentCenter = rootCenter
                    onDragStart(rootCenter)
                }
            )
            .pointerInput(item.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        currentCenter = rootCenter
                        onDragStart(rootCenter)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentCenter += dragAmount
                        onDrag(currentCenter, dragAmount)
                    },
                    onDragEnd = { onDragEnd(currentCenter) },
                    onDragCancel = { onDragCancel() }
                )
            }
            .padding(2.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (highlighted || selected) Color(0x66FFC107) else Color.Transparent
                )
                .padding(3.dp)
        ) {
            DesktopItemIcon(item, sizeDp = 48)
        }
        Spacer(modifier = Modifier.height(2.dp))
        BasicText(
            text = item.title,
            style = TextStyle(
                color = Color.White,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
