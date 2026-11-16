package com.example.memorytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.memorytracker.data.local.entity.MemoryEntity

@Dao
interface MemoryDao {

    // IGNORE, а не REPLACE: INSERT OR REPLACE удаляет старую строку
    // памяти и из-за onDelete = CASCADE у upgrade_plan заодно стирает
    // планы прокачки этой карты. Синхронизация обновляет существующие
    // строки через @Update и добавляет новые через этот IGNORE-вызов.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(memories: List<MemoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memory: MemoryEntity)

    @Update
    suspend fun update(memory: MemoryEntity)

    @Update
    suspend fun updateAll(memories: List<MemoryEntity>)

    @Delete
    suspend fun delete(memory: MemoryEntity)

    @Query("SELECT * FROM memory")
    suspend fun getAll(): List<MemoryEntity>

    @Query("SELECT * FROM memory WHERE page_name = :pageName")
    suspend fun getByPageName(pageName: String): MemoryEntity?

    @Query("SELECT * FROM memory WHERE featured_character = :character")
    suspend fun getByCharacter(character: String): List<MemoryEntity>

    @Query("SELECT * FROM memory WHERE rarity = :rarity")
    suspend fun getByRarity(rarity: String): List<MemoryEntity>

    @Query("UPDATE memory SET is_owned = :isOwned WHERE page_name = :pageName")
    suspend fun updateOwned(pageName: String, isOwned: Int)

    @Query("UPDATE memory SET current_rank = :rank WHERE page_name = :pageName")
    suspend fun updateRank(pageName: String, rank: Int?)
}