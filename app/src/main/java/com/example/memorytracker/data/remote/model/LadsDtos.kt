package com.example.memorytracker.data.remote.model

import com.google.gson.annotations.SerializedName

/**
 * DTO данных API https://dareart03.github.io/lads-data/
 * (форматы файлов -- в schemas/ репозитория lads-data).
 */

data class MemoryDto(
    @SerializedName("page") val page: String,
    @SerializedName("name") val name: String,
    @SerializedName("featuredCharacter") val featuredCharacter: String,
    @SerializedName("stellactrumType") val stellactrumType: String,
    @SerializedName("rarity") val rarity: String,
    @SerializedName("slotType") val slotType: String,
    @SerializedName("baseHp") val baseHp: String = "",
    @SerializedName("baseAtk") val baseAtk: String = "",
    @SerializedName("baseDef") val baseDef: String = "",
    @SerializedName("baseCritRate") val baseCritRate: String = "",
    @SerializedName("baseCritDamage") val baseCritDamage: String = "",
    @SerializedName("talent") val talent: String = "",
    @SerializedName("releaseDate") val releaseDate: String = "",
    // Страницы-источники карты (баннеры, промисы, ивенты, магазины).
    // Имена wiki-страниц, как в API; показываются в деталях карты
    // блоком "Доступно из:".
    @SerializedName("sourcePages") val sourcePages: List<String> = emptyList(),
    // Имена файлов в images.zip (папки cards/ и portraits/) -- уже с
    // подчёркиваниями и расширением .webp, подставляются в путь как есть.
    @SerializedName("iconArt") val iconArt: String = "",
    @SerializedName("portraitArt") val portraitArt: String = ""
)

data class BannerDto(
    @SerializedName("page") val page: String,
    @SerializedName("name") val name: String,
    @SerializedName("kind") val kind: String = "",
    @SerializedName("wikiType") val wikiType: String = "",
    @SerializedName("startDate") val startDate: String = "",
    @SerializedName("endDate") val endDate: String = "",
    @SerializedName("featuredMemories") val featuredMemories: List<String> = emptyList(),
    @SerializedName("status") val status: String = ""
)

// Ивент/промо (10 Days With You, промисы, ивент-магазины и т.п.).
// Даты, как у баннеров; relatedMemories -- карты, с которыми ивент
// связан напрямую (награда промиса, фича-ивент и т.п.), по ним детали
// карты показывают ивент с датами в блоке "Доступно из:".
data class EventDto(
    @SerializedName("page") val page: String,
    @SerializedName("name") val name: String,
    @SerializedName("kind") val kind: String = "",
    @SerializedName("startDate") val startDate: String = "",
    @SerializedName("endDate") val endDate: String = "",
    @SerializedName("series") val series: String = "",
    @SerializedName("relatedMemories") val relatedMemories: List<String> = emptyList()
)

data class AchievementDto(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("description") val description: String,
    @SerializedName("category") val category: String,
    @SerializedName("hidden") val hidden: Boolean = false,
    @SerializedName("rewards") val rewards: List<RewardDto> = emptyList()
)

data class RewardDto(
    @SerializedName("name") val name: String,
    @SerializedName("amount") val amount: String = "",
    @SerializedName("rarity") val rarity: String = ""
)

// Затраты на прокачку памяти по редкостям. expPerLevel -- опыт за каждый
// переход на новый уровень (индекс 0 = подъём с 1-го на 2-й, всего 79
// значений для уровней 1..80). brackets -- оплата за десятку уровней
// (золото/кристаллы в конце интервала, heart для пробуждения на 80),
// уровни в них 1-based ("from": 1, "to": 10).
data class UpgradeCostsRarityDto(
    @SerializedName("expPerLevel") val expPerLevel: List<Int> = emptyList(),
    @SerializedName("brackets") val brackets: List<UpgradeCostDto> = emptyList()
)

// Одна строка-десятка затрат. Уровни 1-based ("from": 1, "to": 10).
// exp -- суммарный опыт за прохождение интервала, heart -- редкость
// Awakening Heart для пробуждения на 80.
data class UpgradeCostDto(
    @SerializedName("from") val from: Int,
    @SerializedName("to") val to: Int,
    @SerializedName("exp") val exp: Int = 0,
    @SerializedName("gold") val gold: Int = 0,
    @SerializedName("n") val n: Int = 0,
    @SerializedName("r") val r: Int = 0,
    @SerializedName("sr") val sr: Int = 0,
    @SerializedName("heart") val heart: String? = null,
    @SerializedName("note") val note: String? = null
)
