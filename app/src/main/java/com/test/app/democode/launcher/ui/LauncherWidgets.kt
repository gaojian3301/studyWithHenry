package com.test.app.democode.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Launcher UI 里复用的小按钮/提示条。
 */

@Composable
fun InfoBar(text: String, actionText: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x99000000))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = text,
            style = TextStyle(color = Color.White, fontSize = 12.sp),
            modifier = Modifier.weight(1f)
        )
        BasicText(
            text = actionText,
            modifier = Modifier.clickable(onClick = onAction),
            style = TextStyle(color = Color(0xFFFFCC80), fontSize = 12.sp)
        )
    }
}

@Composable
fun HeaderButton(text: String, onClick: () -> Unit) {
    BasicText(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x33FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        style = TextStyle(color = Color.White, fontSize = 12.sp)
    )
}

@Composable
fun PillButton(text: String, onClick: () -> Unit) {
    BasicText(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1565C0))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    )
}

@Composable
fun ActionChip(text: String, onClick: () -> Unit, danger: Boolean = false) {
    BasicText(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (danger) Color(0xFFC62828) else Color(0xFF2E7D32))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        style = TextStyle(color = Color.White, fontSize = 11.sp)
    )
}
