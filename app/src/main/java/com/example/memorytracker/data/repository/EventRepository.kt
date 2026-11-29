package com.example.memorytracker.data.repository

import com.example.memorytracker.data.local.dao.EventDao
import com.example.memorytracker.data.local.entity.EventEntity
import com.example.memorytracker.data.remote.api.LadsDataSource
import com.example.memorytracker.data.remote.model.EventDto

class EventRepository(
    private val dao: EventDao,
    private val api: LadsDataSource
) {
    /**
     * Полностью перезаписывает таблицу ивентов данными из API
     * (пользовательского состояния у ивентов нет, поэтому merge
     * не нужен). Без сети берётся последний закэшированный ответ.
     * Пустой ответ (глюк сервера/кэша) таблицу не стирает.
     */
    suspend fun syncWithApi() {
        val events = api.fetchEvents()
        if (events.isEmpty()) {
            println("SYNC: API вернул пустой список ивентов, таблица оставлена как есть")
            return
        }
        dao.deleteAll()
        dao.insertAll(events.mapNotNull { it.toEntity() })
    }

    suspend fun getAll(): List<EventEntity> = dao.getAll()
}

// Поля DTO nullable (см. комментарий у BannerDto): коалесцим здесь.
// Ивент без имени (первичный ключ) пропускаем целиком.
fun EventDto.toEntity(): EventEntity? {
    val eventName = name?.takeIf { it.isNotBlank() } ?: return null
    return EventEntity(
        name = eventName,
        kind = kind.orEmpty(),
        startDate = startDate.orEmpty(),
        endDate = endDate.orEmpty(),
        relatedMemories = relatedMemories.orEmpty().joinToString(";;"),
        series = series.orEmpty()
    )
}
