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
     */
    suspend fun syncWithApi() {
        val events = api.fetchEvents()
        dao.deleteAll()
        dao.insertAll(events.map { it.toEntity() })
    }

    suspend fun getAll(): List<EventEntity> = dao.getAll()
}

fun EventDto.toEntity() = EventEntity(
    name = name,
    kind = kind,
    startDate = startDate,
    endDate = endDate,
    relatedMemories = relatedMemories.joinToString(";;"),
    series = series
)
