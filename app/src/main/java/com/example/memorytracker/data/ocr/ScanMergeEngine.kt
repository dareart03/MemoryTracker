package com.example.memorytracker.data.ocr

import com.example.memorytracker.data.local.entity.ScanRowStatus

/**
 * Движок слияния результатов сканирования с уже сохранёнными крутками.
 * Чистый JVM-код -- вся ошибкоопасная логика дедупа покрыта юнит-тестами.
 *
 * Правила (согласованы на реальных скриншотах истории круток):
 * 1. Внутри одного скана одинаковые записи НЕ схлопываются: две одинаковые
 *    карты в одной десятке -- разные записи, даже с одним временем.
 * 2. Дедуп против базы -- по количеству (count-aware): группа ключу
 *    (баннер, карта, редкость, время); первые dbCount экземпляров считаем
 *    уже сохранёнными, экземпляры сверх этого -- новыми. Это корректно
 *    работает и с десятками, разорванными границей страниц. Если точного
 *    ключа нет, засчитывается запись с тем же ключом, но без баннера:
 *    крутка могла быть сохранена до того, как имя баннера научились
 *    распознавать.
 * 3. Повторный скан той же страницы отсекается до подсчёта: сканы с
 *    идентичным содержимым не добавляются в сессию дважды.
 */
object ScanMergeEngine {

    /** Сканированная строка в нормализованном виде (OCR уже отработал). */
    data class EngineRow(
        val rowId: Long,
        val rarity: String?,          // "3"/"4"/"5" или null
        val cardPageName: String?,    // канонический page_name или null
        val cardNameRaw: String,
        val banner: String?,          // null приравнивается к ""
        val timeRaw: String,          // сырое время OCR -- запасной признак
        val timeCanonical: String?,   // "yyyy-MM-dd HH:mm:ss" или null
    )

    data class EngineScan(
        val scanId: Long,
        val rows: List<EngineRow>
    )

    data class PullKey(
        val banner: String,
        val pageName: String,
        val rarity: String,
        val time: String
    )

    data class RowVerdict(
        val rowId: Long,
        val status: ScanRowStatus,
        val selected: Boolean
    )

    data class MergeSummary(
        val totalSightings: Int,
        val newCount: Int,
        val existingCount: Int,
        val unmatchedNameCount: Int,
        val invalidTimeCount: Int
    )

    data class MergeResult(
        val verdicts: List<RowVerdict>,
        val summary: MergeSummary
    )

    /**
     * [dbCounts] -- сколько записей с таким ключом уже в wish_record.
     * Порядок сканов и позиций внутри них задаёт нумерацию экземпляров.
     */
    fun merge(scans: List<EngineScan>, dbCounts: Map<PullKey, Int>): MergeResult {
        val verdicts = mutableListOf<RowVerdict>()
        var newCount = 0
        var existingCount = 0
        var unmatchedCount = 0
        var invalidTimeCount = 0

        val allRows = scans.flatMap { it.rows }

        allRows.groupBy { keyOf(it) }.forEach { (_, group) ->
            // groupBy сохраняет порядок обхода = порядок сканов и позиций,
            // поэтому индекс в группе -- это номер экземпляра.
            // Если точного ключа нет, ищем запись без баннера: крутка могла
            // быть сохранена, когда имя баннера ещё не распознавалось
            // (OCR не прочитал его или баннера не было в данных API),
            // а при повторном скане имя уже есть -- это та же запись,
            // а не новая.
            val key = keyOf(group.first())
            val dbCount = dbCounts[key] ?: dbCounts[key.copy(banner = "")] ?: 0

            group.forEachIndexed { index, row ->
                val status = when {
                    row.cardPageName == null -> ScanRowStatus.NAME_UNMATCHED
                    row.timeCanonical == null -> ScanRowStatus.TIME_INVALID
                    index < dbCount -> ScanRowStatus.EXISTING
                    else -> ScanRowStatus.NEW
                }
                when (status) {
                    ScanRowStatus.NEW -> newCount++
                    ScanRowStatus.EXISTING -> existingCount++
                    ScanRowStatus.NAME_UNMATCHED -> unmatchedCount++
                    ScanRowStatus.TIME_INVALID -> invalidTimeCount++
                    ScanRowStatus.PENDING -> Unit
                }
                verdicts += RowVerdict(row.rowId, status, selected = status == ScanRowStatus.NEW)
            }
        }

        return MergeResult(
            verdicts = verdicts,
            summary = MergeSummary(
                totalSightings = allRows.size,
                newCount = newCount,
                existingCount = existingCount,
                unmatchedNameCount = unmatchedCount,
                invalidTimeCount = invalidTimeCount
            )
        )
    }

    /**
     * Истинно, если два скана содержат идентичный упорядоченный список
     * строк -- так отсекается повторное нажатие кнопки на той же странице.
     * Сравнение по каноническим полям, сырьё -- запасной вариант.
     */
    fun isSameScan(a: List<EngineRow>, b: List<EngineRow>): Boolean {
        if (a.size != b.size) return false
        return a.zip(b).all { (ra, rb) -> fingerprint(ra) == fingerprint(rb) }
    }

    private fun fingerprint(row: EngineRow): Triple<String, String?, String> = Triple(
        row.cardPageName ?: row.cardNameRaw.lowercase().replace(Regex("\\s+"), " ").trim(),
        row.rarity,
        row.timeCanonical ?: row.timeRaw.lowercase().trim()
    )

    private fun keyOf(row: EngineRow): PullKey = PullKey(
        banner = row.banner ?: "",
        pageName = row.cardPageName ?: "",
        rarity = row.rarity ?: "",
        time = row.timeCanonical ?: ""
    )
}
