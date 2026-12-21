package com.test.app.democode.launcher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.test.app.democode.launcher.model.AppInfo

/**
 * 应用抽屉（AllApps）：展示系统 LauncherApps 查到的所有应用。
 * 单击选中后可打开 / 放桌面 / 放 Hotseat；长按直接放桌面。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllAppsOverlay(
    apps: List<AppInfo>,
    onDismiss: () -> Unit,
    onOpen: (AppInfo) -> Unit,
    onAddToDesktop: (AppInfo) -> Unit,
    onAddToHotseat: (AppInfo) -> Unit
) {
    var selectedApp by remember { mutableStateOf<AppInfo?>(null) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF21B1B1B))
            .padding(top = 32.dp, start = 12.dp, end = 12.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = "应用抽屉（${apps.size}）",
                style = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            BasicText(
                text = "关闭",
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x33FFFFFF))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                style = TextStyle(color = Color.White, fontSize = 13.sp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        selectedApp?.let { app ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF263238))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(app.component, app.label, sizeDp = 40)
                Spacer(modifier = Modifier.width(8.dp))
                BasicText(
                    text = app.label,
                    style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ActionChip("打开", { onOpen(app) })
                Spacer(modifier = Modifier.width(4.dp))
                ActionChip("放桌面", { onAddToDesktop(app) })
                Spacer(modifier = Modifier.width(4.dp))
                ActionChip("放Hotseat", { onAddToHotseat(app) })
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(apps, key = { it.component.flattenToString() + "/" + it.label }) { app ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .combinedClickable(
                            onClick = { selectedApp = if (selectedApp == app) null else app },
                            onLongClick = { onAddToDesktop(app) }
                        )
                        .padding(vertical = 6.dp)
                ) {
                    AppIcon(app.component, app.label, sizeDp = 44)
                    Spacer(modifier = Modifier.height(4.dp))
                    BasicText(
                        text = app.label,
                        style = TextStyle(color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
