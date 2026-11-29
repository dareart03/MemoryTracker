package com.example.memorytracker.data.repository

import com.example.memorytracker.data.local.entity.WishRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class WishGuaranteeTest {

    private fun record(id: Long, rarity: String) = WishRecordEntity(
        id = id,
        memoryPageName = "page_$id",
        rarity = rarity,
        pulledAt = "2026-11-23 10:00:00"
    )

    @Test
    fun `гарант считается от карты того же типа или выше`() {
        // хронология: 3,3,4,3,5,3,4,3,3,5
        val chronological = listOf(
            record(1, "3"), record(2, "3"), record(3, "4"), record(4, "3"), record(5, "5"),
            record(6, "3"), record(7, "4"), record(8, "3"), record(9, "3"), record(10, "5")
        )
        val g = computeGuarantees(chronological)

        // 3★ -- всегда 1: любая крутка является "3★ или выше"
        assertEquals(1, g[1])
        assertEquals(1, g[2])
        assertEquals(1, g[4])
        // 4★ (id=3): от начала истории -- 3 крутки
        assertEquals(3, g[3])
        // 5★ (id=5): от начала -- 5 круток
        assertEquals(5, g[5])
        // 4★ (id=7): через 2 после 5★ (5★ для него "тот же тип или выше")
        assertEquals(2, g[7])
        // 5★ (id=10): через 5 после прошлой 5★ -- 4★ его не сбрасывает
        assertEquals(5, g[10])
    }

    @Test
    fun `гарант копится на длинных сериях без карт нужной редкости`() {
        // 12 троек, потом 4★; затем ещё 70 троек и 5★
        val chronological = (1L..12L).map { record(it, "3") } +
            record(13, "4") +
            (14L..83L).map { record(it, "3") } +
            record(84, "5")
        val g = computeGuarantees(chronological)

        assertEquals(13, g[13])
        // 5★ одна на всю историю -- счёт от начала: 84-я крутка по счёту
        assertEquals(84, g[84])
    }
}
