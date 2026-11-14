package com.example.memorytracker.data.repository

import android.content.Context
import com.example.memorytracker.data.local.dao.MemoryDao
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.example.memorytracker.data.remote.api.LadsDataSource
import com.example.memorytracker.data.remote.model.MemoryDto
import java.io.File

class MemoryRepository(
    private val dao: MemoryDao,
    private val context: Context,
    private val api: LadsDataSource
) {
    /**
     * Синхронизирует базу с актуальными данными data API:
     * - НОВЫЕ карточки (которых нет в базе) -- добавляются как есть
     * - СУЩЕСТВУЮЩИЕ карточки -- игровые поля (статы, stellactrumType,
     *   название и т.п.) обновляются, но isOwned и currentRank сохраняются
     *   как были у пользователя, а не сбрасываются на значения по умолчанию.
     *
     * Вызывается при КАЖДОМ запуске приложения. Если сети нет, берётся
     * последний закэшированный ответ API (см. LadsDataSource); кэша нет
     * только при самом первом запуске без сети -- тогда бросается
     * IOException и база остаётся как есть.
     */
    suspend fun syncWithApi() {
        val dtos = api.fetchMemories()
        val existingByName = dao.getAll().associateBy { it.name }

        val merged = dtos.map { dto ->
            val fresh = dto.toEntity()
            val existing = existingByName[fresh.name]
            if (existing != null) {
                fresh.copy(isOwned = existing.isOwned, currentRank = existing.currentRank)
            } else {
                fresh
            }
        }

        println("MEMORIES: Загружено ${merged.size} карточек из API")
        val newCards = merged.filter { it.name !in existingByName.keys }
        if (newCards.isNotEmpty()) {
            println("MEMORIES: Новых карточек: ${newCards.size}")
            newCards.forEach { println("  + ${it.name}") }
        }

        dao.insertAll(merged)
    }

    suspend fun getAllFromDatabase(): List<MemoryEntity> = dao.getAll()

    suspend fun getByPageName(pageName: String): MemoryEntity? = dao.getByPageName(pageName)

    suspend fun updateOwned(pageName: String, isOwned: Int) = dao.updateOwned(pageName, isOwned)

    suspend fun updateRank(pageName: String, rank: Int?) = dao.updateRank(pageName, rank)

    fun getEmojiForCharacter(character: String): String = when (character) {
        "Xavier" -> "⭐"
        "Zayne" -> "⛄"
        "Rafayel" -> "🐟"
        "Sylus" -> "🚗"
        "Caleb" -> "🍎"
        else -> "🃏"
    }

    fun hasIconFile(iconArt: String): Boolean {
        if (iconArt.isEmpty()) return false
        val file = File(context.filesDir, "icons/cards/$iconArt")
        return file.exists()
    }
}

fun MemoryDto.toEntity() = MemoryEntity(
    pageName = page,
    name = name,
    featuredCharacter = featuredCharacter,
    iconArt = iconArt,
    portraitArt = portraitArt,
    stellactrumType = stellactrumType,
    rarity = rarity,
    slotType = slotType,
    baseHp = baseHp,
    baseAtk = baseAtk,
    baseDef = baseDef,
    baseCritRate = baseCritRate,
    baseCritDamage = baseCritDamage,
    talent = talent,
    releaseDate = releaseDate
)
