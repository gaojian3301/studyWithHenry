package com.test.app.democode.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.test.app.democode.launcher.model.ItemInfo
import com.test.app.democode.launcher.model.LauncherSettings
import com.test.app.democode.launcher.model.WorkspaceItemInfo

/**
 * 编辑模式下选中某个图标后出现的操作条：改名 / 移入Hotseat / 删除 / 取消。
 */
@Composable
fun EditActionBar(
    item: ItemInfo,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    onMoveToHotseat: () -> Unit,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xCC0D47A1))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = "选中：${item.title}",
            style = TextStyle(color = Color.White, fontSize = 12.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        ActionChip("改名", onRename)
        Spacer(modifier = Modifier.width(4.dp))
        if (item is WorkspaceItemInfo && item.container == LauncherSettings.CONTAINER_DESKTOP) {
            ActionChip("移入Hotseat", onMoveToHotseat)
            Spacer(modifier = Modifier.width(4.dp))
        }
        ActionChip("删除", onDelete, danger = true)
        Spacer(modifier = Modifier.width(4.dp))
        ActionChip("取消", onCancel)
    }
}
