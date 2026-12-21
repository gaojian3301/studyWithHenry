package com.test.app.democode.launcher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

/**
 * 底部常驻栏（Hotseat）：固定 5 格，空格可点击放置待选应用。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HotseatBar(
    items: List<ItemInfo>,
    selectedId: Long?,
    onItemClick: (ItemInfo) -> Unit,
    onItemLongClick: (ItemInfo) -> Unit,
    onEmptySlotClick: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x33FFFFFF))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (slot in 0 until LauncherSettings.HOTSEAT_SIZE) {
            val item = items.firstOrNull { it.cellX == slot }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(enabled = item == null) { onEmptySlotClick(slot) },
                contentAlignment = Alignment.Center
            ) {
                if (item != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxSize()
                            .combinedClickable(
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) }
                            ),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(if (selectedId == item.id) Color(0x66FFC107) else Color.Transparent)
                                .padding(3.dp)
                        ) {
                            DesktopItemIcon(item, sizeDp = 44)
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        BasicText(
                            text = item.title,
                            style = TextStyle(color = Color.White, fontSize = 12.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .border(1.dp, Color(0x33FFFFFF), androidx.compose.foundation.shape.CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText("+", style = TextStyle(color = Color(0x66FFFFFF), fontSize = 24.sp))
                    }
                }
            }
        }
    }
}
