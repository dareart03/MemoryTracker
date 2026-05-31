package com.example.memorytracker.ui.screens.wish

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WishScreen(onBack: () -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Ивентовый", "Рераны", "Станд.")

    var selectedRarities by remember { mutableStateOf(setOf("5", "4", "3")) }

    val bannerData = listOf(
        BannerStats(
            totalWishes = 7, pity5 = 70, pity4 = 10, avg5 = 3.5, avgPercent5 = 28.5,
            sampleHistory = listOf(
                HistoryEntry("5★", "Sylus: Rain...", "Rainlit Night", 4, 4, "05-14", Color(0xFFFFA500)),
                HistoryEntry("4★", "Zayne: Gentle...", "Rainlit Night", 2, 2, "05-12", Color(0xFF7B61FF)),
            )
        ),
        BannerStats(
            totalWishes = 3, pity5 = 55, pity4 = 2, avg5 = 4.0, avgPercent5 = 33.3,
            sampleHistory = listOf(
                HistoryEntry("5★", "Rafayel: Mist...", "Submerged Eclipse Rerun", 3, 3, "04-28", Color(0xFFFFA500)),
            )
        ),
        BannerStats(
            totalWishes = 12, pity5 = 30, pity4 = 8, avg5 = 2.8, avgPercent5 = 25.0,
            sampleHistory = listOf(
                HistoryEntry("5★", "Caleb: Vinesurge...", "XSpace Echo", 12, 12, "05-01", Color(0xFFFFA500)),
                HistoryEntry("4★", "Xavier: Floral...", "XSpace Echo", 5, 5, "04-25", Color(0xFF7B61FF)),
                HistoryEntry("3★", "Zayne: Work Plan", "XSpace Echo", 1, 1, "04-20", Color(0xFF3B82F6)),
            )
        ),
    )
    val currentBanner = bannerData[selectedTab]

    fun toggleRarity(rarity: String) {
        selectedRarities = if (rarity in selectedRarities) selectedRarities - rarity else selectedRarities + rarity
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Счётчик круток") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { /* TODO */ },
                containerColor = Color(0xFF7B61FF)
            ) {
                Icon(Icons.Default.Add, "Добавить", tint = Color.White)
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFF7B61FF),
                contentColor = Color.White
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, color = if (selectedTab == index) Color.White else Color.White.copy(alpha = 0.6f)) }
                    )
                }
            }

            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatCard("Всего сделано круток", "${currentBanner.totalWishes}")
                StatCard("Круток до следующей 5★", "${currentBanner.pity5}")
                StatCard("Круток до следующей 4★", "${currentBanner.pity4}")
                StatCard("Средняя крутка выпадения 5★\n(сумма гарантов / кол-во 5★)", "${currentBanner.avg5}")
                StatCard("Средний % 5★ от всех круток\n(кол-во 5★ / всего круток)", "${currentBanner.avgPercent5}%")
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedRarities.size == 3,
                    onClick = { selectedRarities = setOf("5", "4", "3") },
                    label = { Text("Все", color = if (selectedRarities.size == 3) Color.White else Color.Gray) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF6366F1))
                )
                FilterChip(
                    selected = "5" in selectedRarities,
                    onClick = { toggleRarity("5") },
                    label = { Text("5★", color = if ("5" in selectedRarities) Color.White else Color.Gray) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFFFA500))
                )
                FilterChip(
                    selected = "4" in selectedRarities,
                    onClick = { toggleRarity("4") },
                    label = { Text("4★", color = if ("4" in selectedRarities) Color.White else Color.Gray) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF7B61FF))
                )
                FilterChip(
                    selected = "3" in selectedRarities,
                    onClick = { toggleRarity("3") },
                    label = { Text("3★", color = if ("3" in selectedRarities) Color.White else Color.Gray) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF3B82F6))
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { /* TODO */ }) {
                    Icon(Icons.Default.Menu, "Меню", tint = Color(0xFF7B61FF))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("★", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(20.dp))
                Text("Карта", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(2f))
                Text("Баннер", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.5f))
                Text("Гарант", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(40.dp))
                Text("№", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(25.dp))
                Text("Время", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(40.dp))
            }

            HorizontalDivider()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(bannerData[selectedTab].sampleHistory.size) { index ->
                    val entry = bannerData[selectedTab].sampleHistory[index]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(entry.rarity, color = entry.color, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(20.dp))
                        Text(entry.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(2f), maxLines = 1)
                        Text(entry.banner, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.5f), maxLines = 1, fontSize = 11.sp)
                        Text("${entry.guarantee}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(40.dp))
                        Text("${entry.number}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(25.dp))
                        Text(entry.time, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(0.75f)
            )
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.25f)
            )
        }
    }
}

data class BannerStats(
    val totalWishes: Int,
    val pity5: Int,
    val pity4: Int,
    val avg5: Double,
    val avgPercent5: Double,
    val sampleHistory: List<HistoryEntry> = listOf(
        HistoryEntry("5★", "Sylus: Rain...", "Rainlit Night", 4, 4, "05-14", Color(0xFFFFA500)),
        HistoryEntry("4★", "Zayne: Gentle...", "XSpace Echo", 7, 7, "05-12", Color(0xFF7B61FF)),
        HistoryEntry("3★", "Xavier: Star...", "XSpace Echo", 1, 1, "05-10", Color(0xFF3B82F6)),
    )
)

data class HistoryEntry(
    val rarity: String,
    val name: String,
    val banner: String,
    val guarantee: Int,
    val number: Int,
    val time: String,
    val color: Color
)