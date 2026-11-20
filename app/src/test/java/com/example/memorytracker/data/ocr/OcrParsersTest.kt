package com.example.memorytracker.data.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrParsersTest {

    @Test
    fun `корректное время проходит как есть`() {
        assertEquals(
            "2026-05-27 09:19:03",
            OcrParsers.parseGameTime("2026-05-27 09:19:03")
        )
    }

    @Test
    fun `двойные пробелы и краевые не мешают`() {
        assertEquals(
            "2026-05-27 09:19:03",
            OcrParsers.parseGameTime("  2026-05-27   09:19:03  ")
        )
    }

    @Test
    fun `типичные OCR-путаницы исправляются`() {
        // O -> 0, S -> 5
        assertEquals(
            "2026-05-27 09:19:03",
            OcrParsers.parseGameTime("2O26-O5-27 09:19:O3")
        )
        // l -> 1
        assertEquals(
            "2026-05-27 16:18:04",
            OcrParsers.parseGameTime("2026-05-27 l6:l8:O4")
        )
    }

    @Test
    fun `мусорные разделители во времени исправляются`() {
        assertEquals(
            "2026-05-27 16:18:04",
            OcrParsers.parseGameTime("2026-05-27 16;18,04")
        )
    }

    @Test
    fun `невалидные даты отклоняются`() {
        assertNull(OcrParsers.parseGameTime("2026-13-40 25:61:61"))
        assertNull(OcrParsers.parseGameTime("2026-02-30 10:00:00"))
        assertNull(OcrParsers.parseGameTime(""))
        assertNull(OcrParsers.parseGameTime(null))
        assertNull(OcrParsers.parseGameTime("скриншот не тот"))
    }

    @Test
    fun `редкость из типовых строк`() {
        assertEquals("3", OcrParsers.normalizeRarity("3-Star"))
        assertEquals("4", OcrParsers.normalizeRarity("4-Star"))
        assertEquals("5", OcrParsers.normalizeRarity("5-Star"))
        assertEquals("5", OcrParsers.normalizeRarity("5 Star"))
        // S в "Star" прочиталась как 5 -- ведущая цифра всё равно 4
        assertEquals("4", OcrParsers.normalizeRarity("4-5tar"))
        assertEquals("3", OcrParsers.normalizeRarity("3star"))
    }

    @Test
    fun `маска подставляет разделители`() {
        var v = ""
        for (c in "20250808143000") {
            v = OcrParsers.maskDateTimeInput(v, v + c)
        }
        assertEquals("2025-08-08 14:30:00", v)
    }

    @Test
    fun `маска обрезает лишние цифры и игнорирует нецифровые символы`() {
        assertEquals(
            "2025-08-08 14:30:00",
            OcrParsers.maskDateTimeInput("", "2025-08-08 14:30:00777 abc")
        )
    }

    @Test
    fun `backspace по разделителю удаляет цифру перед ним`() {
        // было "2025-", пользователь стёр '-' -> остаётся "202"
        assertEquals("202", OcrParsers.maskDateTimeInput("2025-", "2025"))
    }

    @Test
    fun `редкость не извлекается из мусора`() {
        assertNull(OcrParsers.normalizeRarity("Star"))
        assertNull(OcrParsers.normalizeRarity(""))
        assertNull(OcrParsers.normalizeRarity(null))
        assertNull(OcrParsers.normalizeRarity("Zayne: No"))
    }
}
