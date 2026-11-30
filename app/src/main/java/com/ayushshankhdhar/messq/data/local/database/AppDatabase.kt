package com.ayushshankhdhar.messq.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [MenuEntity::class, OrderEntity::class, AnnouncementEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() { abstract fun cacheDao(): CacheDao }
