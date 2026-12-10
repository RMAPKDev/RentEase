package com.rentease.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [CachedRecordEntity::class, SyncCursorEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class RentalDatabase : RoomDatabase() {
    abstract fun cachedRecordDao(): CachedRecordDao
}
