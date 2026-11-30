package com.ayushshankhdhar.messq.data.local.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "menu_cache") data class MenuEntity(@PrimaryKey val itemId: String, val json: String)
@Entity(tableName = "order_cache") data class OrderEntity(@PrimaryKey val orderId: String, val ownerId: String, val createdAt: Long, val json: String)
@Entity(tableName = "announcement_cache") data class AnnouncementEntity(@PrimaryKey val announcementId: String, val createdAt: Long, val json: String)
