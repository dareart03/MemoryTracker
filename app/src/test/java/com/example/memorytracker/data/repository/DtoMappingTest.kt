package com.example.memorytracker.data.repository

import com.example.memorytracker.data.remote.model.BannerDto
import com.example.memorytracker.data.remote.model.EventDto
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Gson создаёт DTO в обход kotlin-конструктора и НЕ применяет значения
 * по умолчанию: отсутствующее в JSON поле приезжает null независимо от
 * объявленного типа. Регрессия: aliases есть лишь у четверти баннеров,
 * и обращение к нему роняло маппинг с NPE уже после deleteAll --
 * синхронизация оставляла таблицу баннеров пустой при живом интернете.
 */
class DtoMappingTest {

    private fun parseBanners(json: String): List<BannerDto> =
        Gson().fromJson(json, object : TypeToken<List<BannerDto>>() {}.type)

    @Test
    fun `баннер без aliases и прочих необязательных полей маппится без падения`() {
        val dtos = parseBanners(
            """
            [{"page":"Rebooting Dreams","name":"Rebooting Dreams","kind":"limited",
              "startDate":"2026-11-06 05:00:00","endDate":"2026-11-24 04:59:00",
              "featuredMemories":["Xavier: Program Fallacy"]}]
            """.trimIndent()
        )
        val entity = dtos[0].toEntity()

        assertNotNull(entity)
        assertEquals("Rebooting Dreams", entity!!.name)
        assertEquals("limited", entity.poolType)
        assertEquals("", entity.aliases)
    }

    @Test
    fun `баннер только с именем маппится с пустыми полями`() {
        val dtos = parseBanners("""[{"name":"Xspace Echo"}]""")
        val entity = dtos[0].toEntity()

        assertNotNull(entity)
        assertEquals("", entity!!.poolType)
        assertEquals("", entity.startDate)
        assertEquals("", entity.featuredMemories)
        assertEquals("", entity.page)
    }

    @Test
    fun `баннер без имени пропускается`() {
        val dtos = parseBanners("""[{"page":"No Name","kind":"limited"}]""")
        assertNull(dtos[0].toEntity())
    }

    @Test
    fun `ивент без relatedMemories и series маппится без падения`() {
        val dtos = Gson().fromJson<List<EventDto>>(
            """[{"name":"10 Days With You","kind":"promo"}]""",
            object : TypeToken<List<EventDto>>() {}.type
        )
        val entity = dtos[0].toEntity()

        assertNotNull(entity)
        assertEquals("", entity!!.relatedMemories)
        assertEquals("", entity.series)
    }
}
