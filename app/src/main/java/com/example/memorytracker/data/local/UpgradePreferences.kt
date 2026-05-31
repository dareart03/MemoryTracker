package com.example.memorytracker.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.upgradeDataStore by preferencesDataStore(name = "upgrade_resources")

class UpgradePreferences(private val context: Context) {

    companion object {
        val GOLD_KEY = stringPreferencesKey("gold")

        fun crystalNKey(color: String) = longPreferencesKey("${color}_N")
        fun crystalRKey(color: String) = longPreferencesKey("${color}_R")
        fun crystalSRKey(color: String) = longPreferencesKey("${color}_SR")
        val colors = listOf("Ruby", "Amber", "Emerald", "Sapphire", "Violet", "Pearl")
    }

    val goldFlow: Flow<String> = context.upgradeDataStore.data.map { prefs ->
        prefs[GOLD_KEY] ?: ""
    }

    suspend fun setGold(value: String) {
        context.upgradeDataStore.edit { prefs ->
            prefs[GOLD_KEY] = value
        }
    }

    suspend fun setCrystal(color: String, type: String, value: Long) {
        context.upgradeDataStore.edit { prefs ->
            when (type) {
                "N" -> prefs[crystalNKey(color)] = value
                "R" -> prefs[crystalRKey(color)] = value
                "SR" -> prefs[crystalSRKey(color)] = value
            }
        }
    }

    suspend fun loadAllCrystals(): Map<String, CrystalOwnedData> {
        val prefs = context.upgradeDataStore.data.first()
        val result = mutableMapOf<String, CrystalOwnedData>()
        for (color in colors) {
            result[color] = CrystalOwnedData(
                n = prefs[crystalNKey(color)] ?: 0,
                r = prefs[crystalRKey(color)] ?: 0,
                sr = prefs[crystalSRKey(color)] ?: 0
            )
        }
        return result
    }
}

data class CrystalOwnedData(
    val n: Long = 0,
    val r: Long = 0,
    val sr: Long = 0
)