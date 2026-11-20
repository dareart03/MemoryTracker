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
        // Сопоставляем без учёта регистра: на вики названия иногда
        // меняют капитализацию ("Sylus: Shoo-in" -> "Sylus: Shoo-In"),
        // и это та же карта с сохранённым прогрессом, а не новая.
        val existingByName = dao.getAll().associateBy { it.name.lowercase() }

        val merged = dtos.map { dto ->
            val fresh = dto.toEntity()
            val existing = existingByName[fresh.name.lowercase()]
            if (existing != null) {
                fresh.copy(isOwned = existing.isOwned, currentRank = existing.currentRank)
            } else {
                fresh
            }
        }

        println("MEMORIES: Загружено ${merged.size} карточек из API")
        val newCards = merged.filter { it.name.lowercase() !in existingByName.keys }
        if (newCards.isNotEmpty()) {
            println("MEMORIES: Новых карточек: ${newCards.size}")
            newCards.forEach { println("  + ${it.name}") }
        }

        // Удаляем карты, которых больше нет в API, и старые строки карты,
        // у которой сменился pageName (переименование страницы на вики,
        // включая смену регистра): иначе остаются призрачные дубликаты.
        // Пометки владения при этом не теряются -- они перенесены выше.
        val freshNames = merged.map { it.name.lowercase() }.toSet()
        val freshPageNames = merged.map { it.pageName }.toSet()
        existingByName.values
            .filter { it.name.lowercase() !in freshNames || it.pageName !in freshPageNames }
            .forEach {
                dao.delete(it)
                println("MEMORIES: Удалена исчезнувшая из API карточка: ${it.name}")
            }

        // Обновляем существующие строки по PK и добавляем новые. Нельзя
        // REPLACE-вставкой по всему списку: она удаляет+вставляет каждую
        // строку, и каскадный внешний ключ upgrade_plan -> memory стирает
        // планы прокачки при каждом запуске приложения.
        dao.updateAll(merged)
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
    releaseDate = releaseDate,
    sourcePages = sourcePages.joinToString(";;")
)
