package com.example.memorytracker.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.memorytracker.data.local.dao.AchievementDao
import com.example.memorytracker.data.local.dao.BannerDao
import com.example.memorytracker.data.local.dao.EventDao
import com.example.memorytracker.data.local.dao.MemoryDao
import com.example.memorytracker.data.local.dao.OcrScanDao
import com.example.memorytracker.data.local.dao.UpgradePlanDao
import com.example.memorytracker.data.local.dao.WishRecordDao
import com.example.memorytracker.data.local.entity.AchievementEntity
import com.example.memorytracker.data.local.entity.BannerEntity
import com.example.memorytracker.data.local.entity.EventEntity
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.example.memorytracker.data.local.entity.OcrScanEntity
import com.example.memorytracker.data.local.entity.OcrScanRowEntity
import com.example.memorytracker.data.local.entity.OcrScanSessionEntity
import com.example.memorytracker.data.local.entity.UpgradePlanEntity
import com.example.memorytracker.data.local.entity.WishRecordEntity

@Database(
    entities = [
        MemoryEntity::class,
        WishRecordEntity::class,
        BannerEntity::class,
        UpgradePlanEntity::class,
        AchievementEntity::class,
        OcrScanSessionEntity::class,
        OcrScanEntity::class,
        OcrScanRowEntity::class,
        EventEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun memoryDao(): MemoryDao
    abstract fun wishRecordDao(): WishRecordDao
    abstract fun bannerDao(): BannerDao
    abstract fun eventDao(): EventDao
    abstract fun upgradePlanDao(): UpgradePlanDao
    abstract fun achievementDao(): AchievementDao
    abstract fun ocrScanDao(): OcrScanDao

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

        // Миграция 4 -> 5: у карточек появились страницы-источники
        // (поле sourcePages в API): баннеры, промисы, ивенты, магазины.
        // Показываются в деталях карты блоком "Доступно из:". Значения
        // подтянутся при следующей синхронизации с API.
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE memory ADD COLUMN source_pages TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        // Миграция 5 -> 6: OCR-модуль. Таблицы сессии сканирования
        // создаются с нуля, колонка uuid у wish_record nullable --
        // старые записи остаются без uuid до этапа облачной синхронизации.
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE wish_record ADD COLUMN uuid TEXT DEFAULT NULL"
                )
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ocr_scan_session (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        created_at INTEGER NOT NULL,
                        status TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ocr_scan (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        session_id INTEGER NOT NULL,
                        page_number INTEGER,
                        created_at INTEGER NOT NULL,
                        FOREIGN KEY(session_id) REFERENCES ocr_scan_session(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_ocr_scan_session_id ON ocr_scan(session_id)"
                )
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ocr_scan_row (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        scan_id INTEGER NOT NULL,
                        position INTEGER NOT NULL,
                        rarity_raw TEXT NOT NULL,
                        rarity TEXT,
                        card_name_raw TEXT NOT NULL,
                        card_page_name TEXT,
                        banner_name TEXT,
                        time_raw TEXT NOT NULL,
                        time_canonical TEXT,
                        context_json TEXT NOT NULL,
                        status TEXT NOT NULL,
                        selected INTEGER NOT NULL,
                        FOREIGN KEY(scan_id) REFERENCES ocr_scan(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_ocr_scan_row_scan_id ON ocr_scan_row(scan_id)"
                )
            }
        }

        // Миграция 6 -> 7: таблица ивентов (data/events.json): промо,
        // ивенты, промисы с датами и связанными картами. Детали карты
        // показывают найденные по relatedMemories ивенты с датами
        // в блоке "Доступно из:". Заполняется при следующей синхронизации.
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `event` (" +
                            "`name` TEXT NOT NULL, " +
                            "`kind` TEXT NOT NULL, " +
                            "`start_date` TEXT NOT NULL, " +
                            "`end_date` TEXT NOT NULL, " +
                            "`related_memories` TEXT NOT NULL, " +
                            "`series` TEXT NOT NULL, " +
                            "PRIMARY KEY(`name`))"
                )
            }
        }

        // Миграция 7 -> 8: у баннеров появились wiki-страница и
        // альтернативные названия (page и aliases в API). Нужны, чтобы
        // OCR истории круток и разделение по пулам на экране счётчика
        // узнавали баннер по любому его игровому названию. Таблица
        // целиком перезаписывается при синхронизации с API.
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE banner ADD COLUMN page TEXT NOT NULL DEFAULT ''"
                )
                database.execSQL(
                    "ALTER TABLE banner ADD COLUMN aliases TEXT NOT NULL DEFAULT ''"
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
                    .addMigrations(
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .fallbackToDestructiveMigration(false)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}