package com.example.memorytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.memorytracker.data.local.entity.AchievementEntity

@Dao
interface AchievementDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(achievements: List<AchievementEntity>)

    @Query("UPDATE achievement SET is_completed = :isCompleted WHERE id = :id")
    suspend fun updateCompleted(id: String, isCompleted: Boolean)

    @Query("SELECT * FROM achievement")
    suspend fun getAll(): List<AchievementEntity>

    @Query("DELETE FROM achievement")
    suspend fun deleteAll()
}