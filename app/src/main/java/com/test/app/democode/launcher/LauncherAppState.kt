package com.test.app.democode.launcher

import android.content.Context

/**
 * 对应 AOSP 的 LauncherAppState：进程级单例，持有 LauncherModel（以及 IconCache、配置等）。
 */
object LauncherAppState {
    @Volatile
    private var model: LauncherModel? = null

    fun getModel(context: Context): LauncherModel {
        return model ?: synchronized(this) {
            model ?: LauncherModel(context.applicationContext).also { model = it }
        }
    }
}
