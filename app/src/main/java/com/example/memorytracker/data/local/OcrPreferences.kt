package com.example.memorytracker.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import com.example.memorytracker.ocr.RegionFractions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Настройки OCR: область захвата (доли экрана) и поведение FAB. */
class OcrPreferences(private val context: Context) {

    companion object {
        private val REGION_CONFIGURED = booleanPreferencesKey("ocr_region_configured")
        private val REGION_LEFT = floatPreferencesKey("ocr_region_left")
        private val REGION_TOP = floatPreferencesKey("ocr_region_top")
        private val REGION_RIGHT = floatPreferencesKey("ocr_region_right")
        private val REGION_BOTTOM = floatPreferencesKey("ocr_region_bottom")
        private val SHOW_FAB = booleanPreferencesKey("ocr_show_fab")
        private val FAB_X = floatPreferencesKey("ocr_fab_x")
        private val FAB_Y = floatPreferencesKey("ocr_fab_y")

        private const val DEFAULT_FAB_X = 0.82f
        private const val DEFAULT_FAB_Y = 0.68f
    }

    /** null -- область ещё не настраивали (нужен туториал F2). */
    val regionFlow: Flow<RegionFractions?> = context.dataStore.data.map { p ->
        if (p[REGION_CONFIGURED] != true) null
        else RegionFractions(
            left = p[REGION_LEFT] ?: RegionFractions.DEFAULT.left,
            top = p[REGION_TOP] ?: RegionFractions.DEFAULT.top,
            right = p[REGION_RIGHT] ?: RegionFractions.DEFAULT.right,
            bottom = p[REGION_BOTTOM] ?: RegionFractions.DEFAULT.bottom
        ).normalized()
    }

    val showFabFlow: Flow<Boolean> = context.dataStore.data.map { p ->
        p[SHOW_FAB] ?: true
    }

    /** Позиция FAB как доли экрана. */
    val fabPositionFlow: Flow<Pair<Float, Float>> = context.dataStore.data.map { p ->
        (p[FAB_X] ?: DEFAULT_FAB_X) to (p[FAB_Y] ?: DEFAULT_FAB_Y)
    }

    suspend fun setRegion(region: RegionFractions) {
        val n = region.normalized()
        context.dataStore.edit { p ->
            p[REGION_LEFT] = n.left
            p[REGION_TOP] = n.top
            p[REGION_RIGHT] = n.right
            p[REGION_BOTTOM] = n.bottom
            p[REGION_CONFIGURED] = true
        }
    }

    suspend fun clearRegion() {
        context.dataStore.edit { p ->
            p[REGION_CONFIGURED] = false
        }
    }

    suspend fun setShowFab(show: Boolean) {
        context.dataStore.edit { p ->
            p[SHOW_FAB] = show
        }
    }

    suspend fun setFabPosition(xFraction: Float, yFraction: Float) {
        context.dataStore.edit { p ->
            p[FAB_X] = xFraction.coerceIn(0f, 1f)
            p[FAB_Y] = yFraction.coerceIn(0f, 1f)
        }
    }
}
