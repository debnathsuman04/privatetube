package com.privatetube.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.privatetube.app.data.local.entity.SubscriptionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY subscribedAtMs DESC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions ORDER BY subscribedAtMs DESC")
    suspend fun getAllOnce(): List<SubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SubscriptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SubscriptionEntity>)

    @Query("DELETE FROM subscriptions WHERE channelUrl = :channelUrl")
    suspend fun deleteByUrl(channelUrl: String)

    @Query("DELETE FROM subscriptions")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceSubscriptions(newSubscriptions: List<SubscriptionEntity>) {
        clearAll()
        if (newSubscriptions.isNotEmpty()) {
            upsertAll(newSubscriptions)
        }
    }
}
