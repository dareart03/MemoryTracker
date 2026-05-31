package com.example.memorytracker.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.memorytracker.data.local.dao.BannerDao
import com.example.memorytracker.data.local.dao.MemoryDao
import com.example.memorytracker.data.local.dao.UpgradePlanDao
import com.example.memorytracker.data.local.dao.WishRecordDao
import com.example.memorytracker.data.local.entity.BannerEntity
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.example.memorytracker.data.local.entity.UpgradePlanEntity
import com.example.memorytracker.data.local.entity.WishRecordEntity

@Database(
    entities = [
        MemoryEntity::class,
        WishRecordEntity::class,
        BannerEntity::class,
        UpgradePlanEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun memoryDao(): MemoryDao
    abstract fun wishRecordDao(): WishRecordDao
    abstract fun bannerDao(): BannerDao
    abstract fun upgradePlanDao(): UpgradePlanDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "memory_tracker_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}