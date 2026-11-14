package com.example.memorytracker.data.repository

import com.example.memorytracker.data.local.dao.BannerDao
import com.example.memorytracker.data.local.entity.BannerEntity
import com.example.memorytracker.data.remote.api.LadsDataSource
import com.example.memorytracker.data.remote.model.BannerDto

class BannerRepository(
    private val dao: BannerDao,
    private val api: LadsDataSource
) {
    /**
     * Полностью перезаписывает таблицу баннеров данными из API
     * (пользовательского состояния у баннеров нет, поэтому merge
     * не нужен). Без сети берётся последний закэшированный ответ.
     */
    suspend fun syncWithApi() {
        val banners = api.fetchBanners()
        dao.deleteAll()
        dao.insertAll(banners.map { it.toEntity() })
    }

    suspend fun getAll(): List<BannerEntity> = dao.getAll()

    suspend fun findByDate(date: String): List<BannerEntity> = dao.findByDate(date)
}

fun BannerDto.toEntity() = BannerEntity(
    name = name,
    poolType = kind,
    startDate = startDate,
    endDate = endDate,
    featuredMemories = featuredMemories.joinToString(";;")
)
