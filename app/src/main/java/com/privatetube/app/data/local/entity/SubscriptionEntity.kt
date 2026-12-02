package com.privatetube.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "subscriptions",
    indices = [Index(value = ["subscribedAtMs"], orders = [Index.Order.DESC])]
)
data class SubscriptionEntity(
    @PrimaryKey val channelUrl: String,
    val name: String,
    val avatarUrl: String? = null,
    val subscriberCount: Long = -1L,
    val subscribedAtMs: Long = System.currentTimeMillis()
)
