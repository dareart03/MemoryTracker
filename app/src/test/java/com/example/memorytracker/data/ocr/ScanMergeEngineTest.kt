package com.example.memorytracker.data.ocr

import com.example.memorytracker.data.local.entity.ScanRowStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanMergeEngineTest {

    private fun verdictsByRow(result: ScanMergeEngine.MergeResult) =
        result.verdicts.associateBy { it.rowId }

    @Test
    fun `разорванная десятка сквозь страницы даёт 10 новых записей`() {
        val result = ScanMergeEngine.merge(ScanFixtures.twoScans(), emptyMap())

        assertEquals(10, result.summary.totalSightings)
        assertEquals(10, result.summary.newCount)
        assertEquals(0, result.summary.existingCount)
    }

    @Test
    fun `две одинаковые карты в одном батче не схлопываются`() {
        val result = ScanMergeEngine.merge(ScanFixtures.twoScans(), emptyMap())
        val doctorsOrders = result.verdicts.filter {
            it.status == ScanRowStatus.NEW &&
                ScanFixtures.page2().any { r -> r.rowId == it.rowId && r.cardPageName == "zayne_doctors_orders" }
        }

        assertEquals(2, doctorsOrders.size)
    }

    @Test
    fun `экземпляры сверх уже сохранённого количества считаются новыми`() {
        // В базе уже лежит одна "Zayne: Doctor's Orders" из этого батча
        val dbCounts = mapOf(ScanFixtures.key("zayne_doctors_orders", "3") to 1)
        val result = ScanMergeEngine.merge(ScanFixtures.twoScans(), dbCounts)

        val doctorsRows = ScanFixtures.page2()
            .filter { it.cardPageName == "zayne_doctors_orders" }
            .map { it.rowId }
        val verdicts = verdictsByRow(result)

        // первая совпала с базой, вторая -- новая
        assertEquals(ScanRowStatus.EXISTING, verdicts[doctorsRows[0]]!!.status)
        assertFalse(verdicts[doctorsRows[0]]!!.selected)
        assertEquals(ScanRowStatus.NEW, verdicts[doctorsRows[1]]!!.status)
        assertTrue(verdicts[doctorsRows[1]]!!.selected)
        assertEquals(1, result.summary.existingCount)
        assertEquals(9, result.summary.newCount)
    }

    @Test
    fun `полностью сохранённый батч целиком считается существующим`() {
        val allKeys = (ScanFixtures.page1Tail() + ScanFixtures.page2())
            .groupingBy { ScanFixtures.key(it.cardPageName!!, it.rarity!!) }
            .eachCount()
        val result = ScanMergeEngine.merge(ScanFixtures.twoScans(), allKeys)

        assertEquals(0, result.summary.newCount)
        assertEquals(10, result.summary.existingCount)
        assertTrue(result.verdicts.none { it.selected })
    }

    @Test
    fun `разные баннеры с одной картой и временем -- разные группы`() {
        val scans = listOf(
            ScanMergeEngine.EngineScan(
                scanId = 1,
                rows = listOf(
                    ScanFixtures.page1Tail().first().copy(rowId = 1, banner = "Kitten Included"),
                    ScanFixtures.page1Tail().first().copy(rowId = 2, banner = "Your Skyblue")
                )
            )
        )
        // В базе одна копия в другом баннере
        val dbCounts = mapOf(
            ScanFixtures.key("xavier_energy_drink", "3", banner = "Your Skyblue") to 1
        )
        val result = ScanMergeEngine.merge(scans, dbCounts)
        val verdicts = verdictsByRow(result)

        assertEquals(ScanRowStatus.NEW, verdicts[1]!!.status)
        assertEquals(ScanRowStatus.EXISTING, verdicts[2]!!.status)
    }

    @Test
    fun `несматченное имя и невалидное время выделяются отдельными статусами`() {
        val scans = listOf(
            ScanMergeEngine.EngineScan(
                scanId = 1,
                rows = listOf(
                    EngineRowStub.row(rowId = 1, pageName = null, time = ScanFixtures.BATCH_TIME),
                    EngineRowStub.row(rowId = 2, pageName = "zayne_no", time = null),
                    EngineRowStub.row(rowId = 3, pageName = "zayne_no", time = "2026-05-27 10:26:07")
                )
            )
        )
        val result = ScanMergeEngine.merge(scans, emptyMap())
        val verdicts = verdictsByRow(result)

        assertEquals(ScanRowStatus.NAME_UNMATCHED, verdicts[1]!!.status)
        assertEquals(ScanRowStatus.TIME_INVALID, verdicts[2]!!.status)
        assertEquals(ScanRowStatus.NEW, verdicts[3]!!.status)
        assertEquals(1, result.summary.unmatchedNameCount)
        assertEquals(1, result.summary.invalidTimeCount)
    }

    @Test
    fun `одиночные крутки с уникальным временем -- независимые новые записи`() {
        val scans = listOf(
            ScanMergeEngine.EngineScan(
                scanId = 1,
                rows = listOf(
                    EngineRowStub.row(rowId = 1, pageName = "sylus_shoo_in", time = "2026-05-27 10:26:11"),
                    EngineRowStub.row(rowId = 2, pageName = "zayne_no", time = "2026-05-27 10:26:07")
                )
            )
        )
        val result = ScanMergeEngine.merge(scans, emptyMap())

        assertEquals(2, result.summary.newCount)
        assertTrue(result.verdicts.all { it.selected })
    }

    @Test
    fun `идентичные сканы распознаются как повторное нажатие`() {
        val a = ScanFixtures.page2()
        val b = ScanFixtures.page2().map { it.copy(rowId = it.rowId + 1000) }

        assertTrue(ScanMergeEngine.isSameScan(a, b))
    }

    @Test
    fun `различающиеся сканы не считаются повтором`() {
        val a = ScanFixtures.page2()
        val b = ScanFixtures.page2().dropLast(1)

        assertFalse(ScanMergeEngine.isSameScan(a, b))
        assertFalse(ScanMergeEngine.isSameScan(a, b + b.first().copy(rowId = 999)))
    }

    @Test
    fun `запись без баннера в базе засчитывается скану с распознанным баннером`() {
        // Крутка сохранена, когда имя баннера ещё не распознавалось
        // (OCR не прочитал или баннера не было в данных API), при
        // повторном скане имя уже есть -- это та же запись, не новая.
        val scans = listOf(
            ScanMergeEngine.EngineScan(
                scanId = 1,
                rows = listOf(
                    EngineRowStub.row(rowId = 1, pageName = "xavier_energy_drink", time = ScanFixtures.BATCH_TIME, banner = "Rippling Echo")
                )
            )
        )
        val dbCounts = mapOf(
            ScanFixtures.key("xavier_energy_drink", "3", banner = "") to 1
        )
        val result = ScanMergeEngine.merge(scans, dbCounts)

        assertEquals(0, result.summary.newCount)
        assertEquals(1, result.summary.existingCount)
        assertTrue(result.verdicts.none { it.selected })
    }

    private object EngineRowStub {
        fun row(
            rowId: Long,
            pageName: String?,
            time: String?,
            banner: String? = ScanFixtures.BANNER,
            rarity: String = "3"
        ) = ScanMergeEngine.EngineRow(
            rowId = rowId,
            rarity = rarity,
            cardPageName = pageName,
            cardNameRaw = pageName ?: "???",
            banner = banner,
            timeRaw = time ?: "",
            timeCanonical = time
        )
    }
}
