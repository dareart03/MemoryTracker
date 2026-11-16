package com.example.memorytracker.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.repository.DownloadProgress
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    currentTheme: String = "Системная",
    onThemeChanged: (String) -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedTheme by remember(currentTheme) { mutableStateOf(currentTheme) }
    val themeOptions = listOf("Светлая", "Тёмная", "Системная")

    val scope = rememberCoroutineScope()
    val imagesDownloaded by AppModule.imagesPreferences.imagesDownloadedFlow
        .collectAsState(initial = false)
    var downloadProgress by remember { mutableStateOf<DownloadProgress?>(null) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    // реальный размер архива с API (показываем честное число, не закладку)
    var imagesSizeMb by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { imagesSizeMb = AppModule.fetchImagesSizeMb() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Тема",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(0.5f)
                    )
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded },
                        modifier = Modifier.weight(0.5f)
                    ) {
                        Row(
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedTheme,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Выбрать",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            themeOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        selectedTheme = option
                                        expanded = false
                                        val themeCode = when (option) {
                                            "Светлая" -> "light"
                                            "Тёмная" -> "dark"
                                            else -> "system"
                                        }
                                        onThemeChanged(themeCode)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Картинки карт", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (imagesDownloaded) {
                            "Картинки загружены"
                        } else {
                            imagesSizeMb?.let { "Картинки не загружены, показываются эмодзи (~$it МБ)" }
                                ?: "Картинки не загружены, показываются эмодзи"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    when (val progress = downloadProgress) {
                        null -> {
                            if (imagesDownloaded) {
                                OutlinedButton(
                                    onClick = { showDeleteConfirmation = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Удалить картинки")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            AppModule.imagesRepository.downloadAndExtract().collect {
                                                downloadProgress = it
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Загрузить картинки")
                                }
                            }
                        }

                        is DownloadProgress.Downloading -> {
                            val fraction = if (progress.totalBytes > 0) {
                                progress.bytesDownloaded.toFloat() / progress.totalBytes.toFloat()
                            } else 0f
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(4.dp))
                            val downloadedMb = progress.bytesDownloaded / (1024 * 1024)
                            val totalMb = progress.totalBytes / (1024 * 1024)
                            Text(
                                if (progress.totalBytes > 0) "$downloadedMb МБ из $totalMb МБ" else "$downloadedMb МБ",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        is DownloadProgress.Extracting -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(4.dp))
                            Text("Распаковываю...", style = MaterialTheme.typography.bodySmall)
                        }

                        is DownloadProgress.Done -> {
                            Text(
                                "Загрузка завершена",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LaunchedEffect(Unit) {
                                downloadProgress = null
                            }
                        }

                        is DownloadProgress.Error -> {
                            Text(
                                "Ошибка: ${progress.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        AppModule.imagesRepository.downloadAndExtract().collect {
                                            downloadProgress = it
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Повторить")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Удалить картинки?") },
            text = { Text("Все загруженные картинки карт будут удалены. Вместо них снова появятся эмодзи персонажей. Загрузить картинки можно будет в любой момент позже.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        AppModule.imagesRepository.deleteImages()
                    }
                    showDeleteConfirmation = false
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Отмена") }
            }
        )
    }
}