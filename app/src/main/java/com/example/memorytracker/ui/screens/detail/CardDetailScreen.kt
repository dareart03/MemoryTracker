package com.example.memorytracker.ui.screens.detail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.local.entity.BannerEntity
import com.example.memorytracker.data.local.entity.EventEntity
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.example.memorytracker.data.repository.BannerRepository
import com.example.memorytracker.data.repository.EventRepository
import com.example.memorytracker.data.repository.MemoryRepository
import com.example.memorytracker.util.createImageLoader
import com.example.memorytracker.util.IconWithFallback
import com.example.memorytracker.util.MemoryImageWithFallback
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape

/** Диалоги подтверждения на экране карты. Хранится одно значение
 *  на все -- одновременно открыт может быть только один диалог. */
private enum class DetailDialog { SET_RANK_FIRST, CHANGE_RANK, UNMARK }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailScreen(
    pageName: String,
    memoryRepository: MemoryRepository,
    bannerRepository: BannerRepository,
    eventRepository: EventRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val imageLoader = remember { createImageLoader(context) }
    var memory by remember { mutableStateOf<MemoryEntity?>(null) }
    var banners by remember { mutableStateOf<List<BannerEntity>>(emptyList()) }
    var events by remember { mutableStateOf<List<EventEntity>>(emptyList()) }
    // Открытый сейчас диалог подтверждения. Одно состояние на все
    // диалоги: при двух почти одновременных нажатиях (двумя пальцами)
    // на плашку ранга и "убрать из полученных" откроется один диалог,
    // а не два стеком -- иначе оба подтверждения параллельно меняют
    // базу, и карта оказывается полученной и неполученной сразу
    var dialog by remember { mutableStateOf<DetailDialog?>(null) }
    var pendingRank by remember { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()

    // Перечитываем и по apiSyncVersion: экран может открыться раньше
    // конца синхронизации -- тогда баннеры/ивенты догрузятся сами
    val syncVersion = AppModule.apiSyncVersion.intValue
    LaunchedEffect(pageName, syncVersion) {
        memory = memoryRepository.getByPageName(pageName)
        banners = bannerRepository.getAll()
        events = eventRepository.getAll()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(memory?.name ?: "Загрузка...") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                }
            )
        }
    ) { padding ->
        memory?.let { mem ->
            val emoji = AppModule.memoryRepository.getEmojiForCharacter(mem.featuredCharacter)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Портрет карточки
                Card(
                    modifier = Modifier.fillMaxWidth(0.8f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    MemoryImageWithFallback(
                        model = "file://${context.filesDir}/icons/portraits/${mem.portraitArt}",
                        emoji = emoji,
                        imageLoader = imageLoader,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        contentScale = ContentScale.FillWidth,
                        emojiFontSize = 57.sp,
                        contentDescription = mem.name,
                        placeholderModifier = Modifier.fillMaxWidth().height(400.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Строка: стеллактрум + редкость + слот
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconWithFallback(
                        "stellactrum_${mem.stellactrumType.lowercase()}",
                        imageLoader,
                        Modifier.size(24.dp)
                    )
                    IconWithFallback(
                        "rarity_${mem.rarity}",
                        imageLoader,
                        Modifier.size(64.dp),
                        contentDescription = "${mem.rarity}★"
                    )
                    IconWithFallback(
                        "position_${mem.slotType.lowercase()}",
                        imageLoader,
                        Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Характеристики
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Характеристики", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        StatRow("HP", mem.baseHp)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        StatRow("ATK", mem.baseAtk)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        StatRow("DEF", mem.baseDef)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        StatRow("Crit Rate", "${mem.baseCritRate}%")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        StatRow("Crit Damage", "${mem.baseCritDamage}%")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        StatRow("Talent", mem.talent)
                    }
                }

                // Источники карты.
                // Баннерные карты: только запуски баннеров (оригиналы и
                // рераны -- карта ищется в featuredMemories), новые сверху.
                // Карты из ивентов (у которых нет баннеров): ивенты из
                // relatedMemories -- промо (10 Days With You), соло-, миф-
                // и прочие ивенты с датами; бонусные ивенты баннеров
                // (Memory Growth Bonus) не показываем, промисы выводятся
                // сезонами ниже. Промисы: название сезона берём из
                // sourcePages карты ("Promise Season 6", "Promise Seasons
                // 6 & 7 Rerun"), даты -- из ивентов kind=promise /
                // promise-event-rerun с этой картой. Остаток sourcePages
                // (магазины и т.п.) -- строками без дат.
                val cardBanners = banners.filter { listsCard(mem.name, it.featuredMemories) }

                // имя, период для показа, startDate для сортировки (новые сверху)
                val datedSources = mutableListOf<Triple<String, String, String>>()
                cardBanners.forEach { banner ->
                    datedSources.add(
                        Triple(banner.name, formatSourcePeriod(banner.startDate, banner.endDate), banner.startDate)
                    )
                }
                if (cardBanners.isEmpty()) {
                    events.filter {
                        it.kind != "promise" && it.kind != "promise-event-rerun" &&
                                it.kind != "memory-growth-bonus" && listsCard(mem.name, it.relatedMemories)
                    }.forEach { event ->
                        datedSources.add(
                            Triple(
                                eventDisplayName(event.name),
                                formatSourcePeriod(event.startDate, event.endDate),
                                event.startDate
                            )
                        )
                    }
                }
                mem.sourcePages.split(";;").map { it.trim() }
                    .filter { it.startsWith("Promise Season") }
                    .forEach { season ->
                        val kind = if ("Rerun" in season) "promise-event-rerun" else "promise"
                        val event = events.filter { it.kind == kind && listsCard(mem.name, it.relatedMemories) }
                            .sortedByDescending { it.startDate }.firstOrNull()
                        datedSources.add(
                            Triple(
                                season,
                                event?.let { formatSourcePeriod(it.startDate, it.endDate) } ?: "",
                                event?.startDate ?: ""
                            )
                        )
                    }
                datedSources.sortByDescending { it.third }

                val coveredNames = datedSources.map { it.first.lowercase().trim() }.toSet()
                val otherSources = mem.sourcePages.split(";;")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it.lowercase() !in coveredNames }

                if (datedSources.isNotEmpty() || otherSources.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Доступно из:", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            datedSources.forEach { (name, period, _) ->
                                Text(
                                    text = "• $name" + if (period.isNotEmpty()) " ($period)" else "",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            otherSources.forEach { source ->
                                Text("• $source", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Ранг
                Text("Ранг", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))

                val currentRank = mem.currentRank ?: -1
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (index in 0..3) {
                        FilterChip(
                            selected = index == currentRank,
                            onClick = {
                                // пока открыт диалог, плашки не кликаем
                                if (dialog != null) return@FilterChip
                                if (mem.isOwned == 0) {
                                    pendingRank = index
                                    dialog = DetailDialog.SET_RANK_FIRST
                                } else if (index != currentRank) {
                                    pendingRank = index
                                    dialog = DetailDialog.CHANGE_RANK
                                } else {
                                    val newRank = if (index == currentRank) null else index
                                    scope.launch {
                                        memoryRepository.updateRank(pageName, newRank)
                                        memory = memory?.copy(currentRank = newRank)
                                    }
                                }
                            },
                            // Ранг показываем игровой иконкой Memory_Rank_<N>
                            // (ключ memory_rank_<N> в манифесте иконок),
                            // а не текстом R<N>
                            label = {
                                IconWithFallback(
                                    "memory_rank_$index",
                                    imageLoader,
                                    Modifier.size(24.dp),
                                    contentDescription = "Ранг $index"
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (mem.isOwned == 1) {
                    OutlinedButton(
                        onClick = { if (dialog == null) dialog = DetailDialog.UNMARK },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Убрать из полученных")
                    }
                }
            }
        }
    }

    when (dialog) {
        DetailDialog.SET_RANK_FIRST -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Изменение ранга") },
            text = { Text("Эта карточка ещё не отмечена как полученная. Отметить как полученную и установить ранг R$pendingRank?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        memoryRepository.updateOwned(pageName, isOwned = 1)
                        memoryRepository.updateRank(pageName, pendingRank)
                        memory = memory?.copy(isOwned = 1, currentRank = pendingRank)
                    }
                    dialog = null
                }) { Text("Да") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Нет") } }
        )

        DetailDialog.CHANGE_RANK -> {
            val currentRankLabel = memory?.currentRank?.let { "R$it" } ?: "R0"
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text("Изменение ранга") },
                text = { Text("Изменить ранг с $currentRankLabel на R$pendingRank?") },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch {
                            memoryRepository.updateRank(pageName, pendingRank)
                            memory = memory?.copy(currentRank = pendingRank)
                        }
                        dialog = null
                    }) { Text("Да") }
                },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("Нет") } }
            )
        }

        DetailDialog.UNMARK -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Убрать из полученных") },
            text = { Text("Снять отметку о получении карточки и сбросить ранг?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        memoryRepository.updateOwned(pageName, isOwned = 0)
                        memoryRepository.updateRank(pageName, null)
                        memory = memory?.copy(isOwned = 0, currentRank = null)
                    }
                    dialog = null
                }) { Text("Да") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Нет") } }
        )

        null -> Unit
    }
}

@Composable
fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Есть ли имя карты в ";;"-списке имён (featuredMemories баннера
 *  или relatedMemories ивента), без учёта регистра. */
private fun listsCard(memoryName: String, namesList: String): Boolean =
    namesList.split(";;").map { it.trim() }.any { it.equals(memoryName, ignoreCase = true) }

/** У промо-ивентов имя содержит список карт в скобках:
 *  "10 Days With You (Sylus: Autumn Eyes)" -> "10 Days With You" */
private fun eventDisplayName(name: String): String {
    val cut = name.substringBefore(" (")
    return if (cut.isBlank()) name else cut
}

/** "2026-11-17 05:00:00" + "2026-11-24 04:59:00" -> "17.11.2026 - 24.11.2026".
 *  Даты из API приходят с временем суток (конец -- на минуту меньше
 *  полуночи следующего дня) -- время отбрасываем. Пустые значения
 *  (напр. у постоянного пула без сроков) опускаем. */
fun formatSourcePeriod(start: String, end: String): String {
    fun fmt(dateTime: String): String? {
        val parts = dateTime.trim().take(10).split("-")
        return if (parts.size == 3 && parts.all { it.isNotEmpty() }) {
            "${parts[2]}.${parts[1]}.${parts[0]}"
        } else null
    }
    val s = fmt(start)
    val e = fmt(end)
    return when {
        s != null && e != null -> "$s - $e"
        s != null -> "с $s"
        e != null -> "до $e"
        else -> ""
    }
}