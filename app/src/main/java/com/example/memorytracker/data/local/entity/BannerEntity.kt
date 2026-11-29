package com.example.memorytracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "banner")
data class BannerEntity(
    @PrimaryKey
    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "pool_type")
    val poolType: String,

    @ColumnInfo(name = "start_date")
    val startDate: String,

    @ColumnInfo(name = "end_date")
    val endDate: String,

    @ColumnInfo(name = "featured_memories")
    val featuredMemories: String,

    // Wiki-страница баннера: в игре баннер может называться по странице,
    // а не по name (напр. page "Heating Up" у "Heating Up Rerun (2026)").
    @ColumnInfo(name = "page")
    val page: String = "",

    // Альтернативные названия через ";;" (поле aliases в API).
    @ColumnInfo(name = "aliases")
    val aliases: String = ""
)