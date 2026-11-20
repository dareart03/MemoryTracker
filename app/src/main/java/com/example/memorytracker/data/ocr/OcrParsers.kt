package com.example.memorytracker.data.ocr

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/**
 * Парсеры сырых OCR-строк в канонические значения.
 * Чистый JVM-код -- покрыт юнит-тестами без Android.
 */
object OcrParsers {

    private val CANONICAL_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    // STRICT отклоняет 2026-02-30, месяц 13 и т.п.
    private val STRICT_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
            .withResolverStyle(ResolverStyle.STRICT)

    private val WHITESPACE = Regex("\\s+")
    private val DATE_SEPARATOR = Regex("[-/.,;]")
    private val TIME_SEPARATOR = Regex("[-/.,;]")

    /**
     * Время выпадения из игровой истории -> "yyyy-MM-dd HH:mm:ss" или null.
     *
     * Устойчив к типовым OCR-ошибкам: O/o/Q -> 0, S/s -> 5, B -> 8,
     * l/I/|/! -> 1, G -> 6, Z/z -> 2; в части времени любой разделитель
     * принимается за ':', в части даты -- за '-'. Возвращает null, если
     * после исправлений дата не валидна (строгий разбор).
     */
    fun parseGameTime(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace(WHITESPACE, " ")

        parseStrict(cleaned)?.let { return it }

        val fixed = ocrFix(cleaned)
        parseStrict(fixed)?.let { return it }

        // Разделители: дата и время могли быть прочитаны с мусором
        val splitAt = fixed.lastIndexOf(' ')
        if (splitAt > 0) {
            val datePart = fixed.substring(0, splitAt).replace(DATE_SEPARATOR, "-")
            val timePart = fixed.substring(splitAt + 1).replace(TIME_SEPARATOR, ":")
            parseStrict("$datePart $timePart")?.let { return it }
        }
        return null
    }

    /**
     * "3-Star", "5 Star", "4-5tar" (S прочитана как 5), "★4" -> "3"/"4"/"5".
     * Берёт первую цифру 3/4/5 в строке: у "3-5tar" ведущая 3 -- верная,
     * пятёрка внутри "Star" -- мусор OCR. null, если цифры редкости нет.
     */
    fun normalizeRarity(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return raw.firstOrNull { it in "345" }?.toString()
    }

    /**
     * Маска ручного ввода даты: из ввода берутся только цифры,
     * разделители подставляются автоматически:
     * 2025 -> 2025- -> ... -> 2025-08-08 14:30:00.
     *
     * [prev] -- предыдущее значение поля; нужно, чтобы backspace по
     * разделителю удалял цифру перед ним (как в телефонных масках),
     * а не оставлял разделитель на месте.
     */
    fun maskDateTimeInput(prev: String, raw: String): String {
        var digits = raw.filter { it.isDigit() }
        if (raw.length < prev.length &&
            prev.isNotEmpty() && !prev.last().isDigit() &&
            raw == prev.dropLast(1)
        ) {
            digits = digits.dropLast(1)
        }
        val sb = StringBuilder()
        digits.take(14).forEachIndexed { index, c ->
            sb.append(c)
            when (index) {
                3, 5 -> sb.append('-')
                7 -> sb.append(' ')
                9, 11 -> sb.append(':')
            }
        }
        return sb.toString()
    }

    private fun parseStrict(value: String): String? =
        runCatching { LocalDateTime.parse(value, STRICT_FORMAT) }
            .getOrNull()
            ?.format(CANONICAL_FORMAT)

    private fun ocrFix(s: String): String = s.map { ch ->
        when (ch) {
            'O', 'o', 'Q' -> '0'
            'S', 's' -> '5'
            'B' -> '8'
            'l', 'I', '|', '!' -> '1'
            'G' -> '6'
            'Z', 'z' -> '2'
            else -> ch
        }
    }.joinToString("")
}
