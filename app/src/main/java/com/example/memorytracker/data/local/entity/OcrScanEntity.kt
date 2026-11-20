package com.example.memorytracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ocr_scan",
    foreignKeys = [
        ForeignKey(
            entity = OcrScanSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("session_id")]
)
data class OcrScanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // Одно нажатие кнопки сканирования = один скан (одна страница игры)
    @ColumnInfo(name = "session_id")
    val sessionId: Long,

    // Номер страницы из игрового пагинатора -- только подсказка для
    // прогресса и детекта повторного скана, НЕ часть идентичности записи
    @ColumnInfo(name = "page_number")
    val pageNumber: Int?,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
