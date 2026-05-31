package com.example.memorytracker.data.repository

import android.content.Context
import com.example.memorytracker.data.local.dao.BannerDao
import com.example.memorytracker.data.local.entity.BannerEntity
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class BannerRepository(
    private val dao: BannerDao,
    private val context: Context
) {
    suspend fun loadFromAssets() {
        val json = context.assets.open("banners.json").bufferedReader().readText()
        val type = object : TypeToken<List<BannerJson>>() {}.type
        val banners: List<BannerJson> = Gson().fromJson(json, type)

        val entities = banners.map { it.toEntity() }
        dao.deleteAll()
        dao.insertAll(entities)
    }

    suspend fun getAll(): List<BannerEntity> = dao.getAll()

    suspend fun findByDate(date: String): List<BannerEntity> = dao.findByDate(date)
}

data class BannerJson(
    val name: String,
    val poolType: String,
    val startDate: String,
    val endDate: String,
    val featuredMemories: List<String>?
) {
    fun toEntity() = BannerEntity(
        name = name,
        poolType = poolType,
        startDate = startDate,
        endDate = endDate,
        featuredMemories = featuredMemories?.joinToString(";;") ?: ""
    )
}