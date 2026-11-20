package com.example.memorytracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ocr_scan_row",
    foreignKeys = [
        ForeignKey(
            entity = OcrScanEntity::class,
            parentColumns = ["id"],
            childColumns = ["scan_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("scan_id")]
)
data class OcrScanRowEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "scan_id")
    val scanId: Long,

    // Порядок строки внутри скана, сверху вниз -- порядок важен для
    // подсчёта экземпляров (две одинаковые карты в одной десятке)
    @ColumnInfo(name = "position")
    val position: Int,

    @ColumnInfo(name = "rarity_raw")
    val rarityRaw: String,

    // Нормализованная редкость "3"/"4"/"5", null если OCR не распознал
    @ColumnInfo(name = "rarity")
    val rarity: String?,

    @ColumnInfo(name = "card_name_raw")
    val cardNameRaw: String,

    // Канонический page_name карточки из таблицы memory
    // (fuzzy-матчинг OCR-имени), null если не сматчилось
    @ColumnInfo(name = "card_page_name")
    val cardPageName: String?,

    @ColumnInfo(name = "banner_name")
    val bannerName: String?,

    @ColumnInfo(name = "time_raw")
    val timeRaw: String,

    // Время в каноническом "yyyy-MM-dd HH:mm:ss", null если не распарсилось
    @ColumnInfo(name = "time_canonical")
    val timeCanonical: String?,

    // JSON-массив канонических имён соседей (до 2 сверху + до 2 снизу) --
    // вспомогательный контекст для экрана проверки и разруливания дублей
    @ColumnInfo(name = "context_json")
    val contextJson: String,

    @ColumnInfo(name = "status")
    val status: ScanRowStatus,

    @ColumnInfo(name = "selected")
    val selected: Boolean
)

enum class ScanRowStatus {
    // Ещё не сверяли с базой (начальное состояние)
    PENDING,

    // Все экземпляры группы уже есть в базе
    EXISTING,

    // Экземпляров в сканах больше, чем в базе -- лишние считаем новыми
    NEW,

    // Имя не сматчилось к известной карточке
    NAME_UNMATCHED,

    // Время не распарсилось
    TIME_INVALID
}
