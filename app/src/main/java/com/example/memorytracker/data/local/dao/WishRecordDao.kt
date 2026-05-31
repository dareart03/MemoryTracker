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

    @Query("DELETE FROM wish_record")
    suspend fun deleteAll()
}