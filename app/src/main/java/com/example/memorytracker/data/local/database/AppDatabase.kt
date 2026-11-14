package com.example.memorytracker.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.memorytracker.data.local.dao.AchievementDao
import com.example.memorytracker.data.local.dao.BannerDao
import com.example.memorytracker.data.local.dao.MemoryDao
import com.example.memorytracker.data.local.dao.UpgradePlanDao
import com.example.memorytracker.data.local.dao.WishRecordDao
import com.example.memorytracker.data.local.entity.AchievementEntity
import com.example.memorytracker.data.local.entity.BannerEntity
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.example.memorytracker.data.local.entity.UpgradePlanEntity
import com.example.memorytracker.data.local.entity.WishRecordEntity

@Database(
    entities = [
        MemoryEntity::class,
        WishRecordEntity::class,
        BannerEntity::class,
        UpgradePlanEntity::class,
        AchievementEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun memoryDao(): MemoryDao
    abstract fun wishRecordDao(): WishRecordDao
    abstract fun bannerDao(): BannerDao
    abstract fun upgradePlanDao(): UpgradePlanDao
    abstract fun achievementDao(): AchievementDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // Миграция 2 -> 3: добавляем колонку prev_title в таблицу achievement.
        // Nullable (DEFAULT NULL) -- существующие записи просто получат NULL,
        // заполняется вручную для цепочек с непоследовательными названиями
        // на вики. API такое поле не отдаёт, колонка остаётся для совместимости.
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE achievement ADD COLUMN prev_title TEXT DEFAULT NULL"
                )
            }
        }

        // Миграция 3 -> 4: данные переехали из assets в data API.
        // memory: имя файла портрета карточки приходит из API отдельно
        // (раньше выводилось из icon_art на клиенте).
        // achievement: у скрытых достижений теперь свой флаг, а не
        // category == "Hidden" + реальная категория в hidden_category.
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE memory ADD COLUMN portrait_art TEXT NOT NULL DEFAULT ''"
                )
                database.execSQL(
                    "ALTER TABLE achievement ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "memory_tracker_database"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(false)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}