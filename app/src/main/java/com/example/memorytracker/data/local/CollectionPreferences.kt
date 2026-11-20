package com.example.memorytracker.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

val Context.collectionDataStore by preferencesDataStore(name = "collection")

/**
 * Разовые состояния экрана "Коллекция": показана ли пользователю
 * инструкция при первом заходе (по аналогии с UpgradePreferences
 * для экрана прокачки).
 */
class CollectionPreferences(private val context: Context) {

    companion object {
        val COLLECTION_INFO_SHOWN_KEY = booleanPreferencesKey("collection_info_shown")
    }

    suspend fun isInfoShown(): Boolean =
        context.collectionDataStore.data.first()[COLLECTION_INFO_SHOWN_KEY] ?: false

    suspend fun setInfoShown() {
        context.collectionDataStore.edit { prefs ->
            prefs[COLLECTION_INFO_SHOWN_KEY] = true
        }
    }
}
