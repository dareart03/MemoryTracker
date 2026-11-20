package com.example.memorytracker.data.ocr

import com.example.memorytracker.data.ocr.ScanMergeEngine.EngineRow

/**
 * Эталонные данные с реальных скриншотов истории круток (баннер
 * "Kitten Included", страницы 1-2). Ручные крутки и одиночные крутки
 * опущены, оставлены кейсы, ради которых строился дедуп.
 */
object ScanFixtures {

    // Батч 2026-05-27 09:19:03: на стр.1 видны последние 2 строки,
    // на стр.2 -- первые 8. Вместе = ровно 10 (разорванная десятка).
    const val BATCH_TIME = "2026-05-27 09:19:03"
    const val BANNER = "Kitten Included"

    private var nextId = 1L
    private fun row(
        rarity: String,
        pageName: String,
        time: String = BATCH_TIME,
        banner: String? = BANNER
    ) = EngineRow(
        rowId = nextId++,
        rarity = rarity,
        cardPageName = pageName,
        cardNameRaw = pageName,
        banner = banner,
        timeRaw = time,
        timeCanonical = time
    )

    /** Хвост стр.1: две нижние строки батча. id детерминированы,
     *  чтобы разные вызовы возвращали одинаковые наборы. */
    fun page1Tail(): List<EngineRow> {
        nextId = 1
        return listOf(
            row("3", "xavier_energy_drink"),
            row("3", "xavier_combat_ready")
        )
    }

    /** Стр.2: 8 строк того же батча, включая легальную пару
     *  "Zayne: Doctor's Orders" -- две одинаковые карты с одним временем. */
    fun page2(): List<EngineRow> {
        nextId = 3
        return listOf(
            row("3", "caleb_literary_immersion"),
            row("3", "xavier_apple_of_my_eye"),
            row("3", "xavier_the_rain"),
            row("4", "xavier_moments_respite"),
            row("3", "zayne_doctors_orders"),
            row("3", "zayne_sweet_burden"),
            row("3", "zayne_doctors_orders"),
            row("3", "sylus_dry_ace")
        )
    }

    fun twoScans(): List<ScanMergeEngine.EngineScan> = listOf(
        ScanMergeEngine.EngineScan(scanId = 1, rows = page1Tail()),
        ScanMergeEngine.EngineScan(scanId = 2, rows = page2())
    )

    fun key(
        pageName: String,
        rarity: String,
        time: String = BATCH_TIME,
        banner: String = BANNER
    ) = ScanMergeEngine.PullKey(
        banner = banner,
        pageName = pageName,
        rarity = rarity,
        time = time
    )
}
