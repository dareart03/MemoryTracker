package com.example.memorytracker.ui.screens.wish

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.local.entity.WishRecordEntity
import java.util.Locale

private val RARITY_COLORS = mapOf(
    "5" to Color(0xFFFFA500),
    "4" to Color(0xFF7B61FF),
    "3" to Color(0xFF3B82F6)
)

/**
 * Счётчик желаний: реальные данные из wish_record. Порядок -- от новых
 * к старым (как в игре). "№" и "Гарант" считаются по хронологии
 * (по id записи): гарант -- сколько круток прошло с последней 4★/5★
 * включительно.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WishScreen(onBack: () -> Unit) {
    var records by remember { mutableStateOf<List<WishRecordEntity>>(emptyList()) }
    var cardNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(Unit) {
        records = AppModule.wishRepository.getAll()
        cardNames = AppModule.memoryRepository.getAllFromDatabase()
            .associate { it.pageName to it.name }
    }

    var selectedRarities by remember { mutableStateOf(setOf("5", "4", "3")) }

    val chronological = remember(records) { records.sortedBy { it.id } }
    val guaranteeById = remember(chronological) {
        val map = HashMap<Long, Int>()
        var counter = 0
        for (r in chronological) {
            counter = if (r.rarity == "4" || r.rarity == "5") 1 else counter + 1
            map[r.id] = counter
        }
        map
    }
    val numberById = remember(chronological) {
        chronological.mapIndexed { index, r -> r.id to index + 1 }.toMap()
    }

    val total = records.size
    val count5 = records.count { it.rarity == "5" }
    val pity5 = records.indexOfFirst { it.rarity == "5" }.let { if (it == -1) total else it }
    val pity4 = records.indexOfFirst { it.rarity == "4" || it.rarity == "5" }
        .let { if (it == -1) total else it }
    val fivesPositions = chronological.mapIndexedNotNull { i, r ->
        if (r.rarity == "5") i + 1 else null
    }
    val avg5 = if (fivesPositions.size >= 2) {
        fivesPositions.zipWithNext().map { (a, b) -> b - a }.average()
    } else {
        null
    }
    val percent5 = if (total > 0) count5 * 100.0 / total else 0.0

    val displayList = remember(records) { records.sortedByDescending { it.id } }
    val shown = displayList.filter { it.rarity in selectedRarities }

    fun toggleRarity(rarity: String) {
        selectedRarities =
            if (rarity in selectedRarities) selectedRarities - rarity else selectedRarities + rarity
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
                onClick = { /* TODO: ручное добавление крутки */ },
                containerColor = Color(0xFF7B61FF)
            ) {
                Icon(Icons.Default.Add, "Добавить", tint = Color.White)
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatCard("Всего сделано круток", "$total")
                StatCard("Круток после последней 5★", "$pity5")
                StatCard("Круток после последней 4★/5★", "$pity4")
                StatCard(
                    "Средняя крутка выпадения 5★\n(между соседними 5★)",
                    avg5?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
                )
                StatCard(
                    "Средний % 5★ от всех круток",
                    String.format(Locale.US, "%.1f%%", percent5)
                )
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
                items(shown.size) { index ->
                    val record = shown[index]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${record.rarity}★",
                            color = RARITY_COLORS[record.rarity] ?: MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.width(20.dp)
                        )
                        Text(
                            cardNames[record.memoryPageName] ?: record.memoryPageName,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(2f),
                            maxLines = 1
                        )
                        Text(
                            record.bannerName ?: "—",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1.5f),
                            maxLines = 1,
                            fontSize = 11.sp
                        )
                        Text(
                            "${guaranteeById[record.id] ?: 0}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.width(40.dp)
                        )
                        Text(
                            "${numberById[record.id] ?: 0}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.width(25.dp)
                        )
                        Text(
                            record.pulledAt.substring(5, 10),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            modifier = Modifier.width(40.dp)
                        )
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
