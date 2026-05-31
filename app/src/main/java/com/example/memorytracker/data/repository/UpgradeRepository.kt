package com.example.memorytracker.data.repository

import android.content.Context
import com.example.memorytracker.data.local.dao.UpgradePlanDao
import com.example.memorytracker.data.local.entity.UpgradePlanEntity
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class UpgradeRepository(
    private val dao: UpgradePlanDao,
    private val context: Context
) {
    suspend fun addPlan(plan: UpgradePlanEntity): Long = dao.insert(plan)
    suspend fun updatePlan(planId: Long, from: Int, to: Int) = dao.updatePlan(planId, from, to)

    suspend fun removePlan(plan: UpgradePlanEntity) = dao.delete(plan)

    suspend fun getAllPlans(): List<UpgradePlanEntity> = dao.getAll()
    suspend fun deleteAll() = dao.deleteAll()

    fun getUpgradeCosts(): Map<String, List<AscensionCost>> {
        val json = context.assets.open("upgrade_costs.json").bufferedReader().readText()
        val type = object : TypeToken<Map<String, List<AscensionCost>>>() {}.type
        return Gson().fromJson(json, type)
    }

    fun calculateCosts(
        rarity: String,
        fromLevel: Int,
        toLevel: Int
    ): List<AscensionCost> {
        val allCosts = getUpgradeCosts()[rarity] ?: emptyList()
        return allCosts.filter { it.from >= fromLevel && it.to <= toLevel }
    }
}

data class AscensionCost(
    val from: Int,
    val to: Int,
    val n: Int = 0,
    val r: Int = 0,
    val sr: Int = 0,
    val gold: Int = 0,
    val nShard: Int = 0,
    val rShard: Int = 0,
    val srShard: Int = 0
)