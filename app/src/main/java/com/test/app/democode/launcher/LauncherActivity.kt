package com.test.app.democode.launcher

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.ComposeView
import com.test.app.democode.launcher.ui.LauncherScreen

/**
 * 简化版系统桌面入口：对应 AOSP 的 Launcher Activity。
 * 负责创建 LauncherModel 单例并触发 startLoader，再挂载 Compose 的 LauncherScreen。
 */
class LauncherActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            ComposeView(this).apply {
                setContent {
                    LauncherScreen()
                }
            }
        )
    }

    override fun onResume() {
        super.onResume()
        // 对应 AOSP Launcher.onResume 里调用 mModel.startLoader()
        LauncherAppState.getModel(this).startLoader()
    }
}
