package com.example.memorytracker.data.repository

import com.example.memorytracker.data.local.entity.BannerEntity
import com.example.memorytracker.data.local.entity.WishRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class BannerClassifierTest {

    private fun banner(
        name: String,
        poolType: String,
        start: String,
        end: String,
        page: String = "",
        aliases: String = "",
        featured: String = ""
    ) = BannerEntity(
        name = name,
        poolType = poolType,
        startDate = start,
        endDate = end,
        featuredMemories = featured,
        page = page,
        aliases = aliases
    )

    private fun record(
        id: Long,
        bannerName: String?,
        pulledAt: String,
        page: String = "xavier_energy_drink",
        rarity: String = "3"
    ) = WishRecordEntity(
        id = id,
        memoryPageName = page,
        rarity = rarity,
        bannerName = bannerName,
        pulledAt = pulledAt
    )

    // Реальные баннеры из data API: пара "оригинал + реран" с общим
    // игровым названием и пара одновременных limited + rerun.
    private val banners = listOf(
        banner(
            name = "Xspace Echo", poolType = "permanent",
            start = "2024-01-18 09:00:00", end = "",
            page = "Xspace Echo", aliases = "XSpace Echo"
        ),
        banner(
            name = "Where Silverwings Rest", poolType = "limited",
            start = "2025-12-02 05:00:00", end = "2025-12-16 04:59:00",
            page = "Where Silverwings Rest"
        ),
        banner(
            name = "Where Silverwings Rest Rerun (2026)", poolType = "rerun",
            start = "2026-09-08 05:00:00", end = "2026-09-15 04:59:00",
            page = "Where Silverwings Rest"
        ),
        banner(
            name = "Heating Up Rerun (2026)", poolType = "rerun",
            start = "2026-04-06 05:00:00", end = "2026-04-13 04:59:00",
            page = "Heating Up", aliases = "Faint Sensation Rerun"
        ),
        banner(
            name = "Rebooting Dreams", poolType = "limited",
            start = "2026-11-06 05:00:00", end = "2026-11-24 04:59:00",
            page = "Rebooting Dreams",
            featured = "Xavier: Program Fallacy;;Zayne: Shattered Simulacrum;;" +
                "Rafayel: Synced Drowning;;Sylus: Paradox Vector;;Caleb: Oneiric Protocol"
        ),
        banner(
            name = "Radiant Brilliance Rerun (2026)", poolType = "rerun",
            start = "2026-11-17 05:00:00", end = "2026-11-24 04:59:00",
            page = "Radiant Brilliance",
            featured = "Sylus: Radiant Brilliance"
        ),
        banner(
            name = "Radiant Fantasia", poolType = "special",
            start = "2026-07-09 05:00:00", end = "2026-07-24 04:59:00",
            page = "Radiant Fantasia"
        )
    )

    @Test
    fun `стандартный баннер определяется по захардкоженному названию`() {
        assertEquals(
            BannerClassifier.PERMANENT,
            BannerClassifier.classify("Xspace Echo", "2026-11-13 10:00:00", banners)
        )
        // написание из алиаса вики
        assertEquals(
            BannerClassifier.PERMANENT,
            BannerClassifier.classify("XSpace Echo", "2024-01-20 10:00:00", emptyList())
        )
    }

    @Test
    fun `баннер новичка определяется по захардкоженному названию`() {
        // Rippling Echo нет в данных API -- без захардкоженного имени
        // его крутки улетели бы в date-fallback к ивентовым баннерам
        assertEquals(
            BannerClassifier.BEGINNER,
            BannerClassifier.classify("Rippling Echo", "2026-11-10 12:00:00", banners)
        )
    }

    @Test
    fun `ивентовый и специальный баннеры определяются по точному названию`() {
        assertEquals(
            BannerClassifier.LIMITED,
            BannerClassifier.classify("Rebooting Dreams", "2026-11-10 12:00:00", banners)
        )
        assertEquals(
            BannerClassifier.SPECIAL,
            BannerClassifier.classify("Radiant Fantasia", "2026-07-15 12:00:00", banners)
        )
    }

    @Test
    fun `реран без года в названии матчится по вхождению`() {
        // Игра показывает название без "(2026)" из данных API
        assertEquals(
            BannerClassifier.RERUN,
            BannerClassifier.classify(
                "Radiant Brilliance Rerun", "2026-11-20 12:00:00", banners
            )
        )
    }

    @Test
    fun `одно название у оригинала и рерана -- выбор по дате крутки`() {
        assertEquals(
            BannerClassifier.LIMITED,
            BannerClassifier.classify(
                "Where Silverwings Rest", "2025-12-10 12:00:00", banners
            )
        )
        assertEquals(
            BannerClassifier.RERUN,
            BannerClassifier.classify(
                "Where Silverwings Rest", "2026-09-10 12:00:00", banners
            )
        )
    }

    @Test
    fun `баннер узнаётся по wiki-странице и алиасу`() {
        // page "Heating Up" у рерана; оригинала "Heating Up" в базе нет
        assertEquals(
            BannerClassifier.RERUN,
            BannerClassifier.classify("Heating Up", "2026-04-10 12:00:00", banners)
        )
        assertEquals(
            BannerClassifier.RERUN,
            BannerClassifier.classify("Faint Sensation Rerun", "2026-04-10 12:00:00", banners)
        )
    }

    @Test
    fun `опечатка OCR в названии баннера прощается`() {
        assertEquals(
            BannerClassifier.LIMITED,
            BannerClassifier.classify("Rebooting Dreamz", "2026-11-10 12:00:00", banners)
        )
    }

    @Test
    fun `без названия баннера -- единственный баннер на дату крутки`() {
        // 10.11 идёт только "Rebooting Dreams" (стандартный не считаем:
        // он идёт всегда и делает любую дату неоднозначной)
        assertEquals(
            BannerClassifier.LIMITED,
            BannerClassifier.classify(null, "2026-11-10 12:00:00", banners)
        )
    }

    @Test
    fun `без названия баннера -- неизвестное название тоже идёт по датам`() {
        // Баннер ещё не завезли в API: имени в базе нет, но даты крутки
        // однозначно указывают на ивентовый баннер
        assertEquals(
            BannerClassifier.LIMITED,
            BannerClassifier.classify("Chronostorm Herald", "2026-11-10 12:00:00", banners)
        )
    }

    @Test
    fun `без названия и с несколькими баннерами на дату -- неопределён`() {
        // 20.11 идут одновременно limited и rerun -- по датам не различить
        assertEquals(
            BannerClassifier.UNKNOWN,
            BannerClassifier.classify(null, "2026-11-20 12:00:00", banners)
        )
    }

    @Test
    fun `без названия и без баннеров на дату -- неопределён`() {
        assertEquals(
            BannerClassifier.UNKNOWN,
            BannerClassifier.classify(null, "2020-01-01 00:00:00", banners)
        )
    }

    @Test
    fun `classifyAll раскладывает крутки по пулам`() {
        val records = listOf(
            record(id = 1, bannerName = "Xspace Echo", pulledAt = "2026-11-13 10:00:00"),
            record(id = 2, bannerName = "Rebooting Dreams", pulledAt = "2026-11-10 12:00:00"),
            record(id = 3, bannerName = "Rippling Echo", pulledAt = "2026-11-01 09:00:00")
        )
        val result = BannerClassifier.classifyAll(records, banners)

        assertEquals(BannerClassifier.PERMANENT, result[1])
        assertEquals(BannerClassifier.LIMITED, result[2])
        assertEquals(BannerClassifier.BEGINNER, result[3])
    }

    @Test
    fun `без названия баннера -- фича-карта указывает на свой пул`() {
        // 23.11 идут одновременно limited и rerun, по датам не различить,
        // но "Sylus: Radiant Brilliance" -- фича только рерана
        val records = listOf(
            record(
                id = 1, bannerName = null, pulledAt = "2026-11-23 10:00:00",
                page = "sylus_radiant_brilliance", rarity = "5"
            )
        )
        val cardNames = mapOf("sylus_radiant_brilliance" to "Sylus: Radiant Brilliance")

        val result = BannerClassifier.classifyAll(records, banners, cardNames)

        assertEquals(BannerClassifier.RERUN, result[1])
    }

    @Test
    fun `без названия баннера -- пул переносится на крутки того же мультипула`() {
        // Десять круток за один второй -- один мультипул на одном баннере:
        // фича-карта определяет пул всего батча, соседние 3★ едут с ней.
        // Крутка с другой меткой времени зацепок не имеет и остаётся в «Прочее».
        val records = listOf(
            record(
                id = 1, bannerName = null, pulledAt = "2026-11-23 10:00:00",
                page = "sylus_radiant_brilliance", rarity = "5"
            ),
            record(id = 2, bannerName = null, pulledAt = "2026-11-23 10:00:00"),
            record(id = 3, bannerName = null, pulledAt = "2026-11-23 12:00:00")
        )
        val cardNames = mapOf(
            "sylus_radiant_brilliance" to "Sylus: Radiant Brilliance",
            "xavier_energy_drink" to "Xavier: Energy Drink"
        )

        val result = BannerClassifier.classifyAll(records, banners, cardNames)

        assertEquals(BannerClassifier.RERUN, result[1])
        assertEquals(BannerClassifier.RERUN, result[2])
        assertEquals(BannerClassifier.UNKNOWN, result[3])
    }

    @Test
    fun `стандартная карта не считается фичей и пул не угадывает`() {
        // "Xavier: Energy Drink" есть в пулах как обычная 3★, но не фича --
        // ни по карте, ни по батчу (батч из одной крутки) пул не определить
        val records = listOf(
            record(id = 1, bannerName = null, pulledAt = "2026-11-23 10:00:00")
        )
        val cardNames = mapOf("xavier_energy_drink" to "Xavier: Energy Drink")

        val result = BannerClassifier.classifyAll(records, banners, cardNames)

        assertEquals(BannerClassifier.UNKNOWN, result[1])
    }
}
