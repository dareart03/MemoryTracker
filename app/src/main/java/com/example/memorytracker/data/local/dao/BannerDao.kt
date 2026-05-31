package com.example.memorytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.memorytracker.data.local.entity.BannerEntity

@Dao
interface BannerDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(banners: List<BannerEntity>)

    @Query("SELECT * FROM `banner`")
    suspend fun getAll(): List<BannerEntity>

    @Query("SELECT * FROM `banner` WHERE :date BETWEEN start_date AND end_date")
    suspend fun findByDate(date: String): List<BannerEntity>

    @Query("DELETE FROM `banner`")
    suspend fun deleteAll()
}