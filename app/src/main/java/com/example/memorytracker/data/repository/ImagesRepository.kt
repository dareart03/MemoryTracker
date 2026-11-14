package com.example.memorytracker.data.repository

import android.content.Context
import com.example.memorytracker.data.local.ImagesPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * Скачивает архив с картинками карт (cards + portraits + events + icons) из
 * data API https://dareart03.github.io/lads-data/ и распаковывает его в
 * filesDir/icons/. Картинки не входят в APK -- пользователь решает сам,
 * загружать их или обходиться эмодзи персонажей (см.
 * MemoryRepository.getEmojiForCharacter и hasIconFile).
 *
 * Архив собирается и публикуется ежедневно пайплайном репозитория lads-data
 * (GitHub Actions), приложение только скачивает готовый images.zip.
 * Иконки ресурсов (папка icons/ в архиве) приложение дополнительно докачивает
 * по одной при запуске -- см. IconRepository.
 */
const val IMAGES_DOWNLOAD_URL = "https://dareart03.github.io/lads-data/images.zip"

// Примерный размер архива в МБ для показа в диалоге ДО начала скачивания
// (точный размер неизвестен заранее без отдельного запроса, поэтому это
// статичное число; сверяй с images_meta.json в репозитории lads-data)
const val IMAGES_APPROX_SIZE_MB = 25

sealed class DownloadProgress {
    data class Downloading(val bytesDownloaded: Long, val totalBytes: Long) : DownloadProgress()
    object Extracting : DownloadProgress()
    object Done : DownloadProgress()
    data class Error(val message: String) : DownloadProgress()
}

class ImagesRepository(
    private val context: Context,
    private val preferences: ImagesPreferences
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.MINUTES) // архив большой, обычный readTimeout слишком короткий
        .build()

    private fun iconsRootDir(): File = File(context.filesDir, "icons")
    private fun tempZipFile(): File = File(context.cacheDir, "images_download_tmp.zip")

    /**
     * Скачивает архив и распаковывает его, сообщая прогресс через Flow.
     * Использовать так: imagesRepository.downloadAndExtract().collect { progress -> ... }
     */
    fun downloadAndExtract(): Flow<DownloadProgress> = flow {
        val tempFile = tempZipFile()
        try {
            val request = Request.Builder()
                .url(IMAGES_DOWNLOAD_URL)
                .header("User-Agent", "MemoryTracker/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    emit(DownloadProgress.Error("Сервер ответил кодом ${response.code}"))
                    return@flow
                }

                val body = response.body ?: run {
                    emit(DownloadProgress.Error("Пустой ответ сервера"))
                    return@flow
                }

                val totalBytes = body.contentLength()
                var downloadedBytes = 0L

                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(8 * 1024)
                        var bytesRead: Int
                        while (true) {
                            bytesRead = input.read(buffer)
                            if (bytesRead == -1) break
                            output.write(buffer, 0, bytesRead)
                            downloadedBytes += bytesRead
                            emit(DownloadProgress.Downloading(downloadedBytes, totalBytes))
                        }
                    }
                }
            }

            emit(DownloadProgress.Extracting)
            extractZip(tempFile, iconsRootDir())

            preferences.setImagesDownloaded(true)
            emit(DownloadProgress.Done)
        } catch (e: IOException) {
            emit(DownloadProgress.Error(e.message ?: "Ошибка сети при скачивании"))
        } catch (e: Exception) {
            emit(DownloadProgress.Error(e.message ?: "Неизвестная ошибка при распаковке"))
        } finally {
            tempFile.delete()
        }
    }.flowOn(Dispatchers.IO)

    private fun extractZip(zipFile: File, targetDir: File) {
        targetDir.mkdirs()
        ZipInputStream(zipFile.inputStream()).use { zipStream ->
            var entry = zipStream.nextEntry
            while (entry != null) {
                val outFile = File(targetDir, entry.name)

                // защита от zip-slip (записи с ../../ в имени)
                if (!outFile.canonicalPath.startsWith(targetDir.canonicalPath + File.separator)) {
                    zipStream.closeEntry()
                    entry = zipStream.nextEntry
                    continue
                }

                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { output ->
                        zipStream.copyTo(output)
                    }
                }
                zipStream.closeEntry()
                entry = zipStream.nextEntry
            }
        }
    }

    /**
     * Удаляет все скачанные картинки и сбрасывает флаг. После этого
     * UI должен вернуться к показу эмодзи (hasIconFile() будет возвращать false).
     */
    suspend fun deleteImages() {
        val dir = iconsRootDir()
        if (dir.exists()) {
            dir.deleteRecursively()
        }
        preferences.setImagesDownloaded(false)
    }

    fun isImagesDirNonEmpty(): Boolean {
        val cardsDir = File(iconsRootDir(), "cards")
        return cardsDir.exists() && cardsDir.listFiles()?.isNotEmpty() == true
    }
}
