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

/**
 * "Гарант" для каждой записи: сколько круток прошло с последней карты
 * того же типа или выше, включая текущую (id -> число). Поэтому у 3★
 * всегда 1 (любая карта -- 3★ или выше), у 4★ -- до 10 (гарантия игры:
 * 4★ падает хотя бы раз в 10 круток), у 5★ -- до 70; 4★ гарант 5★
 * не сбрасывает. [chronological] -- записи от старых к новым.
 */
internal fun computeGuarantees(chronological: List<WishRecordEntity>): Map<Long, Int> {
    val map = HashMap<Long, Int>()
    var last4Plus = -1
    var last5 = -1
    chronological.forEachIndexed { index, record ->
        when (record.rarity) {
            "5" -> {
                map[record.id] = index - last5
                last5 = index
                last4Plus = index
            }
            "4" -> {
                map[record.id] = index - last4Plus
                last4Plus = index
            }
            else -> map[record.id] = 1
        }
    }
    return map
}