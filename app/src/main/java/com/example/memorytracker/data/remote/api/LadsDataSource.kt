package com.example.memorytracker.data.remote.api

import android.content.Context
import com.example.memorytracker.data.remote.model.AchievementDto
import com.example.memorytracker.data.remote.model.BannerDto
import com.example.memorytracker.data.remote.model.EventDto
import com.example.memorytracker.data.remote.model.MemoryDto
import com.example.memorytracker.data.remote.model.UpgradeCostsRarityDto
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Источник игровых данных (памяти, баннеры, достижения) с data API
 * https://dareart03.github.io/lads-data/. Данные больше не входят в APK --
 * приложение качает их при запуске.
 *
 * Каждый успешный ответ сохраняется в filesDir/api_cache/; если при
 * запуске сети нет, берётся последний закэшированный ответ, чтобы
 * приложение работало оффлайн. Если закэшированного ответа ещё нет
 * (первый запуск без сети) -- бросается IOException, база остаётся
 * как есть.
 */
class LadsDataSource(context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()
    private val cacheDir = File(context.filesDir, "api_cache")

    suspend fun fetchMemories(): List<MemoryDto> =
        fetch("data/memories.json", "memories.json", object : TypeToken<List<MemoryDto>>() {}.type)

    suspend fun fetchBanners(): List<BannerDto> =
        fetch("data/banners.json", "banners.json", object : TypeToken<List<BannerDto>>() {}.type)

    suspend fun fetchEvents(): List<EventDto> =
        fetch("data/events.json", "events.json", object : TypeToken<List<EventDto>>() {}.type)

    suspend fun fetchAchievements(): List<AchievementDto> =
        fetch("data/achievements.json", "achievements.json", object : TypeToken<List<AchievementDto>>() {}.type)

    suspend fun fetchUpgradeCosts(): Map<String, UpgradeCostsRarityDto> =
        fetch("data/upgrade_costs.json", "upgrade_costs.json", object : TypeToken<Map<String, UpgradeCostsRarityDto>>() {}.type)

    suspend fun fetchIconsManifest(): Map<String, String> =
        fetch("data/icons.json", "icons.json", object : TypeToken<Map<String, String>>() {}.type)

    /** Скачивает один файл с API (напр. "icons/diamond.webp") на диск. */
    suspend fun downloadFile(relativePath: String, target: File) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$BASE_URL/$relativePath")
            .header("User-Agent", "MemoryTracker/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Сервер ответил кодом ${response.code}")
            target.parentFile?.mkdirs()
            response.body?.byteStream()?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IOException("Пустой ответ сервера")
        }
    }

    /** Реальный размер images.zip в байтах (для честного текста в диалоге
     * загрузки); null -- если не удалось узнать. */
    suspend fun fetchImagesZipSizeBytes(): Long? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("$BASE_URL/images.zip")
                .head()
                .header("User-Agent", "MemoryTracker/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    response.body?.contentLength()?.takeIf { it > 0 }
                } else null
            }
        } catch (e: IOException) {
            null
        }
    }

    private suspend fun <T> fetch(path: String, cacheName: String, type: java.lang.reflect.Type): T =
        withContext(Dispatchers.IO) {
            val body = try {
                val request = Request.Builder()
                    .url("$BASE_URL/$path")
                    .header("User-Agent", "MemoryTracker/1.0")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("Сервер ответил кодом ${response.code}")
                    response.body?.string() ?: throw IOException("Пустой ответ сервера")
                }.also { json ->
                    cacheDir.mkdirs()
                    File(cacheDir, cacheName).writeText(json)
                }
            } catch (e: IOException) {
                val cached = File(cacheDir, cacheName)
                if (cached.exists()) {
                    println("API: сети нет, берём кэш $cacheName")
                    cached.readText()
                } else {
                    throw e
                }
            }
            @Suppress("UNCHECKED_CAST")
            gson.fromJson<T>(body, type) ?: throw IOException("Не удалось разобрать $path")
        }

    companion object {
        const val BASE_URL = "https://dareart03.github.io/lads-data"
    }
}
