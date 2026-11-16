package com.example.memorytracker.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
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

        val BOTTLE_N_KEY = longPreferencesKey("bottle_n")
        val BOTTLE_R_KEY = longPreferencesKey("bottle_r")
        val BOTTLE_SR_KEY = longPreferencesKey("bottle_sr")
        val BOTTLE_SSR_KEY = longPreferencesKey("bottle_ssr")

        val UPGRADE_INFO_SHOWN_KEY = booleanPreferencesKey("upgrade_info_shown")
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

    suspend fun loadBottles(): BottlesOwnedData {
        val prefs = context.upgradeDataStore.data.first()
        return BottlesOwnedData(
            n = prefs[BOTTLE_N_KEY] ?: 0,
            r = prefs[BOTTLE_R_KEY] ?: 0,
            sr = prefs[BOTTLE_SR_KEY] ?: 0,
            ssr = prefs[BOTTLE_SSR_KEY] ?: 0
        )
    }

    suspend fun setBottles(bottles: BottlesOwnedData) {
        context.upgradeDataStore.edit { prefs ->
            prefs[BOTTLE_N_KEY] = bottles.n
            prefs[BOTTLE_R_KEY] = bottles.r
            prefs[BOTTLE_SR_KEY] = bottles.sr
            prefs[BOTTLE_SSR_KEY] = bottles.ssr
        }
    }

    suspend fun isUpgradeInfoShown(): Boolean =
        context.upgradeDataStore.data.first()[UPGRADE_INFO_SHOWN_KEY] ?: false

    suspend fun setUpgradeInfoShown() {
        context.upgradeDataStore.edit { prefs ->
            prefs[UPGRADE_INFO_SHOWN_KEY] = true
        }
    }
}

data class BottlesOwnedData(
    val n: Long = 0,
    val r: Long = 0,
    val sr: Long = 0,
    val ssr: Long = 0
)

data class CrystalOwnedData(
    val n: Long = 0,
    val r: Long = 0,
    val sr: Long = 0
)