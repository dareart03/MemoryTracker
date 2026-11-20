package com.example.memorytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.memorytracker.data.local.entity.OcrScanEntity
import com.example.memorytracker.data.local.entity.OcrScanRowEntity
import com.example.memorytracker.data.local.entity.OcrScanSessionEntity
import com.example.memorytracker.data.local.entity.ScanRowStatus
import com.example.memorytracker.data.local.entity.SessionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface OcrScanDao {

    @Insert
    suspend fun insertSession(session: OcrScanSessionEntity): Long

    @Insert
    suspend fun insertScan(scan: OcrScanEntity): Long

    @Insert
    suspend fun insertRows(rows: List<OcrScanRowEntity>)

    @Query("SELECT * FROM ocr_scan_session WHERE id = :sessionId")
    suspend fun getSession(sessionId: Long): OcrScanSessionEntity?

    @Query("UPDATE ocr_scan_session SET status = :status WHERE id = :sessionId")
    suspend fun updateSessionStatus(sessionId: Long, status: SessionStatus)

    @Query("SELECT * FROM ocr_scan WHERE session_id = :sessionId ORDER BY id")
    suspend fun getScans(sessionId: Long): List<OcrScanEntity>

    @Query("SELECT * FROM ocr_scan_row WHERE scan_id = :scanId ORDER BY position")
    suspend fun getRowsForScan(scanId: Long): List<OcrScanRowEntity>

    @Query("SELECT * FROM ocr_scan_row WHERE scan_id IN (SELECT id FROM ocr_scan WHERE session_id = :sessionId) ORDER BY scan_id, position")
    suspend fun getRowsForSession(sessionId: Long): List<OcrScanRowEntity>

    @Query("SELECT * FROM ocr_scan_session WHERE status = 'IN_PROGRESS' ORDER BY id DESC LIMIT 1")
    suspend fun findOpenSession(): OcrScanSessionEntity?

    @Query("SELECT * FROM ocr_scan_row WHERE scan_id IN (SELECT id FROM ocr_scan WHERE session_id = :sessionId)")
    fun observeRowsForSession(sessionId: Long): Flow<List<OcrScanRowEntity>>

    @Query("UPDATE ocr_scan_row SET status = :status, selected = :selected WHERE id = :rowId")
    suspend fun updateRowStatus(rowId: Long, status: ScanRowStatus, selected: Boolean)

    @Query("UPDATE ocr_scan_row SET selected = :selected WHERE id = :rowId")
    suspend fun setRowSelected(rowId: Long, selected: Boolean)

    /** Ручное исправление матчинга: пользователь выбрал карточку сам.
     *  Редкость берём из базы карточек -- она авторитетнее OCR. */
    @Query("UPDATE ocr_scan_row SET card_page_name = :pageName, rarity = :rarity WHERE id = :rowId")
    suspend fun setRowCard(rowId: Long, pageName: String?, rarity: String?)

    /** Полное ручное редактирование строки (редкость/карточка/время). */
    @Query(
        """
        UPDATE ocr_scan_row SET
            rarity = :rarity,
            card_page_name = :cardPageName,
            time_raw = :timeRaw,
            time_canonical = :timeCanonical
        WHERE id = :rowId
        """
    )
    suspend fun updateRow(
        rowId: Long,
        rarity: String?,
        cardPageName: String?,
        timeRaw: String,
        timeCanonical: String?
    )

    @Query("DELETE FROM ocr_scan_session WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)
}
