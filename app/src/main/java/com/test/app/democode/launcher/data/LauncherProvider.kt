package com.test.app.democode.launcher.data

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri

/**
 * 对应 AOSP 的 LauncherProvider：Launcher 数据持久化入口。
 * 外部（LauncherModel）通过 ContentResolver 读写 favorites / workspaceScreens。
 */
class LauncherProvider : ContentProvider() {

    private lateinit var dbHelper: LauncherDatabaseHelper

    override fun onCreate(): Boolean {
        dbHelper = LauncherDatabaseHelper(context!!)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val table = tableFor(uri) ?: return null
        return dbHelper.readableDatabase.query(table, projection, selection, selectionArgs, null, null, sortOrder)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        val table = tableFor(uri) ?: return null
        val id = dbHelper.writableDatabase.insert(table, null, values)
        return if (id >= 0) ContentUris.withAppendedId(uri, id) else null
    }

    override fun bulkInsert(uri: Uri, values: Array<out ContentValues>): Int {
        val table = tableFor(uri) ?: return 0
        val db = dbHelper.writableDatabase
        var count = 0
        db.beginTransaction()
        try {
            for (value in values) {
                if (db.insert(table, null, value) >= 0) count++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return count
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        val table = tableFor(uri) ?: return 0
        return dbHelper.writableDatabase.delete(table, selection, selectionArgs)
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int {
        val table = tableFor(uri) ?: return 0
        return dbHelper.writableDatabase.update(table, values, selection, selectionArgs)
    }

    override fun getType(uri: Uri): String? = null

    private fun tableFor(uri: Uri): String? = when (uri.pathSegments.firstOrNull()) {
        "favorites" -> "favorites"
        "workspaceScreens" -> "workspaceScreens"
        else -> null
    }

    companion object {
        private const val AUTHORITY_SUFFIX = ".launcher.settings"

        fun authority(context: Context): String = context.packageName + AUTHORITY_SUFFIX

        fun favoritesUri(context: Context): Uri =
            Uri.parse("content://${authority(context)}/favorites")

        fun screensUri(context: Context): Uri =
            Uri.parse("content://${authority(context)}/workspaceScreens")
    }
}
