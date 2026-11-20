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

    companion object {
        /** Маршрут, на который нужно перейти при следующем открытии
         *  (сервис просит показать экран OCR после «Завершить OCR»). */
        var pendingRoute: String? = null
    }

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
                    //
                    // Порядок важен: сначала лёгкие данные для экранов
                    // (памяти, баннеры, достижения) -- экраны подхватят их
                    // через apiSyncVersion, даже если открылись раньше конца
                    // синхронизации. Иконки (~58 файлов) качаются в конце,
                    // они заметно дольше; без сети всё берётся из кэша,
                    // а если кэша ещё нет -- база остаётся пустой и экраны
                    // показывают подсказку про интернет.
                    runCatching { AppModule.bannerRepository.syncWithApi() }
                        .onSuccess { AppModule.apiSyncVersion.intValue++ }
                        .onFailure { println("SYNC: баннеры недоступны (${it.message})") }
                    runCatching { AppModule.memoryRepository.syncWithApi() }
                        .onSuccess { AppModule.apiSyncVersion.intValue++ }
                        .onFailure { println("SYNC: памяти недоступны (${it.message})") }
                    runCatching { AppModule.achievementRepository.syncWithApi() }
                        .onSuccess { AppModule.apiSyncVersion.intValue++ }
                        .onFailure { println("SYNC: достижения недоступны (${it.message})") }
                    runCatching { AppModule.eventRepository.syncWithApi() }
                        .onSuccess { AppModule.apiSyncVersion.intValue++ }
                        .onFailure { println("SYNC: ивенты недоступны (${it.message})") }
                    runCatching { AppModule.upgradeRepository.refreshCosts() }
                        .onFailure { println("SYNC: затраты на прокачку недоступны (${it.message})") }
                    runCatching { AppModule.iconRepository.syncIcons() }
                        .onSuccess { AppModule.apiSyncVersion.intValue++ }
                        .onFailure { println("SYNC: иконки недоступны (${it.message})") }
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