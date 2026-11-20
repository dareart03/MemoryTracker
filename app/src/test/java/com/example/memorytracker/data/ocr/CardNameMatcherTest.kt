package com.example.memorytracker.data.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardNameMatcherTest {

    private val cards = listOf(
        CardNameMatcher.Card("rafael_do_not_disturb", "Rafayel: Do Not Disturb"),
        CardNameMatcher.Card("xavier_warm_wishes", "Xavier: Warm Wishes"),
        CardNameMatcher.Card("sylus_in_charge", "Sylus: In Charge"),
        CardNameMatcher.Card("zayne_injection_therapy", "Zayne: Injection Therapy"),
        CardNameMatcher.Card("zayne_no", "Zayne: No"),
        CardNameMatcher.Card("zayne_no_way_home", "Zayne: No Way Home"),
        CardNameMatcher.Card("xavier_recall", "Xavier: Recall"),
        CardNameMatcher.Card("sylus_razors_dance", "Sylus: Razor's Dance"),
        CardNameMatcher.Card("rafayel_thinking", "Rafayel: Thinking"),
        CardNameMatcher.Card("xavier_bad_idea", "Xavier: Bad Idea")
    )

    @Test
    fun `точное совпадение`() {
        assertEquals(
            "rafael_do_not_disturb",
            CardNameMatcher.match("Rafayel: Do Not Disturb", cards)
        )
    }

    @Test
    fun `регистр и пунктуация не мешают`() {
        assertEquals(
            "sylus_razors_dance",
            CardNameMatcher.match("sylus: Razors Dance", cards)
        )
    }

    @Test
    fun `ложные срабатывания -- короткое имя не цепляет длинное`() {
        assertEquals("zayne_no", CardNameMatcher.match("Zayne: No", cards))
    }

    @Test
    fun `опечатка OCR в конце имени покрывается поиском по словам`() {
        assertEquals(
            "zayne_injection_therapy",
            CardNameMatcher.match("Zayne: Injection Therap", cards)
        )
    }

    @Test
    fun `часть слов без точного совпадения`() {
        assertEquals(
            "xavier_warm_wishes",
            CardNameMatcher.match("Xavier: Warm Wishes", cards)
        )
    }

    @Test
    fun `одиночная опечатка OCR в слове покрывается Левенштейном`() {
        // "Rafayel" прочиталось как "Rafayek"
        assertEquals(
            "rafayel_thinking",
            CardNameMatcher.match("Rafayek Thinking", cards)
        )
        // "Idea" прочиталось как "ldea" (L маленькая)
        assertEquals(
            "xavier_bad_idea",
            CardNameMatcher.match("Xavier: Bad ldea", cards)
        )
    }

    @Test
    fun `мусор не сматчится`() {
        assertNull(CardNameMatcher.match("Qwerty Asdfgh Zxcvbn", cards))
        assertNull(CardNameMatcher.match("", cards))
    }
}
