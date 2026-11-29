package com.example.memorytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.memorytracker.data.local.entity.WishRecordEntity

@Dao
interface WishRecordDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: WishRecordEntity): Long

    @Query("SELECT * FROM wish_record ORDER BY pulled_at DESC")
    suspend fun getAll(): List<WishRecordEntity>

    @Query("SELECT * FROM wish_record WHERE rarity = :rarity ORDER BY pulled_at DESC")
    suspend fun getByRarity(rarity: String): List<WishRecordEntity>

    @Query("SELECT * FROM wish_record WHERE memory_page_name = :pageName")
    suspend fun getByMemoryPageName(pageName: String): List<WishRecordEntity>

    @Query("SELECT COUNT(*) FROM wish_record WHERE memory_page_name = :pageName AND is_placeholder = 0")
    suspend fun getDuplicateCount(pageName: String): Int

    @Query("SELECT * FROM wish_record WHERE rarity = '5' ORDER BY pulled_at DESC LIMIT 1")
    suspend fun getLast5Star(): WishRecordEntity?

    @Query("SELECT COUNT(*) FROM wish_record WHERE id > (SELECT COALESCE(MAX(id), 0) FROM wish_record WHERE rarity = '5')")
    suspend fun getCountSinceLast5Star(): Int

    @Query("""
        SELECT COUNT(*) FROM wish_record 
        WHERE id > (
            SELECT COALESCE(MAX(id), 0) FROM wish_record 
            WHERE rarity IN ('4', '5')
        )
    """)
    suspend fun getCountSinceLast4Star(): Int

    @Query("SELECT COUNT(*) FROM wish_record")
    suspend fun getTotalCount(): Int

    // Сводка уже сохранённых круток для count-aware дедупа OCR:
    // сколько записей лежит в базе по каждому ключу
    // (баннер, карта, редкость, время).
    @Query(
        """
        SELECT banner_name AS banner, memory_page_name AS page,
               rarity, pulled_at AS time, COUNT(*) AS count
        FROM wish_record
        GROUP BY banner_name, memory_page_name, rarity, pulled_at
        """
    )
    suspend fun getPullCounts(): List<WishCountGroup>

    // Повторное сканирование страницы, у которой раньше не распознался
    // баннер: дедуп помечает строки как EXISTING и не вставляет их, поэтому
    // имя баннера дозаписываем в уже сохранённые записи отдельно.
    @Query(
        """
        UPDATE wish_record SET banner_name = :banner
        WHERE (banner_name IS NULL OR banner_name = '')
          AND memory_page_name = :page AND rarity = :rarity AND pulled_at = :time
        """
    )
    suspend fun backfillBanner(banner: String, page: String, rarity: String, time: String): Int

    @Query("DELETE FROM wish_record")
    suspend fun deleteAll()
}

data class WishCountGroup(
    val banner: String?,
    val page: String,
    val rarity: String,
    val time: String,
    val count: Int
)