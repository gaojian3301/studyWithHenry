package com.test.app.democode.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.test.app.democode.launcher.model.FolderInfo
import com.test.app.democode.launcher.model.WorkspaceItemInfo

/**
 * 文件夹浮层：展示文件夹内的应用；普通模式点击打开，编辑模式点击移除。
 */
@Composable
fun FolderOverlay(
    folder: FolderInfo,
    editMode: Boolean,
    onDismiss: () -> Unit,
    onAppClick: (WorkspaceItemInfo) -> Unit,
    onRemove: (WorkspaceItemInfo) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA000000))
            .clickable(onClick = onDismiss)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF37474F))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    text = folder.title,
                    style = TextStyle(color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                ActionChip("关闭", onDismiss)
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (folder.contents.isEmpty()) {
                BasicText("文件夹为空", style = TextStyle(color = Color(0xCCFFFFFF), fontSize = 12.sp))
            } else {
                folder.contents.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { item ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        if (editMode) onRemove(item) else onAppClick(item)
                                    }
                                    .padding(6.dp)
                            ) {
                                AppIcon(item.component, item.title, sizeDp = 44)
                                Spacer(modifier = Modifier.height(3.dp))
                                BasicText(
                                    text = item.title,
                                    style = TextStyle(color = Color.White, fontSize = 12.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            if (editMode) {
                Spacer(modifier = Modifier.height(4.dp))
                BasicText(
                    text = "编辑模式：点击文件夹内图标可移除",
                    style = TextStyle(color = Color(0xFFFFCC80), fontSize = 11.sp)
                )
            }
        }
    }
}
