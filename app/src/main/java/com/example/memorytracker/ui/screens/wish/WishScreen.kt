package com.example.memorytracker.ui.screens.wish

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.local.entity.BannerEntity
import com.example.memorytracker.data.local.entity.WishRecordEntity
import com.example.memorytracker.data.repository.BannerClassifier
import com.example.memorytracker.data.repository.computeGuarantees
import java.util.Locale

private val RARITY_COLORS = mapOf(
    "5" to Color(0xFFFFA500),
    "4" to Color(0xFF7B61FF),
    "3" to Color(0xFF3B82F6)
)

// Вкладки типов баннеров. "Прочее" добавляется в конец, только если есть
// крутки, чей баннер не удалось определить (BannerClassifier.UNKNOWN).
private val POOL_TABS = listOf(
    BannerClassifier.LIMITED to "Ивент",
    BannerClassifier.RERUN to "Рераны",
    BannerClassifier.SPECIAL to "Специальный",
    BannerClassifier.PERMANENT to "Стандарт",
    BannerClassifier.BEGINNER to "Новичок"
)

/**
 * Счётчик желаний: реальные данные из wish_record, разделённые по типам
 * баннеров. Пул каждой крутки определяет BannerClassifier -- по названию
 * баннера и датам его проведения из таблицы banner. Статистика и "Гарант"
 * считаются внутри выбранного пула. Хронология -- по времени крутки
 * (не по порядку вставки в базу): отсканированные позже старые крутки
 * встают на своё место. Показ -- от новых к старым, как в игре.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WishScreen(onBack: () -> Unit) {
    var records by remember { mutableStateOf<List<WishRecordEntity>>(emptyList()) }
    var banners by remember { mutableStateOf<List<BannerEntity>>(emptyList()) }
    var cardNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    // Перечитываем и по apiSyncVersion: экран может открыться раньше
    // конца синхронизации -- тогда баннеры догрузятся сами
    val syncVersion = AppModule.apiSyncVersion.intValue
    LaunchedEffect(syncVersion) {
        records = AppModule.wishRepository.getAll()
        banners = AppModule.bannerRepository.getAll()
        cardNames = AppModule.memoryRepository.getAllFromDatabase()
            .associate { it.pageName to it.name }
    }

    var selectedPool by remember { mutableStateOf(BannerClassifier.LIMITED) }
    var selectedRarities by remember { mutableStateOf(setOf("5", "4", "3")) }

    val poolById = remember(records, banners, cardNames) {
        BannerClassifier.classifyAll(records, banners, cardNames)
    }
    val hasUnknown = remember(poolById) { poolById.values.any { it == BannerClassifier.UNKNOWN } }
    // Вкладка "Прочее" исчезает, когда нераспознанных круток не осталось
    val pool = if (selectedPool == BannerClassifier.UNKNOWN && !hasUnknown) {
        BannerClassifier.LIMITED
    } else {
        selectedPool
    }

    // Крутки выбранного пула, от новых к старым. Хронология -- по времени
    // крутки; id -- тай-брейк для круток одной секунды (мультипул вставляется
    // в базу от старых к новым, см. OcrScanRepository.orderRowsForCommit).
    val poolRecords = remember(records, poolById, pool) {
        records.filter { poolById[it.id] == pool }
            .sortedWith(
                compareByDescending<WishRecordEntity> { it.pulledAt }
                    .thenByDescending { it.id }
            )
    }
    val chronological = remember(poolRecords) { poolRecords.reversed() }
    val guaranteeById = remember(chronological) { computeGuarantees(chronological) }

    val total = poolRecords.size
    val count5 = poolRecords.count { it.rarity == "5" }
    val pity5 = poolRecords.indexOfFirst { it.rarity == "5" }.let { if (it == -1) total else it }
    val fivesPositions = chronological.mapIndexedNotNull { i, r ->
        if (r.rarity == "5") i + 1 else null
    }
    val avg5 = if (fivesPositions.size >= 2) {
        fivesPositions.zipWithNext().map { (a, b) -> b - a }.average()
    } else {
        null
    }
    val percent5 = if (total > 0) count5 * 100.0 / total else 0.0

    val shown = poolRecords.filter { it.rarity in selectedRarities }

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = if (hasUnknown) {
                    POOL_TABS + (BannerClassifier.UNKNOWN to "Прочее")
                } else {
                    POOL_TABS
                }
                tabs.forEach { (poolType, label) ->
                    FilterChip(
                        selected = pool == poolType,
                        onClick = { selectedPool = poolType },
                        label = {
                            Text(
                                label,
                                color = if (pool == poolType) Color.White else Color.Gray
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF7B61FF)
                        )
                    )
                }
            }

            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatCard("Всего сделано круток", "$total")
                StatCard("Круток после последней 5★", "$pity5")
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            record.bannerName ?: "—",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1.5f),
                            maxLines = 1,
                            fontSize = 11.sp,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${guaranteeById[record.id] ?: 0}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.width(40.dp)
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
