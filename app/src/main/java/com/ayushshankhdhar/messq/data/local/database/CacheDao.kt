package com.ayushshankhdhar.messq.data.local.database

import androidx.room.*

@Dao
abstract class CacheDao {
    @Query("SELECT * FROM menu_cache") abstract suspend fun menu(): List<MenuEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun upsertMenu(list: List<MenuEntity>)
    @Query("DELETE FROM menu_cache") abstract suspend fun clearMenu()
    @Transaction open suspend fun replaceMenu(list: List<MenuEntity>) { clearMenu(); upsertMenu(list) }

    @Query("SELECT * FROM order_cache WHERE ownerId = :uid ORDER BY createdAt DESC") abstract suspend fun orders(uid: String): List<OrderEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun upsertOrders(list: List<OrderEntity>)
    @Query("DELETE FROM order_cache WHERE ownerId = :uid") abstract suspend fun clearOrders(uid: String)
    @Query("DELETE FROM order_cache") abstract suspend fun clearAllOrders()
    @Transaction open suspend fun replaceOrders(uid: String, list: List<OrderEntity>) { clearOrders(uid); upsertOrders(list) }

    @Query("SELECT * FROM announcement_cache ORDER BY createdAt DESC") abstract suspend fun announcements(): List<AnnouncementEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun upsertAnnouncements(list: List<AnnouncementEntity>)
    @Query("DELETE FROM announcement_cache") abstract suspend fun clearAnnouncements()
    @Transaction open suspend fun replaceAnnouncements(list: List<AnnouncementEntity>) { clearAnnouncements(); upsertAnnouncements(list) }
}
