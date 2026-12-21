package com.test.app.democode.launcher.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * launcher.db 的建表与升级，表结构参照 AOSP Launcher3 的 favorites / workspaceScreens。
 */
class LauncherDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE favorites (
                _id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT,
                intent TEXT,
                itemType INTEGER NOT NULL,
                container INTEGER NOT NULL,
                screen INTEGER NOT NULL,
                cellX INTEGER NOT NULL,
                cellY INTEGER NOT NULL,
                spanX INTEGER NOT NULL DEFAULT 1,
                spanY INTEGER NOT NULL DEFAULT 1,
                rank INTEGER NOT NULL DEFAULT 0,
                profileId INTEGER NOT NULL DEFAULT 0,
                restored INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE workspaceScreens (
                _id INTEGER PRIMARY KEY,
                screenRank INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS favorites")
        db.execSQL("DROP TABLE IF EXISTS workspaceScreens")
        onCreate(db)
    }

    companion object {
        const val DB_NAME = "launcher.db"
        const val DB_VERSION = 1
    }
}
