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
     * Пустой ответ (глюк сервера/кэша) таблицу НЕ стирает: пустая
     * таблица ломает сопоставление баннеров у OCR и классификатора.
     */
    suspend fun syncWithApi() {
        val banners = api.fetchBanners()
        if (banners.isEmpty()) {
            println("SYNC: API вернул пустой список баннеров, таблица оставлена как есть")
            return
        }
        dao.deleteAll()
        dao.insertAll(banners.mapNotNull { it.toEntity() })
    }

    suspend fun getAll(): List<BannerEntity> = dao.getAll()

    suspend fun findByDate(date: String): List<BannerEntity> = dao.findByDate(date)
}

// Поля DTO nullable (см. комментарий у BannerDto): коалесцим здесь.
// Баннер без имени (первичный ключ) пропускаем целиком.
fun BannerDto.toEntity(): BannerEntity? {
    val bannerName = name?.takeIf { it.isNotBlank() } ?: return null
    return BannerEntity(
        name = bannerName,
        poolType = kind.orEmpty(),
        startDate = startDate.orEmpty(),
        endDate = endDate.orEmpty(),
        featuredMemories = featuredMemories.orEmpty().joinToString(";;"),
        page = page.orEmpty(),
        aliases = aliases.orEmpty().joinToString(";;")
    )
}
