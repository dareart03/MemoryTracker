package com.example.memorytracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "upgrade_plan",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["page_name"],
            childColumns = ["memory_page_name"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class UpgradePlanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "memory_page_name")
    val memoryPageName: String,

    @ColumnInfo(name = "from_level")
    val fromLevel: Int,

    @ColumnInfo(name = "to_level")
    val toLevel: Int
)