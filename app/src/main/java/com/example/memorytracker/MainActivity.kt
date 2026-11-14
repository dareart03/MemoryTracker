package com.example.memorytracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.navigation.compose.rememberNavController
import com.example.memorytracker.data.repository.DownloadProgress
import com.example.memorytracker.ui.navigation.NavGraph
import com.example.memorytracker.ui.screens.onboarding.ImagesOnboardingDialog
import com.example.memorytracker.ui.theme.MemoryTrackerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        AppModule.init(applicationContext)

        setContent {
            val theme by AppModule.themePreferences.themeFlow.collectAsState(initial = "system")
            val darkTheme = when (theme) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            MemoryTrackerTheme(darkTheme = darkTheme) {
                val navController = rememberNavController()
                val scope = rememberCoroutineScope()

                LaunchedEffect(Unit) {
                    // Синхронизация базы с data API при каждом запуске.
                    // Пользовательский прогресс (владение картами, ранги,
                    // выполненные достижения) в репозиториях сохраняется.
                    // Без сети берётся последний закэшированный ответ API;
                    // если кэша ещё нет (первый запуск оффлайн) -- остаются
                    // старые данные базы, приложение просто покажет пустые
                    // списки до первой удачной синхронизации.
                    // Иконки и таблица затрат на прокачку -- маленькие и
                    // нужны почти каждому экрану, поэтому первыми.
                    runCatching { AppModule.iconRepository.syncIcons() }
                        .onFailure { println("SYNC: иконки недоступны (${it.message})") }
                    runCatching { AppModule.upgradeRepository.refreshCosts() }
                        .onFailure { println("SYNC: затраты на прокачку недоступны (${it.message})") }

                    runCatching { AppModule.bannerRepository.syncWithApi() }
                        .onFailure { println("SYNC: баннеры недоступны (${it.message})") }
                    runCatching { AppModule.memoryRepository.syncWithApi() }
                        .onFailure { println("SYNC: памяти недоступны (${it.message})") }
                    runCatching { AppModule.achievementRepository.syncWithApi() }
                        .onFailure { println("SYNC: достижения недоступны (${it.message})") }
                }

                val firstLaunchHandled by AppModule.imagesPreferences.firstLaunchHandledFlow
                    .collectAsState(initial = true) // initial=true чтобы диалог не мигал, пока DataStore не прочитан
                var showOnboarding by remember { mutableStateOf(false) }
                var downloadProgress by remember { mutableStateOf<DownloadProgress?>(null) }

                LaunchedEffect(firstLaunchHandled) {
                    if (!firstLaunchHandled) {
                        showOnboarding = true
                    }
                }

                NavGraph(navController = navController)

                if (showOnboarding) {
                    ImagesOnboardingDialog(
                        downloadProgress = downloadProgress,
                        onDownloadClick = {
                            scope.launch {
                                AppModule.imagesRepository.downloadAndExtract().collect { progress ->
                                    downloadProgress = progress
                                }
                            }
                        },
                        onSkipClick = {
                            scope.launch {
                                AppModule.imagesPreferences.setFirstLaunchHandled(true)
                            }
                            showOnboarding = false
                            downloadProgress = null
                        },
                        onDismissAfterDone = {
                            scope.launch {
                                AppModule.imagesPreferences.setFirstLaunchHandled(true)
                            }
                            showOnboarding = false
                            downloadProgress = null
                        }
                    )
                }
            }
        }
    }
}