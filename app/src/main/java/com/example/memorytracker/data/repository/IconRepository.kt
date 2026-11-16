package com.example.memorytracker.data.repository

import android.content.Context
import com.example.memorytracker.data.remote.api.LadsDataSource
import java.io.File
import java.io.IOException

/**
 * Игровые иконки (звёзды редкости, слоты, стеллактрумы, кристаллы, валюты
 * и т.д.) больше не входят в APK -- они лежат в data API как WebP
 * (icons/<ключ>.webp, ключи -- в data/icons.json) и докачиваются сюда
 * при запуске. Если файла ещё нет (не докачали/оффлайн с первого запуска),
 * UI показывает текстовый fallback, как и для картинок карт.
 *
 * Ключи манифеста: rarity_3/4/5, position_lunar/solar, stellactrum_<цвет>,
 * crystal_<n|r|sr>_<цвет>, gold, diamond, title, talent_atk/def/hp,
 * exp_bottle_<n|r|sr|ssr>, awakening_heart_sr/ssr, medal, bgm, chest,
 * decor_set, stardust, home_coin, lunar_emblem, empyrean_wish,
 * memory_pair_<1-4|link>, memory_rank_<0-3> и т.д.
 */
class IconRepository(
    private val context: Context,
    private val api: LadsDataSource
) {
    private fun iconsDir(): File = File(context.filesDir, "icons/icons")

    fun iconUrl(key: String): String = "file://${iconsDir()}/$key.webp"

    /** Докачивает недостающие иконки по манифесту. Без сети -- пропускает. */
    suspend fun syncIcons() {
        val manifest = api.fetchIconsManifest()
        val dir = iconsDir()
        dir.mkdirs()
        val missing = manifest.keys.filter { key -> !File(dir, "$key.webp").exists() }
        if (missing.isEmpty()) return

        var failed = 0
        missing.forEach { key ->
            try {
                api.downloadFile("icons/$key.webp", File(dir, "$key.webp"))
            } catch (e: IOException) {
                failed++
            }
        }
        println("ICONS: докачано ${missing.size - failed} из ${missing.size}")
    }
}
