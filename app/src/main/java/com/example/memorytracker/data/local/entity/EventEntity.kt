package com.example.memorytracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "event")
data class EventEntity(
    @PrimaryKey
    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "kind")
    val kind: String,

    @ColumnInfo(name = "start_date")
    val startDate: String,

    @ColumnInfo(name = "end_date")
    val endDate: String,

    // Связанные с ивентом карты, ";;"-разделённый список имен --
    // как featuredMemories у BannerEntity. Приходит из API полем
    // relatedMemories; по нему детали карты находят свои ивенты.
    @ColumnInfo(name = "related_memories")
    val relatedMemories: String,

    @ColumnInfo(name = "series")
    val series: String
)
