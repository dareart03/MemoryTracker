package com.example.memorytracker.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

val Context.achievementDataStore by preferencesDataStore(name = "achievements")

/**
 * Разовые состояния экрана "Достижения": показана ли пользователю
 * инструкция при первом заходе (по аналогии с CollectionPreferences
 * для экрана коллекции).
 */
class AchievementPreferences(private val context: Context) {

    companion object {
        val INFO_SHOWN_KEY = booleanPreferencesKey("achievements_info_shown")
    }

    suspend fun isInfoShown(): Boolean =
        context.achievementDataStore.data.first()[INFO_SHOWN_KEY] ?: false

    suspend fun setInfoShown() {
        context.achievementDataStore.edit { prefs ->
            prefs[INFO_SHOWN_KEY] = true
        }
    }
}
