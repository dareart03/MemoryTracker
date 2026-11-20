@file:OptIn(ExperimentalMaterial3Api::class)
package com.example.memorytracker.ui.navigation

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.memorytracker.ui.screens.menu.MainScreen
import com.example.memorytracker.AppModule
import com.example.memorytracker.MainActivity
import com.example.memorytracker.ui.screens.collection.CollectionScreen
import com.example.memorytracker.ui.screens.detail.CardDetailScreen
import com.example.memorytracker.ui.screens.upgrade.UpgradeScreen
import com.example.memorytracker.ui.screens.wish.WishScreen
import com.example.memorytracker.ui.screens.achievements.AchievementsScreen
import com.example.memorytracker.ui.screens.settings.SettingsScreen
import com.example.memorytracker.ui.screens.ocr.OcrScreen
import kotlinx.coroutines.launch

@Composable
fun NavGraph(navController: NavHostController) {
    val scope = rememberCoroutineScope()

    // Сервис (например, «Завершить OCR») просит открыть конкретный экран
    LaunchedEffect(Unit) {
        MainActivity.pendingRoute?.let { route ->
            MainActivity.pendingRoute = null
            navController.navigate(route)
        }
    }

    NavHost(
        navController = navController,
        startDestination = "main"
    ) {
        composable("main") {
            MainScreen(
                onNavigate = { route -> navController.navigate(route) },
                onSettingsClick = { navController.navigate("settings") }
            )
        }

        composable("wish_history") {
            WishScreen(onBack = { navController.popBackStack() })
        }

        composable("ocr") {
            OcrScreen(onBack = { navController.popBackStack() })
        }

        composable("collection") {
            CollectionScreen(
                repository = AppModule.memoryRepository,
                onBack = { navController.popBackStack() },
                onCardClick = { pageName -> navController.navigate("card_detail/$pageName") }
            )
        }

        composable(
            "card_detail/{pageName}",
            arguments = listOf(navArgument("pageName") { type = NavType.StringType })
        ) { backStackEntry ->
            val pageName = backStackEntry.arguments?.getString("pageName") ?: ""
            CardDetailScreen(
                pageName = pageName,
                memoryRepository = AppModule.memoryRepository,
                bannerRepository = AppModule.bannerRepository,
                eventRepository = AppModule.eventRepository,
                onBack = { navController.popBackStack() }
            )
        }

        composable("upgrade") {
            UpgradeScreen(
                memoryRepository = AppModule.memoryRepository,
                upgradeRepository = AppModule.upgradeRepository,
                onBack = { navController.popBackStack() }
            )
        }

        composable("achievements") {
            AchievementsScreen(onBack = { navController.popBackStack() })
        }

        composable("settings") {
            val theme by AppModule.themePreferences.themeFlow.collectAsState(initial = "system")
            val currentThemeName = when (theme) {
                "light" -> "Светлая"
                "dark" -> "Тёмная"
                else -> "Системная"
            }
            SettingsScreen(
                currentTheme = currentThemeName,
                onBack = { navController.popBackStack() },
                onThemeChanged = { themeCode ->
                    scope.launch {
                        AppModule.themePreferences.setTheme(themeCode)
                    }
                }
            )
        }
    }
}