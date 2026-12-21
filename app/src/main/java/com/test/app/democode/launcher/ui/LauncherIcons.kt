package com.test.app.democode.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.test.app.democode.launcher.AppIconCache
import com.test.app.democode.launcher.model.ItemInfo
import com.test.app.democode.launcher.model.FolderInfo
import com.test.app.democode.launcher.model.WorkspaceItemInfo

/**
 * 应用图标：优先走 IconCache，取不到（比如组件已被卸载）就画一个首字母占位圆。
 */
@Composable
fun AppIcon(
    component: android.content.ComponentName?,
    title: String,
    modifier: Modifier = Modifier,
    sizeDp: Int = 48
) {
    val context = LocalContext.current
    val icon = remember(component) { AppIconCache.getIcon(context, component) }
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
        )
    } else {
        Box(
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(placeholderColor(title)),
            contentAlignment = Alignment.Center
        ) {
            BasicText(
                text = title.take(1).uppercase().ifEmpty { "?" },
                style = TextStyle(color = Color.White, fontSize = (sizeDp / 2).sp, fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
fun DesktopItemIcon(item: ItemInfo, modifier: Modifier = Modifier, sizeDp: Int = 48) {
    when (item) {
        is FolderInfo -> FolderIcon(item, modifier, sizeDp)
        is WorkspaceItemInfo -> AppIcon(item.component, item.title, modifier, sizeDp)
    }
}

@Composable
private fun FolderIcon(folder: FolderInfo, modifier: Modifier = Modifier, sizeDp: Int = 48) {
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(Color(0xCCFFFFFF)),
        contentAlignment = Alignment.Center
    ) {
        val preview = folder.contents.take(4)
        if (preview.isEmpty()) {
            BasicText(
                text = "文件",
                style = TextStyle(color = Color(0xFF555555), fontSize = 10.sp)
            )
        } else {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)
            ) {
                preview.take(2).forEach {
                    AppIcon(it.component, it.title, sizeDp = sizeDp / 3)
                }
            }
        }
    }
}

private fun placeholderColor(title: String): Color {
    val palette = listOf(
        Color(0xFF5C6BC0), Color(0xFF26A69A), Color(0xFFEF5350),
        Color(0xFFAB47BC), Color(0xFFFFA726), Color(0xFF42A5F5)
    )
    return palette[(title.hashCode() and Int.MAX_VALUE) % palette.size]
}
