package com.privatetube.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.privatetube.app.data.local.dao.BackupRestoreDao
import com.privatetube.app.data.local.dao.DownloadDao
import com.privatetube.app.data.local.dao.HistoryDao
import com.privatetube.app.data.local.dao.PlaylistDao
import com.privatetube.app.data.local.dao.SubscriptionDao
import com.privatetube.app.data.local.entity.DownloadEntity
import com.privatetube.app.data.local.entity.HistoryEntity
import com.privatetube.app.data.local.entity.LocalPlaylistEntity
import com.privatetube.app.data.local.entity.PlaylistItemEntity
import com.privatetube.app.data.local.entity.SubscriptionEntity

@Database(
    entities = [
        SubscriptionEntity::class,
        HistoryEntity::class,
        LocalPlaylistEntity::class,
        PlaylistItemEntity::class,
        DownloadEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class PrivateTubeDatabase : RoomDatabase() {
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun historyDao(): HistoryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun backupRestoreDao(): BackupRestoreDao
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var INSTANCE: PrivateTubeDatabase? = null

        fun getInstance(context: Context): PrivateTubeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PrivateTubeDatabase::class.java,
                    "privatetube.db"
                )
                    .addMigrations(DatabaseMigrations.MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
