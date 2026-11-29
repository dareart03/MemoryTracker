package com.example.memorytracker.data.repository

import com.example.memorytracker.data.local.entity.OcrScanEntity
import com.example.memorytracker.data.local.entity.OcrScanRowEntity
import com.example.memorytracker.data.local.entity.ScanRowStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * История в игре идёт от новых к старым (первая строка первой страницы --
 * последняя крутка), а в wish_record записи должны ложиться от старых
 * к новым: id -- autoincrement и служит тай-брейком круток одной секунды.
 */
class CommitOrderTest {

    private fun scan(id: Long, page: Int?) =
        OcrScanEntity(id = id, sessionId = 1, pageNumber = page, createdAt = id)

    private fun row(scanId: Long, position: Int, time: String) = OcrScanRowEntity(
        id = 0,
        scanId = scanId,
        position = position,
        rarityRaw = "3-Star",
        rarity = "3",
        cardNameRaw = "Xavier: Energy Drink",
        cardPageName = "xavier_energy_drink",
        bannerName = null,
        timeRaw = time,
        timeCanonical = time,
        contextJson = "[]",
        status = ScanRowStatus.NEW,
        selected = true
    )

    private fun keys(rows: List<OcrScanRowEntity>) = rows.map { "${it.scanId}:${it.position}" }

    @Test
    fun `вставка идёт от старых к новым сквозь страницы и батчи одной секунды`() {
        // Стр. 1 отсканирована первой (id=1), стр. 2 -- второй (id=2).
        // Десятка 09:19:03 разорвана: 2 строки внизу стр. 1, 3 вверху стр. 2.
        val scans = listOf(scan(1, page = 1), scan(2, page = 2))
        val rows = listOf(
            row(scanId = 1, position = 0, time = "2026-05-27 10:00:00"),
            row(scanId = 1, position = 13, time = "2026-05-27 09:19:03"),
            row(scanId = 1, position = 14, time = "2026-05-27 09:19:03"),
            row(scanId = 2, position = 0, time = "2026-05-27 09:19:03"),
            row(scanId = 2, position = 1, time = "2026-05-27 09:19:03"),
            row(scanId = 2, position = 2, time = "2026-05-27 09:19:03"),
            row(scanId = 2, position = 8, time = "2026-05-27 08:00:00")
        )

        val ordered = OcrScanRepository.orderRowsForCommit(scans, rows)

        assertEquals(
            listOf(
                "2:8",                      // 08:00 -- самая старая крутка
                "2:2", "2:1", "2:0",        // батч 09:19:03: стр. 2 снизу вверх...
                "1:14", "1:13",             // ...затем хвост батча на стр. 1 снизу вверх
                "1:0"                       // 10:00 -- самая новая
            ),
            keys(ordered)
        )
    }

    @Test
    fun `без номеров страниц более поздний скан считается более старой страницей`() {
        // Естественный порядок сканирования: пользователь листает историю
        // назад, следующий скан -- более старая страница
        val scans = listOf(scan(1, page = null), scan(2, page = null))
        val rows = listOf(
            row(scanId = 1, position = 0, time = "2026-05-27 09:19:03"),
            row(scanId = 2, position = 0, time = "2026-05-27 09:19:03")
        )

        val ordered = OcrScanRepository.orderRowsForCommit(scans, rows)

        assertEquals(listOf("2:0", "1:0"), keys(ordered))
    }
}
