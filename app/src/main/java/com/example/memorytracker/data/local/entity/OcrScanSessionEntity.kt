package com.example.memorytracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ocr_scan_session")
data class OcrScanSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "status")
    val status: SessionStatus
)

enum class SessionStatus {
    IN_PROGRESS,
    COMMITTED,
    DISCARDED
}
