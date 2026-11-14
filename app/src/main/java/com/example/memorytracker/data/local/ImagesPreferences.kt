package com.example.memorytracker.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Хранит состояние, связанное с загрузкой картинок карт (cards/portraits)
 * с сервера. Картинки не входят в APK -- вместо них по умолчанию
 * показываются эмодзи персонажей (см. MemoryRepository.getEmojiForCharacter).
 *
 * Использует тот же DataStore, что и ThemePreferences (Context.dataStore
 * объявлен там же), просто с другими ключами.
 */
class ImagesPreferences(private val context: Context) {

    companion object {
        val IMAGES_DOWNLOADED_KEY = booleanPreferencesKey("images_downloaded")
        val FIRST_LAUNCH_HANDLED_KEY = booleanPreferencesKey("first_launch_handled")
    }

    val imagesDownloadedFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[IMAGES_DOWNLOADED_KEY] ?: false
    }

    val firstLaunchHandledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[FIRST_LAUNCH_HANDLED_KEY] ?: false
    }

    suspend fun setImagesDownloaded(downloaded: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[IMAGES_DOWNLOADED_KEY] = downloaded
        }
    }

    suspend fun setFirstLaunchHandled(handled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[FIRST_LAUNCH_HANDLED_KEY] = handled
        }
    }
}
