package com.test.app.democode

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.test.app.democode.architecture.ArchActivity
import com.test.app.democode.binder.AidlActivity
import com.test.app.democode.handler.HandlerActivity
import com.test.app.democode.launcher.LauncherActivity
import com.test.app.democode.ndk.NdkActivity
import com.test.app.democode.pms.PmsActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            ComposeView(this).apply {
                setContent {
                    ActivityListScreen()
                }
            }
        )
    }
}

@Composable
private fun ActivityListScreen() {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 24.dp)
    ) {
        BasicText(
            text = "Activity 列表",
            style = TextStyle(
                color = Color.Black,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        )
        var name by remember { mutableStateOf("") }
        if (name.isNotEmpty()) {
            Text(
                text = "Hello, $name!",
                modifier = Modifier.padding(bottom = 8.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name") }
        )

        Spacer(modifier = Modifier.height(16.dp))
        ActivityListItem(title = "android-lifecycle-activity-compose-coroutines-guide") {
            context.startActivity(Intent(context, LifecycleComposeActivity::class.java))
        }
        ActivityListItem(title = "AIDL remote service demo") {
            context.startActivity(Intent(context, AidlActivity::class.java))
        }
        ActivityListItem(title = "Arch demo") {
            context.startActivity(Intent(context, ArchActivity::class.java))
        }
        ActivityListItem(title = "消息机制详解：从 Looper 到 Handler 和 Choreographer") {
            context.startActivity(Intent(context, HandlerActivity::class.java))
        }
        ActivityListItem(title = "PMS 机制：应用列表、Intent、安装与卸载") {
            context.startActivity(Intent(context, PmsActivity::class.java))
        }
        ActivityListItem(title = "NDK / JNI：静态注册、动态注册、线程与回调") {
            context.startActivity(Intent(context, NdkActivity::class.java))
        }
        ActivityListItem(title = "Launcher3 核心功能实现：Workspace / Hotseat / AllApps / Folder / 数据加载") {
            context.startActivity(Intent(context, LauncherActivity::class.java))
        }
    }
}

@Composable
private fun ActivityListItem(
    title: String,
    onClick: () -> Unit
) {
    BasicText(
        text = title,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        style = TextStyle(
            color = Color.Black,
            fontSize = 16.sp
        )
    )
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(0xFFE0E0E0))
    )
}