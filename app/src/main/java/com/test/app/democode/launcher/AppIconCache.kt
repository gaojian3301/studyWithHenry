package com.test.app.democode.launcher

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/**
 * 对应 Launcher3 的 IconCache：按 ComponentName 缓存应用图标。
 */
object AppIconCache {
    private const val ICON_SIZE_PX = 144

    private val cache = LruCache<String, ImageBitmap>(400)

    fun clear() {
        cache.evictAll()
    }

    fun getIcon(context: Context, component: ComponentName?): ImageBitmap? {
        if (component == null) return null
        val key = component.flattenToString()
        cache.get(key)?.let { return it }
        return try {
            val drawable = context.packageManager.getActivityIcon(component)
            val bitmap = drawable
                .toBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
                .asImageBitmap()
            cache.put(key, bitmap)
            bitmap
        } catch (_: Exception) {
            null
        }
    }
}
