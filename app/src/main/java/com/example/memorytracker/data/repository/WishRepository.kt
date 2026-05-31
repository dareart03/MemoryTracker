package com.example.memorytracker.data.repository

import com.example.memorytracker.data.local.dao.MemoryDao
import com.example.memorytracker.data.local.dao.WishRecordDao
import com.example.memorytracker.data.local.entity.WishRecordEntity

class WishRepository(
    private val wishDao: WishRecordDao,
    private val memoryDao: MemoryDao
) {
    suspend fun addRecord(record: WishRecordEntity): Long {
        val id = wishDao.insert(record)

        // Автоматически отмечаем карточку как полученную
        if (record.isPlaceholder == 0) {
            memoryDao.updateOwned(record.memoryPageName, isOwned = 1)

            // Считаем дубликаты и обновляем ранг
            val count = wishDao.getDuplicateCount(record.memoryPageName)
            val rank = when {
                count >= 4 -> 3
                count >= 1 -> count - 1
                else -> 0
            }
            memoryDao.updateRank(record.memoryPageName, rank)
        }

        return id
    }

    suspend fun getAll(): List<WishRecordEntity> = wishDao.getAll()

    suspend fun getByRarity(rarity: String): List<WishRecordEntity> = wishDao.getByRarity(rarity)

    suspend fun getCountSinceLast5Star(): Int = wishDao.getCountSinceLast5Star()

    suspend fun getCountSinceLast4Star(): Int = wishDao.getCountSinceLast4Star()

    suspend fun getTotalCount(): Int = wishDao.getTotalCount()
}