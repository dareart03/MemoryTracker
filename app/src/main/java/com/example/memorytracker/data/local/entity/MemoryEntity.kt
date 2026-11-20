package com.example.memorytracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memory")
data class MemoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "page_name")
    val pageName: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "featured_character")
    val featuredCharacter: String,

    @ColumnInfo(name = "icon_art")
    val iconArt: String,

    // Имя файла в images.zip (папка portraits/), приходит из API как есть
    @ColumnInfo(name = "portrait_art")
    val portraitArt: String = "",

    @ColumnInfo(name = "stellactrum_type")
    val stellactrumType: String,

    @ColumnInfo(name = "rarity")
    val rarity: String,

    @ColumnInfo(name = "slot_type")
    val slotType: String,

    @ColumnInfo(name = "base_hp")
    val baseHp: String,

    @ColumnInfo(name = "base_atk")
    val baseAtk: String,

    @ColumnInfo(name = "base_def")
    val baseDef: String,

    @ColumnInfo(name = "base_crit_rate")
    val baseCritRate: String,

    @ColumnInfo(name = "base_crit_damage")
    val baseCritDamage: String,

    @ColumnInfo(name = "talent")
    val talent: String,

    @ColumnInfo(name = "release_date")
    val releaseDate: String,

    // Страницы-источники карты (баннеры, промисы, ивенты, магазины),
    // ";;"-разделённый список -- как featuredMemories у BannerEntity.
    // Приходит из API полем sourcePages.
    @ColumnInfo(name = "source_pages")
    val sourcePages: String = "",

    @ColumnInfo(name = "is_owned")
    val isOwned: Int = 0,

    @ColumnInfo(name = "current_rank")
    val currentRank: Int? = null
)