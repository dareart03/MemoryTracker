package com.example.memorytracker.data.repository

import android.content.Context
import com.example.memorytracker.data.local.dao.MemoryDao
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

class MemoryRepository(
    private val dao: MemoryDao,
    private val context: Context
) {
    suspend fun loadFromAssets(): List<MemoryEntity> {
        val json = context.assets.open("memories.json").bufferedReader().readText()
        val type = object : TypeToken<List<MemoryJson>>() {}.type
        val memories: List<MemoryJson> = Gson().fromJson(json, type)
        val entities = memories.map { it.toEntity() }

        // Логируем количество
        println("MEMORIES: Загружено ${entities.size} карточек из assets")

        // Проверяем, какие карточки новые
        val existingNames = dao.getAll().map { it.name }.toSet()
        val newCards = entities.filter { it.name !in existingNames }
        if (newCards.isNotEmpty()) {
            println("MEMORIES: Новых карточек: ${newCards.size}")
            newCards.forEach { println("  + ${it.name}") }
        }

        return entities
    }

    suspend fun saveToDatabase(entities: List<MemoryEntity>) {
        dao.insertAll(entities)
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
        val filename = iconArt.replace(" ", "_")
        val file = File(context.filesDir, "icons/cards/$filename")
        return file.exists()
    }
}

data class MemoryJson(
    val page: String,
    val name: String,
    val featuredCharacter: String,
    val iconArt: String,
    val stellactrumType: String,
    val rarity: String,
    val slotType: String,
    val baseHp: String,
    val baseAtk: String,
    val baseDef: String,
    val baseCritRate: String,
    val baseCritDamage: String,
    val talent: String,
    val releaseDate: String
) {
    fun toEntity() = MemoryEntity(
        pageName = page,
        name = name,
        featuredCharacter = featuredCharacter,
        iconArt = iconArt,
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
}