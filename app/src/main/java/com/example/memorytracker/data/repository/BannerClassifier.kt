package com.example.memorytracker.data.repository

import com.example.memorytracker.data.local.entity.BannerEntity
import com.example.memorytracker.data.local.entity.WishRecordEntity

/**
 * Определяет, к какому пулу (типу баннера) относится крутка, чтобы экран
 * счётчика мог разделять статистику по типам баннеров. Чистый JVM-код.
 *
 * Пулы совпадают с полем kind из API (limited/rerun/special/permanent),
 * плюс два захардкоженных названия: баннер новичка в данных API не
 * представлен вовсе, а стандартный баннер единственный в своём типе.
 *
 * Порядок определения:
 * 1. захардкоженные названия (Xspace Echo, Rippling Echo);
 * 2. название из OCR сопоставляется с баннерами из базы -- по имени,
 *    имени без "(2026)", wiki-странице и алиасам; если подходят несколько
 *    (оригинал и его реран), выбирается тот, что шёл в момент крутки --
 *    крутка не могла выпасть вне дат баннера;
 * 3. если название не прочиталось или не нашлось в базе -- единственный
 *    нестандартный баннер, шедший в момент крутки (стандартный исключаем:
 *    он идёт всегда и делает любую дату неоднозначной);
 * 4. (только classifyAll) выпавшая карта -- фича ровно одного пула среди
 *    шедших в момент крутки баннеров: фича-карта падает только на своём
 *    баннере, стандартные карты фичами не являются и не срабатывают;
 * 5. (только classifyAll) крутки с одной меткой времени -- один мультипул
 *    на одном баннере: переносим пул с распознанных строк на соседние
 *    (так чинятся десятки, разорванные границей страниц сканирования);
 * 6. иначе -- UNKNOWN: такие крутки попадают во вкладку "Прочее".
 */
object BannerClassifier {

    const val LIMITED = "limited"
    const val RERUN = "rerun"
    const val SPECIAL = "special"
    const val PERMANENT = "permanent"
    const val BEGINNER = "beginner"
    const val UNKNOWN = "unknown"

    /** Баннер новичка отсутствует в данных API -- имя фиксированное. */
    const val BEGINNER_BANNER_NAME = "Rippling Echo"

    private val HARDCODED_POOLS = mapOf(
        "xspace echo" to PERMANENT,
        "rippling echo" to BEGINNER
    )

    private val PARENS = Regex("""\([^)]*\)""")

    fun classifyAll(
        records: List<WishRecordEntity>,
        banners: List<BannerEntity>,
        cardNames: Map<String, String> = emptyMap()
    ): Map<Long, String> {
        val result = records
            .associate { it.id to classify(it.bannerName, it.pulledAt, banners) }
            .toMutableMap()

        // Шаг 4: фича-карта указывает на свой баннер
        for (record in records) {
            if (result[record.id] != UNKNOWN) continue
            val card = cardNames[record.memoryPageName]?.let { normalize(it) } ?: continue
            val pools = banners
                .filter { it.poolType != PERMANENT && covers(it, record.pulledAt) }
                .filter { banner -> card in featuredNames(banner) }
                .map { it.poolType.toPool() }
                .distinct()
            if (pools.size == 1) result[record.id] = pools[0]
        }

        // Шаг 5: одинаковая метка времени = один мультипул = один баннер
        for ((_, batch) in records.groupBy { it.pulledAt }) {
            val pools = batch.mapNotNull { result[it.id] }
                .filter { it != UNKNOWN }
                .distinct()
            if (pools.size == 1) {
                batch.forEach { if (result[it.id] == UNKNOWN) result[it.id] = pools[0] }
            }
        }
        return result
    }

    private fun featuredNames(banner: BannerEntity): List<String> =
        banner.featuredMemories.split(";;")
            .map { normalize(it) }
            .filter { it.isNotBlank() }

    fun classify(bannerName: String?, pulledAt: String, banners: List<BannerEntity>): String {
        val norm = normalize(bannerName ?: "")
        if (norm.isNotEmpty()) {
            HARDCODED_POOLS[norm]?.let { return it }

            val candidates = banners.mapNotNull { banner ->
                matchStrength(norm, banner).takeIf { it > 0 }?.let { Candidate(banner, it) }
            }
            if (candidates.isNotEmpty()) {
                val covering = candidates.filter { covers(it.banner, pulledAt) }
                return (covering.ifEmpty { candidates })
                    .sortedWith(
                        compareByDescending<Candidate> { it.strength }
                            .thenByDescending { it.banner.startDate }
                    )
                    .first().banner.poolType.toPool()
            }
        }

        val covering = banners.filter { it.poolType != PERMANENT && covers(it, pulledAt) }
        return if (covering.size == 1) covering[0].poolType.toPool() else UNKNOWN
    }

    private data class Candidate(val banner: BannerEntity, val strength: Int)

    // 3 -- точное совпадение названия, 2 -- вхождение одного в другое
    // (игра показывает "Yes, Cat Caretaker Rerun" без "(2026)" из базы),
    // 1 -- опечатки OCR (похожесть >= 0.85, как в CardNameMatcher), 0 -- нет.
    private fun matchStrength(norm: String, banner: BannerEntity): Int {
        val keys = nameKeys(banner)
        if (keys.any { it == norm }) return 3
        if (keys.any { it.length >= 4 && norm.length >= 4 && (it.contains(norm) || norm.contains(it)) }) return 2
        if (keys.any { similarity(norm, it) >= 0.85 }) return 1
        return 0
    }

    // Все игровые названия баннера: имя, имя без "(2026)", страница, алиасы.
    private fun nameKeys(banner: BannerEntity): List<String> = buildList {
        add(normalize(banner.name))
        add(normalize(banner.name.replace(PARENS, " ")))
        add(normalize(banner.page))
        banner.aliases.split(";;").forEach { add(normalize(it)) }
    }.filter { it.isNotBlank() }.distinct()

    private fun covers(banner: BannerEntity, pulledAt: String): Boolean =
        pulledAt.isNotBlank() &&
            banner.startDate.isNotBlank() &&
            pulledAt >= banner.startDate &&
            (banner.endDate.isBlank() || pulledAt <= banner.endDate)

    private fun String.toPool(): String = when (this) {
        LIMITED, RERUN, SPECIAL, PERMANENT -> this
        else -> UNKNOWN
    }

    private fun normalize(s: String): String =
        s.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    private fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val distance = levenshtein(a, b)
        return 1.0 - distance.toDouble() / maxOf(a.length, b.length)
    }

    private fun levenshtein(a: String, b: String): Int {
        val previous = IntArray(b.length + 1) { it }
        val current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                current[j] = minOf(
                    previous[j] + 1,
                    current[j - 1] + 1,
                    previous[j - 1] + (if (a[i - 1] == b[j - 1]) 0 else 1)
                )
            }
            System.arraycopy(current, 0, previous, 0, current.size)
        }
        return previous[b.length]
    }
}
