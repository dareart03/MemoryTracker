package com.example.memorytracker.data.ocr

import com.example.memorytracker.data.ocr.WishHistoryParser.RawBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Фикстура -- координаты и тексты с реального захвата с устройства
 * (баннер "Once Upon a Frame", страница 1, 15 строк). Проверяет парсер
 * на том, что реально выдаёт ML Kit: склеенные имя+время, отдельные
 * блоки, двухстрочное имя, мусор статус-бара.
 */
class WishHistoryParserTest {

    private fun b(text: String, l: Int, t: Int, w: Int, h: Int) = RawBlock(text, l, t, w, h)

    private fun captureBlocks(): List<RawBlock> = listOf(
        // мусор статус-бара (должен игнорироваться)
        b("t2 Black VolTB", 90, 38, 163, 67),
        b("YOTA VolTE", 274, 52, 126, 40),
        b("23:12", 60, 430, 162, 29),
        b("0l I 88t", 742, 48, 421, 46),
        // верх экрана игры
        b("i Preview", 382, 245, 160, 44),
        b("History", 711, 249, 135, 38),
        b("Only wishes in the past 180 days (server time) are", 119, 374, 859, 38),
        b("recorded.", 120, 430, 162, 29),
        b("The data has a 1-hour delay.", 119, 486, 476, 37),
        // баннер
        b("Once Upon a Frame ^", 450, 576, 428, 36),
        // шапка таблицы
        b("Type", 189, 696, 87, 35),
        b("Name", 496, 695, 102, 28),
        b("Time", 897, 694, 92, 29),
        // строка 1: имя склеено с датой
        b("Rafayel: Do Not Disturb 2026-06-17 08:58:48", 363, 796, 737, 38),
        b("3-Star", 188, 797, 93, 30),
        // строка 2
        b("Xavier: Warm Wishes", 378, 889, 344, 29),
        b("4-Star", 186, 892, 92, 25),
        b("2026-06-17 08:58:48", 787, 891, 314, 23),
        // строка 3
        b("Sylus: In Charge", 423, 981, 254, 38),
        b("3-Star", 188, 982, 91, 28),
        b("2026-06-17 08:58:48", 787, 984, 314, 23),
        // строка 4
        b("Xavier: Reflection", 409, 1074, 281, 29),
        b("3-Star", 188, 1078, 94, 24),
        b("2026-06-17 08:58:48", 787, 1076, 314, 23),
        // строка 5: имя склеено с датой
        b("Zayne: Playing Around 2026-06-17 08:58:48", 369, 1158, 729, 49),
        b("3-Star", 188, 1169, 92, 26),
        // строка 6
        b("Caleb: Perfect Apple", 387, 1254, 324, 43),
        b("3-Star", 188, 1259, 91, 29),
        b("2026-06-17 08:58:48", 787, 1262, 314, 23),
        // строка 7
        b("Zayne: Little World", 397, 1347, 302, 43),
        b("3-Star", 188, 1355, 94, 25),
        b("2026-06-17 08:58:48", 787, 1354, 313, 23),
        // строка 8: двухстрочное имя одним блоком
        b("Zayne: Injection Therapy", 421, 1418, 255, 88),
        b("3-Star", 188, 1444, 92, 26),
        b("2026-06-17 08:58:48", 787, 1446, 314, 24),
        // строка 9: имя склеено с датой
        b("Zayne: Gaze From Afar 2026-06-17 08:58:48", 367, 1537, 734, 38),
        b("3-Star", 188, 1544, 92, 25),
        // строка 10
        b("Xavier: Recall", 444, 1629, 213, 30),
        b("3-Star", 187, 1630, 92, 28),
        b("2026-06-17 08:58:48", 787, 1631, 314, 24),
        // строка 11
        b("Xavier: A Break", 428, 1718, 242, 35),
        b("3-Star", 188, 1726, 94, 25),
        b("2026-06-17 08:30:42", 787, 1724, 314, 24),
        // строка 12
        b("Sylus: Razor's Dance", 389, 1814, 319, 39),
        b("4-Star", 186, 1818, 97, 25),
        b("2026-06-17 08:30:42", 787, 1817, 313, 23),
        // строка 13
        b("Rafayel: Not Angry", 400, 1905, 299, 43),
        b("3-Star", 188, 1911, 93, 24),
        b("2026-06-17 08:30:42", 787, 1906, 311, 29),
        // строка 14
        b("Xavier: Blade", 447, 2000, 206, 29),
        b("3-Star", 188, 2000, 92, 26),
        b("2026-06-17 08:30:42", 787, 2002, 314, 24),
        // строка 15
        b("Xavier: Reflection", 409, 2093, 281, 29),
        b("3-Star", 188, 2093, 92, 25),
        b("2026-06-17 08:30:42", 787, 2095, 314, 23),
        // пагинатор
        b("1", 622, 2267, 12, 32)
    )

    @Test
    fun `реальный захват разбирается в 15 строк с баннером и страницей`() {
        val history = WishHistoryParser.parse(captureBlocks())

        assertEquals("Once Upon a Frame", history.bannerName)
        assertEquals(1, history.pageNumber)
        assertEquals(15, history.rows.size)
        assertEquals("2026-06-17 08:58:48", history.rows.first().timeCanonical)
    }

    @Test
    fun `склеенное с датой имя отделяется от времени`() {
        val history = WishHistoryParser.parse(captureBlocks())

        val first = history.rows[0]
        assertEquals("Rafayel: Do Not Disturb", first.nameRaw)
        assertEquals("3", first.rarity)
        assertEquals("2026-06-17 08:58:48", first.timeCanonical)

        val playing = history.rows[4]
        assertEquals("Zayne: Playing Around", playing.nameRaw)
    }

    @Test
    fun `отдельные блоки имени и времени соединяются по вертикали`() {
        val history = WishHistoryParser.parse(captureBlocks())

        val second = history.rows[1]
        assertEquals("Xavier: Warm Wishes", second.nameRaw)
        assertEquals("4", second.rarity)

        val tenth = history.rows[9]
        assertEquals("Xavier: Recall", tenth.nameRaw)
        assertEquals("3", tenth.rarity)
    }

    @Test
    fun `двухстрочное имя одним блоком сохраняется целиком`() {
        val history = WishHistoryParser.parse(captureBlocks())

        val injection = history.rows[7]
        assertEquals("Zayne: Injection Therapy", injection.nameRaw)
        assertEquals("3", injection.rarity)
        assertEquals("2026-06-17 08:58:48", injection.timeCanonical)
    }

    @Test
    fun `второй батч со своим временем`() {
        val history = WishHistoryParser.parse(captureBlocks())

        assertEquals("2026-06-17 08:30:42", history.rows[10].timeCanonical)
        assertEquals("Xavier: A Break", history.rows[10].nameRaw)
        assertEquals("4", history.rows[11].rarity)
        assertEquals("Sylus: Razor's Dance", history.rows[11].nameRaw)
    }

    @Test
    fun `стрелка выпадающего списка не попадает в имя баннера`() {
        val withCaret = captureBlocks().map {
            if (it.text == "Once Upon a Frame ^") it.copy(text = "Once Upon a Frame А") else it
        }
        assertEquals("Once Upon a Frame", WishHistoryParser.parse(withCaret).bannerName)
        // без артефакта имя не трогается
        assertEquals("Once Upon a Frame", WishHistoryParser.parse(captureBlocks()).bannerName)
    }

    @Test
    fun `редкость склеена с именем и датой в одном блоке`() {
        val blocks = listOf(
            b("Type", 189, 696, 87, 35),
            b("Name", 496, 695, 102, 28),
            b("Time", 897, 694, 92, 29),
            // отдельной ячейки "3-Star" в этой строке нет -- OCR склеил всё
            b("3-Star Zayne: Gaze From Afar 2026-06-08 06:30:48", 186, 1537, 915, 38),
            b("3-Star", 188, 1630, 92, 28),
            b("Xavier: Recall", 444, 1629, 213, 30),
            b("2026-06-08 06:30:48", 787, 1631, 314, 24)
        )
        val history = WishHistoryParser.parse(blocks)

        assertEquals(2, history.rows.size)
        assertEquals("3", history.rows[0].rarity)
        assertEquals("Zayne: Gaze From Afar", history.rows[0].nameRaw)
        assertEquals("2026-06-08 06:30:48", history.rows[0].timeCanonical)
        assertEquals("3", history.rows[1].rarity)
        assertEquals("Xavier: Recall", history.rows[1].nameRaw)
    }

    @Test
    fun `строка с нераспознанным временем не теряется молча`() {
        // 15 ячеек редкости, но у одной строки время прочиталось с ошибкой
        // ("1I" вместо "17") -- regex даты его не ловит, якорь не создаётся
        val withBrokenTime = captureBlocks().map {
            if (it.text == "2026-06-17 08:30:42" && it.top == 1724) {
                it.copy(text = "2026-06-1I 08:30:42")
            } else it
        }
        val history = WishHistoryParser.parse(withBrokenTime)

        assertEquals(15, history.rows.size)
        val broken = history.rows[10]
        assertEquals("Xavier: A Break", broken.nameRaw)
        assertEquals("3", broken.rarity)
        assertEquals(null, broken.timeCanonical)
        // остальные строки не пострадали
        assertEquals("2026-06-17 08:30:42", history.rows[11].timeCanonical)
        assertEquals("Sylus: Razor's Dance", history.rows[11].nameRaw)
    }

    @Test
    fun `пустой вход и отсутствие дат`() {
        assertEquals(0, WishHistoryParser.parse(emptyList()).rows.size)
        val noDates = WishHistoryParser.parse(
            listOf(b("Type", 189, 696, 87, 35), b("3-Star", 188, 797, 93, 30))
        )
        assertEquals(0, noDates.rows.size)
    }

    @Test
    fun `склеенная шапка Type Name Time одним блоком не мешает найти баннер`() {
        // На части устройств ML Kit отдаёт шапку таблицы одним блоком
        // вместо трёх -- баннер всё равно должен находиться над ней
        val merged = captureBlocks()
            .filter { it.text !in listOf("Type", "Name", "Time") } +
            b("Type Name Time", 189, 694, 800, 35)
        val history = WishHistoryParser.parse(merged)

        assertEquals("Once Upon a Frame", history.bannerName)
        assertEquals(15, history.rows.size)
    }

    @Test
    fun `без шапки таблицы баннер находится по первой строке`() {
        // ML Kit может не распознать шапку вовсе -- ориентиром становится
        // первая строка таблицы (строки якорятся по датам и не теряются)
        val noHeader = captureBlocks().filter { it.text !in listOf("Type", "Name", "Time") }
        val history = WishHistoryParser.parse(noHeader)

        assertEquals("Once Upon a Frame", history.bannerName)
        assertEquals(15, history.rows.size)
    }

    @Test
    fun `шапка склеена с названием баннера в один блок`() {
        // Худший случай: ML Kit слил баннер и шапку -- блок не считается
        // шапкой, но баннер извлекается из него же, а мэтчер по вхождению
        // отсечёт хвост из слов шапки
        val glued = captureBlocks()
            .filter { it.text !in listOf("Type", "Name", "Time", "Once Upon a Frame ^") } +
            b("Once Upon a Frame Type Name Time", 380, 576, 700, 36)
        val history = WishHistoryParser.parse(glued)

        assertEquals("Once Upon a Frame Type Name Time", history.bannerName)
        assertEquals(15, history.rows.size)
    }

    @Test
    fun `номер страницы без пагинатора отсутствует`() {
        val history = WishHistoryParser.parse(captureBlocks().filter { it.text != "1" })
        assertNull(history.pageNumber)
        assertEquals(15, history.rows.size)
    }
}
