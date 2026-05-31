package com.example.memorytracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.rememberNavController
import com.example.memorytracker.ui.navigation.NavGraph
import com.example.memorytracker.ui.theme.MemoryTrackerTheme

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

                LaunchedEffect(Unit) {
                    AppModule.bannerRepository.loadFromAssets()
                    val mems = AppModule.memoryRepository.getAllFromDatabase()
                    if (mems.isEmpty()) {
                        val entities = AppModule.memoryRepository.loadFromAssets()
                        AppModule.memoryRepository.saveToDatabase(entities)
                    }
                }

                NavGraph(navController = navController)
            }
        }
    }
}