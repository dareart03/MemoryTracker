package com.example.memorytracker.data.repository

import com.example.memorytracker.data.local.dao.UpgradePlanDao
import com.example.memorytracker.data.local.entity.UpgradePlanEntity
import com.example.memorytracker.data.remote.api.LadsDataSource
import com.example.memorytracker.data.remote.model.UpgradeCostDto

class UpgradeRepository(
    private val dao: UpgradePlanDao,
    private val api: LadsDataSource
) {
    // Таблица затрат из API, держится в памяти после первой загрузки
    // (MainActivity дёргает refreshCosts() при запуске, экран прокачки --
    // тоже, чтобы перечитать после появления сети)
    @Volatile
    private var costs: Map<String, List<AscensionCost>> = emptyMap()

    suspend fun addPlan(plan: UpgradePlanEntity): Long = dao.insert(plan)
    suspend fun updatePlan(planId: Long, from: Int, to: Int) = dao.updatePlan(planId, from, to)

    suspend fun removePlan(plan: UpgradePlanEntity) = dao.delete(plan)

    suspend fun getAllPlans(): List<UpgradePlanEntity> = dao.getAll()
    suspend fun deleteAll() = dao.deleteAll()

    suspend fun refreshCosts() {
        val fetched = api.fetchUpgradeCosts()
        costs = fetched.mapValues { (_, rows) ->
            rows.map { it.toAscensionCost() }
        }
    }

    fun getUpgradeCosts(): Map<String, List<AscensionCost>> = costs

    fun calculateCosts(
        rarity: String,
        fromLevel: Int,
        toLevel: Int
    ): List<AscensionCost> {
        val allCosts = costs[rarity] ?: emptyList()
        return allCosts.filter { it.from >= fromLevel && it.to <= toLevel }
    }
}

/**
 * Одна строка затрат. Интервалы приведены к 0-based рангам приложения
 * (ранг N = игровой уровень N+1): API даёт "from": 1 для первой десятки,
 * а план "с 0 до 80" должен включить все строки включая последнюю.
 * exp -- суммарный опыт за прохождение интервала, heart -- редкость
 * Awakening Heart, нужная для пробуждения на 80.
 */
data class AscensionCost(
    val from: Int,
    val to: Int,
    val exp: Long = 0,
    val n: Int = 0,
    val r: Int = 0,
    val sr: Int = 0,
    val gold: Int = 0,
    val heart: String? = null,
    val note: String? = null
)

fun UpgradeCostDto.toAscensionCost() = AscensionCost(
    from = from - 1,
    to = to,
    exp = exp.toLong(),
    n = n,
    r = r,
    sr = sr,
    gold = gold,
    heart = heart,
    note = note
)
