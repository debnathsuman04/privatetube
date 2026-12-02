package com.privatetube.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {
    const val CREATE_DOWNLOADS_TABLE_SQL =
        "CREATE TABLE IF NOT EXISTS `downloads` (" +
            "`downloadId` TEXT NOT NULL, " +
            "`videoUrl` TEXT NOT NULL, " +
            "`title` TEXT NOT NULL, " +
            "`uploaderName` TEXT NOT NULL, " +
            "`thumbnailUrl` TEXT, " +
            "`mediaType` TEXT NOT NULL, " +
            "`fileUri` TEXT, " +
            "`fileName` TEXT NOT NULL, " +
            "`mimeType` TEXT NOT NULL, " +
            "`status` TEXT NOT NULL, " +
            "`progressPercent` INTEGER NOT NULL, " +
            "`qualityLabel` TEXT NOT NULL, " +
            "`errorMessage` TEXT, " +
            "`createdAtMs` INTEGER NOT NULL, " +
            "PRIMARY KEY(`downloadId`))"

    const val CREATE_DOWNLOADS_INDEX_SQL =
        "CREATE INDEX IF NOT EXISTS `index_downloads_createdAtMs` ON `downloads` (`createdAtMs` DESC)"

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(CREATE_DOWNLOADS_TABLE_SQL)
            db.execSQL(CREATE_DOWNLOADS_INDEX_SQL)
        }
    }
}
