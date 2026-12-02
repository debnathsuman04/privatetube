package com.privatetube.app.data.local

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseMigrationTest {

    @Test
    fun migration1To2IsNonDestructiveAndCreatesDownloadsTable() {
        val sql = DatabaseMigrations.CREATE_DOWNLOADS_TABLE_SQL
        val indexSql = DatabaseMigrations.CREATE_DOWNLOADS_INDEX_SQL

        assertTrue(sql.startsWith("CREATE TABLE IF NOT EXISTS `downloads`"))
        assertFalse("Migration must NEVER drop existing tables", sql.uppercase().contains("DROP TABLE"))
        assertTrue(sql.contains("`downloadId` TEXT NOT NULL"))
        assertTrue(sql.contains("`fileUri` TEXT"))
        assertTrue(sql.contains("`status` TEXT NOT NULL"))
        assertTrue(indexSql.contains("CREATE INDEX IF NOT EXISTS"))
        assertTrue(DatabaseMigrations.MIGRATION_1_2.startVersion == 1)
        assertTrue(DatabaseMigrations.MIGRATION_1_2.endVersion == 2)
    }
}
