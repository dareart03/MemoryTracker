package com.example.memorytracker.data.ocr

/**
 * Сопоставление распознанного имени карточки с каноническими именами
 * из базы. Чистый JVM-код.
 *
 * Три уровня, от строгого к мягкому:
 * 1. точное совпадение нормализованного имени;
 * 2. вхождение одного имени в другое (с защитой от ложных срабатываний
 *    через выбор самого короткого кандидата: "Zayne: No" не должно
 *    цеплять "Zayne: No Way Out");
 * 3. по словам: длинные токены (>=4 символов, чтобы отсечь "No", "22")
 *    ищутся в имени кандидата; нужно не меньше половины слов,
 *    минимум два -- это покрывает типовые опечатки OCR в конце имени.
 */
object CardNameMatcher {

    data class Card(
        val pageName: String,
        val name: String
    )

    fun match(rawName: String, cards: List<Card>): String? {
        val norm = normalize(rawName)
        if (norm.isBlank()) return null

        cards.firstOrNull { normalize(it.name) == norm }?.let { return it.pageName }

        val containing = cards.filter {
            val candidate = normalize(it.name)
            candidate.isNotEmpty() && (norm.contains(candidate) || candidate.contains(norm))
        }
        if (containing.isNotEmpty()) {
            return containing.minBy { it.name.length }.pageName
        }

        // Похожесть всей строки (расстояние Левенштейна) -- покрывает
        // одиночные опечатки OCR внутри слова: "Rafayel" -> "Rafayek",
        // "Idea" -> "ldea". Порог 0.85: короткие искажения проходят,
        // разные карты ("Xavier: Reflection" vs "Xavier: Recall") -- нет.
        var best: Card? = null
        var bestSimilarity = 0.0
        for (card in cards) {
            val s = similarity(norm, normalize(card.name))
            if (s > bestSimilarity) {
                bestSimilarity = s
                best = card
            }
        }
        if (best != null && bestSimilarity >= 0.85) return best.pageName

        // По словам: достаточно долгие токены (>=4 символов, чтобы отсечь
        // "No", "22") ищутся в имени кандидата; нужно не меньше половины
        // слов, минимум два -- это покрывает случаи, когда часть слов
        // имени вообще не распозналась.
        val words = norm.split(' ').filter { it.length >= 4 }.toSet()
        if (words.isEmpty()) return null

        var bestWordCard: Card? = null
        var bestHits = 0
        for (card in cards) {
            val candidate = normalize(card.name)
            val hits = words.count { it in candidate }
            if (hits > bestHits) {
                bestHits = hits
                bestWordCard = card
            }
        }
        return if (bestWordCard != null && bestHits >= 2 && bestHits * 2 >= words.size) {
            bestWordCard.pageName
        } else {
            null
        }
    }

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

    private fun normalize(s: String): String =
        s.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
}
