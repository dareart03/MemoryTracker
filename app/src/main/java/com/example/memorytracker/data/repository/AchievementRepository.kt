package com.example.memorytracker.data.repository

import com.example.memorytracker.data.local.dao.AchievementDao
import com.example.memorytracker.data.local.entity.AchievementEntity
import com.example.memorytracker.data.remote.api.LadsDataSource
import com.example.memorytracker.data.remote.model.AchievementDto
import com.google.gson.Gson

class AchievementRepository(
    private val dao: AchievementDao,
    private val api: LadsDataSource
) {
    private val gson = Gson()

    /**
     * Синхронизирует базу с данными API: игровые поля (название, описание,
     * категория, награды) обновляются, а пользовательский прогресс
     * (isCompleted) сохраняется. Без сети берётся последний закэшированный
     * ответ.
     */
    suspend fun syncWithApi() {
        val dtos = api.fetchAchievements()
        val existingById = dao.getAll().associateBy { it.id }

        val merged = dtos.map { dto ->
            val fresh = dto.toEntity(gson)
            val existing = existingById[dto.id]
            if (existing != null) fresh.copy(isCompleted = existing.isCompleted) else fresh
        }

        dao.insertAll(merged)
    }

    suspend fun getAll(): List<AchievementEntity> = dao.getAll()

    suspend fun updateCompleted(id: String, isCompleted: Boolean) {
        dao.updateCompleted(id, isCompleted)
    }
}

// API отдаёт категории на английском, в приложении они показываются
// на русском (как и раньше, когда перевод был зашит в локальный JSON).
fun AchievementDto.toEntity(gson: Gson) = AchievementEntity(
    id = id,
    title = title,
    description = description,
    category = ruCategory(category),
    hidden = hidden,
    reward = gson.toJson(rewards),
    prevTitle = null
)

private fun ruCategory(enCategory: String): String = when (enCategory) {
    "Progress" -> "Прогресс"
    "Training" -> "Тренировка"
    "Home" -> "Дом"
    "Spare Time" -> "Досуг"
    "Kitty Cards" -> "Китти-карты"
    "Plushies" -> "Плюшечки"
    else -> enCategory
}
