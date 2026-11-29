package com.example.memorytracker.data.repository

import com.example.memorytracker.data.local.dao.MemoryDao
import com.example.memorytracker.data.local.dao.OcrScanDao
import com.example.memorytracker.data.local.dao.WishRecordDao
import com.example.memorytracker.data.local.dao.BannerDao
import com.example.memorytracker.data.local.entity.OcrScanEntity
import com.example.memorytracker.data.local.entity.OcrScanRowEntity
import com.example.memorytracker.data.local.entity.OcrScanSessionEntity
import com.example.memorytracker.data.local.entity.ScanRowStatus
import com.example.memorytracker.data.local.entity.SessionStatus
import com.example.memorytracker.data.local.entity.WishRecordEntity
import com.example.memorytracker.data.ocr.CardNameMatcher
import com.example.memorytracker.data.ocr.OcrParsers
import com.example.memorytracker.data.ocr.ScanMergeEngine
import com.example.memorytracker.data.ocr.WishHistoryParser
import org.json.JSONArray

/**
 * Сессия сканирования: нажатия кнопки в игре -> сканы -> строки -> сверка
 * с базой (ScanMergeEngine) -> экран проверки -> коммит в wish_record.
 */
class OcrScanRepository(
    private val ocrDao: OcrScanDao,
    private val wishDao: WishRecordDao,
    private val wishRepository: WishRepository,
    private val memoryDao: MemoryDao,
    private val bannerDao: BannerDao
) {

    /** Строка как её отдал OCR-пайплайн (сырьё + уже сматченные поля). */
    data class NewScanRow(
        val rarityRaw: String,
        val cardNameRaw: String,
        val cardPageName: String?,
        val bannerName: String?,
        val timeRaw: String,
        // До 2 имён сверху + до 2 снизу (канонические), для экрана проверки
        val contextNames: List<String>
    )

    sealed interface AddScanResult {
        data class Added(val scanId: Long, val summary: ScanMergeEngine.MergeSummary) : AddScanResult
        data object Duplicate : AddScanResult
    }

    data class CommitResult(val inserted: Int, val bannersBackfilled: Int = 0)

    suspend fun startSession(): Long = ocrDao.insertSession(
        OcrScanSessionEntity(
            createdAt = System.currentTimeMillis(),
            status = SessionStatus.IN_PROGRESS
        )
    )

    /** Открытая (незакоммиченная) сессия или новая -- чтобы сканы одного
     *  захода складывались вместе, пока пользователь не сохранил. */
    suspend fun ensureOpenSession(): Long =
        ocrDao.findOpenSession()?.id ?: startSession()

    suspend fun sessionRows(sessionId: Long): List<OcrScanRowEntity> =
        ocrDao.getRowsForSession(sessionId)

    /**
     * Складывает распознанную страницу истории в сессию: имена карточек
     * и баннер матчатся к каноническим значениям из базы, у каждой
     * строки запоминается контекст (2 имени сверху и снизу).
     */
    suspend fun addParsedScan(
        sessionId: Long,
        parsed: WishHistoryParser.ParsedWishHistory
    ): AddScanResult {
        val cards = memoryDao.getAll().map { CardNameMatcher.Card(it.pageName, it.name) }
        val matchedNames = parsed.rows.map { row ->
            if (row.nameRaw.isBlank()) null
            else CardNameMatcher.match(row.nameRaw, cards)
        }

        val canonicalBanner = parsed.bannerName?.let { raw ->
            val candidates = buildList {
                bannerDao.getAll().forEach { banner ->
                    add(CardNameMatcher.Card(banner.name, banner.name))
                    // В игре баннер может называться по wiki-странице или
                    // алиасу, а не по имени из API -- матчимся по всем
                    // вариантам, но сохраняем каноническое имя.
                    if (banner.page.isNotBlank()) {
                        add(CardNameMatcher.Card(banner.name, banner.page))
                    }
                    banner.aliases.split(";;")
                        .filter { it.isNotBlank() }
                        .forEach { add(CardNameMatcher.Card(banner.name, it)) }
                }
                // Баннера новичка нет в данных API -- без него его крутки
                // сохранялись бы вообще без имени баннера.
                add(
                    CardNameMatcher.Card(
                        BannerClassifier.BEGINNER_BANNER_NAME,
                        BannerClassifier.BEGINNER_BANNER_NAME
                    )
                )
            }
            CardNameMatcher.match(raw, candidates)
        }

        val contextPerRow = matchedNames.mapIndexed { index, pageName ->
            buildList {
                for (i in (index - 2)..(index + 2)) {
                    if (i == index || i !in matchedNames.indices) continue
                    add(matchedNames[i] ?: parsed.rows[i].nameRaw)
                }
            }
        }

        val rows = parsed.rows.mapIndexed { index, row ->
            NewScanRow(
                rarityRaw = row.rarity?.let { "$it-Star" } ?: "",
                cardNameRaw = row.nameRaw,
                cardPageName = matchedNames[index],
                bannerName = canonicalBanner,
                timeRaw = row.timeCanonical ?: row.timeRaw,
                contextNames = contextPerRow[index]
            )
        }

        return addScan(sessionId, parsed.pageNumber, rows)
    }

    /**
     * Добавляет один скан в сессию. Скан, идентичный по содержимому
     * уже добавленному (та же страница, повторное нажатие), отсекается
     * до вставки и не портит подсчёты.
     */
    suspend fun addScan(
        sessionId: Long,
        pageNumber: Int?,
        rows: List<NewScanRow>
    ): AddScanResult {
        val engineRows = rows.mapIndexed { index, row ->
            row.toEngineRow(rowId = -(index.toLong() + 1)) // id присвоит БД
        }

        val sessionScans = ocrDao.getScans(sessionId)
        for (scan in sessionScans) {
            val existing = ocrDao.getRowsForScan(scan.id).map { it.toEngineRow() }
            if (ScanMergeEngine.isSameScan(existing, engineRows)) {
                return AddScanResult.Duplicate
            }
        }

        val scanId = ocrDao.insertScan(
            OcrScanEntity(
                sessionId = sessionId,
                pageNumber = pageNumber,
                createdAt = System.currentTimeMillis()
            )
        )

        ocrDao.insertRows(
            rows.mapIndexed { index, row ->
                OcrScanRowEntity(
                    scanId = scanId,
                    position = index,
                    rarityRaw = row.rarityRaw,
                    rarity = OcrParsers.normalizeRarity(row.rarityRaw),
                    cardNameRaw = row.cardNameRaw,
                    cardPageName = row.cardPageName,
                    bannerName = row.bannerName,
                    timeRaw = row.timeRaw,
                    timeCanonical = OcrParsers.parseGameTime(row.timeRaw),
                    contextJson = JSONArray(row.contextNames).toString(),
                    status = ScanRowStatus.PENDING,
                    selected = false
                )
            }
        )

        return AddScanResult.Added(scanId, recompute(sessionId))
    }

    /** Пересчитывает статусы всех строк сессии против текущей базы. */
    suspend fun recompute(sessionId: Long): ScanMergeEngine.MergeSummary {
        val scans = ocrDao.getScans(sessionId).map { scan ->
            ScanMergeEngine.EngineScan(
                scanId = scan.id,
                rows = ocrDao.getRowsForScan(scan.id).map { it.toEngineRow() }
            )
        }
        val dbCounts = wishDao.getPullCounts().associate { group ->
            ScanMergeEngine.PullKey(
                banner = group.banner ?: "",
                pageName = group.page,
                rarity = group.rarity,
                time = group.time
            ) to group.count
        }

        val result = ScanMergeEngine.merge(scans, dbCounts)
        result.verdicts.forEach { verdict ->
            ocrDao.updateRowStatus(verdict.rowId, verdict.status, verdict.selected)
        }
        return result.summary
    }

    suspend fun setRowSelected(rowId: Long, selected: Boolean) =
        ocrDao.setRowSelected(rowId, selected)

    /** Пользователь вручную указал карточку для строки сканирования.
     *  Редкость подставляется из карточки -- без неё строка не коммитится. */
    suspend fun setRowCard(sessionId: Long, rowId: Long, pageName: String) {
        val rarity = memoryDao.getByPageName(pageName)?.rarity
        ocrDao.setRowCard(rowId, pageName, rarity)
        recompute(sessionId)
    }

    /** Ручное редактирование строки: редкость, карточка, дата. */
    suspend fun updateRow(
        sessionId: Long,
        rowId: Long,
        rarity: String?,
        cardPageName: String?,
        timeRaw: String,
        timeCanonical: String?
    ) {
        ocrDao.updateRow(rowId, rarity, cardPageName, timeRaw, timeCanonical)
        recompute(sessionId)
    }

    /**
     * Сохраняет выбранные новые строки в wish_record (через
     * WishRepository.addRecord, чтобы флаги "получена"/ранг остались
     * консистентными), затем пересчитывает статусы и закрывает сессию.
     * Строки EXISTING с распознанным баннером дозаписывают имя баннера
     * в сохранённые ранее записи без него (повторный скан чинит старые
     * данные, а не задваивает их).
     *
     * Вставка -- в хронологическом порядке (orderRowsForCommit): история
     * в игре идёт от новых к старым, а id записи autoincrement, поэтому
     * без сортировки крутки с одной меткой времени (мультипул) легли бы
     * в базу в перевёрнутом порядке.
     */
    suspend fun commitSession(sessionId: Long): CommitResult {
        recompute(sessionId)

        val sessionRows = ocrDao.getRowsForSession(sessionId)
        val toInsert = orderRowsForCommit(
            scans = ocrDao.getScans(sessionId),
            rows = sessionRows
                .filter { it.status == ScanRowStatus.NEW && it.selected }
                // двойная страховка: в базу только полностью валидные строки
                .filter { it.cardPageName != null && it.rarity != null && it.timeCanonical != null }
        )

        var inserted = 0
        for (row in toInsert) {
            wishRepository.addRecord(
                WishRecordEntity(
                    memoryPageName = row.cardPageName!!,
                    rarity = row.rarity!!,
                    bannerName = row.bannerName,
                    pulledAt = row.timeCanonical!!
                )
            )
            inserted++
        }

        var backfilled = 0
        sessionRows
            .filter { it.status == ScanRowStatus.EXISTING && !it.bannerName.isNullOrBlank() }
            .filter { it.cardPageName != null && it.rarity != null && it.timeCanonical != null }
            .forEach { row ->
                backfilled += wishDao.backfillBanner(
                    row.bannerName!!, row.cardPageName!!, row.rarity!!, row.timeCanonical!!
                )
            }

        recompute(sessionId)
        ocrDao.updateSessionStatus(sessionId, SessionStatus.COMMITTED)
        return CommitResult(inserted, backfilled)
    }

    suspend fun discardSession(sessionId: Long) {
        ocrDao.deleteSession(sessionId)
    }

    private fun NewScanRow.toEngineRow(rowId: Long) = ScanMergeEngine.EngineRow(
        rowId = rowId,
        rarity = OcrParsers.normalizeRarity(rarityRaw),
        cardPageName = cardPageName,
        cardNameRaw = cardNameRaw,
        banner = bannerName,
        timeRaw = timeRaw,
        timeCanonical = OcrParsers.parseGameTime(timeRaw)
    )

    private fun OcrScanRowEntity.toEngineRow() = ScanMergeEngine.EngineRow(
        rowId = id,
        rarity = rarity,
        cardPageName = cardPageName,
        cardNameRaw = cardNameRaw,
        banner = bannerName,
        timeRaw = timeRaw,
        timeCanonical = timeCanonical
    )

    companion object {
        /**
         * Порядок вставки строк сессии в wish_record -- от старых к новым.
         * В игровой истории первая строка страницы -- самая новая крутка,
         * а страницы с большим номером старше страниц с меньшим. Поэтому
         * раскладываем: страницы от старшего номера к младшему (без номера
         * -- после пронумерованных, между собой по id: позже отсканированная
         * обычно старше), строки внутри страницы снизу вверх. Поверх --
         * стабильная сортировка по времени: сводит страницы в общую
         * хронологию, а при равном времени (мультипул в одну секунду)
         * сохраняется разложенный порядок.
         */
        internal fun orderRowsForCommit(
            scans: List<OcrScanEntity>,
            rows: List<OcrScanRowEntity>
        ): List<OcrScanRowEntity> {
            val scanRank = HashMap<Long, Int>()
            scans.sortedWith(
                compareByDescending<OcrScanEntity> { it.pageNumber ?: Int.MIN_VALUE }
                    .thenByDescending { it.id }
            ).forEachIndexed { index, scan -> scanRank[scan.id] = index }

            return rows
                .sortedWith(
                    compareBy<OcrScanRowEntity> { scanRank[it.scanId] ?: Int.MAX_VALUE }
                        .thenByDescending { it.position }
                )
                .sortedBy { it.timeCanonical }
        }
    }
}
