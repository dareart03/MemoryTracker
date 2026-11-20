package com.example.memorytracker.ui.screens.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

data class MenuItem(
    val title: String,
    val icon: ImageVector,
    val route: String,
    val enabled: Boolean = true
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onNavigate: (String) -> Unit,
    onSettingsClick: () -> Unit
) {
    val items = listOf(
        MenuItem("OCR", Icons.Default.Search, "ocr"),
        MenuItem("Счётчик желаний", Icons.Default.Settings, "wish_history"),
        MenuItem("Коллекция", Icons.Default.Settings, "collection"),
        MenuItem("Достижения", Icons.Default.Settings, "achievements"),
        MenuItem("Калькулятор", Icons.Default.Settings, "upgrade"),
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MemoryTracker") },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Default.Settings, contentDescription = "Настройки")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items.forEach { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = item.enabled) { onNavigate(item.route) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.enabled)
                            MaterialTheme.colorScheme.surfaceVariant
                        else
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(item.icon, contentDescription = null)
                            Column {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (!item.enabled) {
                                    Text(
                                        text = "В разработке",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (item.enabled) {
                            Text("›", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}