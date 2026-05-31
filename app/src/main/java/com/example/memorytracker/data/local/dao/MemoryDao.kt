package com.example.memorytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.memorytracker.data.local.entity.MemoryEntity

@Dao
interface MemoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(memories: List<MemoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memory: MemoryEntity)

    @Update
    suspend fun update(memory: MemoryEntity)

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