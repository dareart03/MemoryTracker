package com.example.memorytracker.ui.screens.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.memorytracker.data.repository.DownloadProgress
import com.example.memorytracker.data.repository.IMAGES_APPROX_SIZE_MB

/**
 * Диалог первого запуска: предлагает загрузить картинки карт (cards + portraits).
 * Если пользователь откажется, вместо картинок будут показываться эмодзи
 * персонажей (см. MemoryRepository.getEmojiForCharacter) -- это уже
 * встроено в существующие экраны через error/loading-фоллбеки Coil.
 *
 * Решение можно изменить позже в Настройках ("Загрузить картинки" /
 * "Удалить картинки"), поэтому отказ здесь не финальный.
 */
@Composable
fun ImagesOnboardingDialog(
    downloadProgress: DownloadProgress?,
    onDownloadClick: () -> Unit,
    onSkipClick: () -> Unit,
    onDismissAfterDone: () -> Unit
) {
    when (downloadProgress) {
        null -> {
            // Начальное состояние -- предлагаем выбор
            AlertDialog(
                onDismissRequest = { /* нельзя закрыть тапом снаружи -- нужен явный выбор */ },
                title = { Text("Загрузить картинки карт?") },
                text = {
                    Text(
                        "Картинки карт занимают примерно $IMAGES_APPROX_SIZE_MB МБ и не входят " +
                            "в установку приложения, чтобы её не раздувать.\n\n" +
                            "Если не загружать сейчас, вместо картинок карт будут показываться " +
                            "эмодзи персонажей. Загрузить картинки можно в любой момент позже " +
                            "в Настройках."
                    )
                },
                confirmButton = {
                    TextButton(onClick = onDownloadClick) { Text("Загрузить") }
                },
                dismissButton = {
                    TextButton(onClick = onSkipClick) { Text("Не сейчас") }
                }
            )
        }

        is DownloadProgress.Downloading -> {
            AlertDialog(
                onDismissRequest = { /* идёт загрузка, нельзя прервать тапом снаружи */ },
                title = { Text("Загружаю картинки...") },
                text = {
                    Column {
                        val progressFraction = if (downloadProgress.totalBytes > 0) {
                            downloadProgress.bytesDownloaded.toFloat() / downloadProgress.totalBytes.toFloat()
                        } else {
                            0f
                        }
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        val downloadedMb = downloadProgress.bytesDownloaded / (1024 * 1024)
                        val totalMb = downloadProgress.totalBytes / (1024 * 1024)
                        Text(
                            if (downloadProgress.totalBytes > 0) {
                                "$downloadedMb МБ из $totalMb МБ"
                            } else {
                                "$downloadedMb МБ"
                            }
                        )
                    }
                },
                confirmButton = {}
            )
        }

        is DownloadProgress.Extracting -> {
            AlertDialog(
                onDismissRequest = { },
                title = { Text("Распаковываю картинки...") },
                text = {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                },
                confirmButton = {}
            )
        }

        is DownloadProgress.Done -> {
            AlertDialog(
                onDismissRequest = onDismissAfterDone,
                title = { Text("Готово!") },
                text = { Text("Картинки карт успешно загружены.") },
                confirmButton = {
                    TextButton(onClick = onDismissAfterDone) { Text("ОК") }
                }
            )
        }

        is DownloadProgress.Error -> {
            AlertDialog(
                onDismissRequest = onSkipClick,
                title = { Text("Не удалось загрузить") },
                text = {
                    Text(
                        "Произошла ошибка: ${downloadProgress.message}\n\n" +
                            "Можно попробовать снова позже в Настройках. Сейчас будут " +
                            "показываться эмодзи персонажей."
                    )
                },
                confirmButton = {
                    TextButton(onClick = onDownloadClick) { Text("Повторить") }
                },
                dismissButton = {
                    TextButton(onClick = onSkipClick) { Text("Закрыть") }
                }
            )
        }
    }
}
