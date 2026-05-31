package com.example.memorytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.memorytracker.data.local.entity.UpgradePlanEntity

@Dao
interface UpgradePlanDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(plan: UpgradePlanEntity): Long

    @Delete
    suspend fun delete(plan: UpgradePlanEntity)

    @Query("SELECT * FROM upgrade_plan")
    suspend fun getAll(): List<UpgradePlanEntity>

    @Query("UPDATE upgrade_plan SET from_level = :from, to_level = :to WHERE id = :planId")
    suspend fun updatePlan(planId: Long, from: Int, to: Int)

    @Query("DELETE FROM upgrade_plan")
    suspend fun deleteAll()
}