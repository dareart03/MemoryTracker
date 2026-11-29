package com.example.memorytracker.data.ocr

import kotlin.math.abs

/**
 * Разбор блоков ML Kit в строки игровой истории круток.
 * Чистый JVM-код: работает с нейтральными [RawBlock] (без android.Rect),
 * весь алгоритм покрыт юнит-тестами на данных реального захвата.
 *
 * Опирается на устойчивые свойства распознавания, проверенные на
 * реальных кадрах:
 * - дата-время всегда читается точно -> якоря строк = блоки с датой;
 * - имя+время иногда склеены в один блок -> имя = остаток после вырезания даты;
 * - колонки стабильны по x: редкость слева, имя по центру, время справа;
 * - двухстрочные имена чаще одним блоком, но склейка по вертикали
 *   пересекающихся блоков тоже обрабатывается.
 */
object WishHistoryParser {

    /** Блок без Android-типов, чтобы парсер можно было тестировать на JVM. */
    data class RawBlock(
        val text: String,
        val left: Int,
        val top: Int,
        val width: Int,
        val height: Int
    ) {
        val centerX: Int get() = left + width / 2
        val centerY: Int get() = top + height / 2
        val bottom: Int get() = top + height
    }

    data class ParsedWishRow(
        val rarity: String?,        // "3"/"4"/"5" или null
        val nameRaw: String,
        val timeRaw: String,        // дата как распознана
        val timeCanonical: String?  // "yyyy-MM-dd HH:mm:ss" или null
    )

    data class ParsedWishHistory(
        val bannerName: String?,
        val pageNumber: Int?,
        val rows: List<ParsedWishRow>
    )

    private val DATE_IN_TEXT =
        Regex("""(\d{4}[-/.]\d{2}[-/.]\d{2}\s{1,3}\d{2}[:;.,]\d{2}[:;.,]\d{2})""")
    private val PAGE_NUMBER = Regex("""^\s*(\d{1,3})\s*$""")
    private val HEADER_WORDS = setOf("type", "name", "time")
    private val RARITY_PREFIX = Regex("""^[★✦*]?\s*([345])\b.*""")

    // Шапка таблицы: блок, целиком состоящий из слов-заголовков колонок.
    // ML Kit на разных устройствах то дробит её на "Type"/"Name"/"Time",
    // то склеивает в один блок "Type Name Time" -- принимаем оба варианта.
    private fun isHeaderText(text: String): Boolean {
        val words = text.trim().lowercase().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        return words.isNotEmpty() && words.all { it in HEADER_WORDS }
    }

    // Редкость, склеенная с именем в одном блоке: "3-Star Zayne: ..." --
    // на реальных кадрах OCR иногда не разделяет ячейку редкости и имя
    private val MERGED_RARITY_PREFIX = Regex("""^\s*[★✦*]?\s*([345])\s*[-–—.]?\s*[A-Za-z]{0,4}\s+""")

    // Строки таблицы выше этого порога по вертикали друг к другу
    // не относятся (шаг строк ~90px на реальных кадрах)
    private const val MAX_ROW_HALF_HEIGHT = 60
    private const val BANNER_DISTANCE_ABOVE_TABLE = 380

    private fun isRarityCell(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty() || t.length > 8) return false
        return RARITY_PREFIX.matches(t)
    }

    fun parse(blocks: List<RawBlock>): ParsedWishHistory {
        if (blocks.isEmpty()) return ParsedWishHistory(null, null, emptyList())

        // 1. Якоря строк -- блоки, в которых есть дата-время
        data class Anchor(
            val block: RawBlock,
            val timeRaw: String,
            val mergedName: String?,
            val mergedRarity: String?
        )
        val anchors = blocks.mapNotNull { b ->
            DATE_IN_TEXT.find(b.text)?.let { m ->
                var rest = b.text.removeRange(m.range).trim(' ', '·', '-', '^')
                var mergedRarity: String? = null
                MERGED_RARITY_PREFIX.find(rest)?.let { rm ->
                    mergedRarity = OcrParsers.normalizeRarity(rm.groupValues[1])
                    rest = rest.substring(rm.range.last + 1).trim()
                }
                Anchor(b, m.groupValues[1], rest.ifBlank { null }, mergedRarity)
            }
        }.sortedBy { it.block.centerY }
        if (anchors.isEmpty()) return ParsedWishHistory(null, null, emptyList())

        // 2. Колонки по x
        // Ячейка редкости -- короткая строка, начинающаяся с цифры редкости
        // ("3-Star", "4-5tar"). Нельзя искать цифру в любой строке: даты вида
        // "2026-06-17 08:58:48" содержат 5 и 3 -- на реальном захвате это
        // размывало колонку редкости датами и ломало зону имён.
        val rarityBlocks = blocks.filter { isRarityCell(it.text) }
        val rarityX = rarityBlocks.map { it.centerX }.average().takeIf { rarityBlocks.isNotEmpty() }
        // Позицию колонки времени считаем по ЧИСТЫМ датам: склеенные
        // блоки (имя+дата) имеют плавающий левый край и размывают границу
        val pureDateLefts = anchors
            .filter { it.block.text.trim() == it.timeRaw }
            .map { it.block.left }
        val dateX = (if (pureDateLefts.isNotEmpty()) pureDateLefts
        else anchors.map { it.block.left }).average()

        val nameZone = blocks.filter { b ->
            (rarityX == null || b.centerX > rarityX + 40) &&
                b.centerX < dateX - 10 &&
                DATE_IN_TEXT.find(b.text) == null &&
                !isHeaderText(b.text) &&
                OcrParsers.normalizeRarity(b.text) == null
        }

        // 3. Строки: редкость и имя цепляются к ближайшему якорю по y
        data class RowDraft(
            val y: Int,
            val rarity: String?,
            val nameRaw: String,
            val timeRaw: String,
            val timeCanonical: String?
        )
        val drafts = mutableListOf<RowDraft>()

        anchors.forEach { anchor ->
            val bandTop = anchor.block.top - 10
            val bandBottom = anchor.block.bottom + 10

            val rarity = rarityBlocks
                .filter { abs(it.centerY - anchor.block.centerY) <= MAX_ROW_HALF_HEIGHT }
                .minByOrNull { abs(it.centerY - anchor.block.centerY) }
                ?.let { OcrParsers.normalizeRarity(it.text) }
                ?: anchor.mergedRarity

            val name = anchor.mergedName
                ?: nameZone
                    .filter { it.bottom >= bandTop && it.top <= bandBottom }
                    .sortedBy { it.top }
                    .joinToString(" ") { it.text }
                    .ifBlank { null }
                ?: nameZone
                    .minByOrNull { abs(it.centerY - anchor.block.centerY) }
                    ?.takeIf { abs(it.centerY - anchor.block.centerY) <= MAX_ROW_HALF_HEIGHT }
                    ?.text
                ?: ""

            drafts += RowDraft(
                y = anchor.block.centerY,
                rarity = rarity,
                nameRaw = name,
                timeRaw = anchor.timeRaw,
                timeCanonical = OcrParsers.parseGameTime(anchor.timeRaw)
            )
        }

        // 4. Потерянные строки: ячеек редкости больше, чем строк с датами.
        // Время такой строки распозналось с ошибкой и не стало якорем --
        // без этого шага запись исчезала молча. Восстанавливаем по ячейке
        // редкости, время остаётся пустым -> статус TIME_INVALID в UI,
        // пользователь исправляет вручную через «Редактировать».
        val anchorYs = anchors.map { it.block.centerY }
        rarityBlocks
            .filter { rb -> anchorYs.none { abs(it - rb.centerY) <= MAX_ROW_HALF_HEIGHT } }
            .forEach { rb ->
                val name = nameZone
                    .filter { abs(it.centerY - rb.centerY) <= MAX_ROW_HALF_HEIGHT }
                    .minByOrNull { abs(it.centerY - rb.centerY) }
                    ?.text ?: ""
                drafts += RowDraft(
                    y = rb.centerY,
                    rarity = OcrParsers.normalizeRarity(rb.text),
                    nameRaw = name,
                    timeRaw = "",
                    timeCanonical = null
                )
            }

        val rows = drafts
            .sortedBy { it.y }
            .map { ParsedWishRow(it.rarity, it.nameRaw, it.timeRaw, it.timeCanonical) }

        // 4. Баннер: ближайший текстовый блок над таблицей. Ориентир --
        // шапка, но ML Kit то дробит её на слова, то склеивает с названием
        // баннера в один блок; если шапки нет, нижней границей служит
        // первая строка таблицы (строки якорятся по датам и не теряются).
        val headerTop = blocks
            .filter { isHeaderText(it.text) }
            .minOfOrNull { it.top }
        val tableTop = headerTop ?: (anchors.first().block.top - 10)
        val bannerName = blocks.filter {
            it.bottom < tableTop &&
                tableTop - it.centerY < BANNER_DISTANCE_ABOVE_TABLE &&
                DATE_IN_TEXT.find(it.text) == null &&
                OcrParsers.normalizeRarity(it.text) == null &&
                !isHeaderText(it.text) &&
                it.text.isNotBlank()
        }.maxByOrNull { it.centerY }?.text
            ?.trim(' ', '^')
            // Стрелка выпадающего списка рядом с именем баннера распознаётся
            // мусором: "^", "А" и т.п. -- отрезаем хвостовой одиночный символ
            ?.replace(Regex("""\s*[˄∧ΛА]$"""), "")
            ?.ifBlank { null }

        // 5. Номер страницы: число ниже последней строки (пагинатор)
        val lastRowBottom = anchors.maxOf { it.block.bottom }
        val pageNumber = blocks.filter {
            PAGE_NUMBER.matches(it.text.trim()) && it.top > lastRowBottom + 40
        }.maxByOrNull { it.top }
            ?.let { PAGE_NUMBER.find(it.text.trim())?.groupValues?.get(1)?.toIntOrNull() }

        return ParsedWishHistory(bannerName, pageNumber, rows)
    }
}
