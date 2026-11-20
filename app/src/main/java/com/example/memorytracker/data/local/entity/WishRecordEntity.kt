package com.example.memorytracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "wish_record",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["page_name"],
            childColumns = ["memory_page_name"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class WishRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "memory_page_name")
    val memoryPageName: String,

    @ColumnInfo(name = "rarity")
    val rarity: String,

    @ColumnInfo(name = "banner_name")
    val bannerName: String? = null,

    @ColumnInfo(name = "pulled_at")
    val pulledAt: String,

    @ColumnInfo(name = "is_featured")
    val isFeatured: Int? = null,

    @ColumnInfo(name = "is_placeholder")
    val isPlaceholder: Int = 0,

    // UUID для будущей синхронизации между устройствами. У записей,
    // созданных до появления колонки, null -- подтянется на этапе облака.
    @ColumnInfo(name = "uuid")
    val uuid: String? = UUID.randomUUID().toString()
)