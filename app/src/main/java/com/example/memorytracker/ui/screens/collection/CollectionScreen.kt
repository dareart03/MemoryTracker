package com.example.memorytracker.ui.screens.collection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.example.memorytracker.data.repository.MemoryRepository
import com.example.memorytracker.util.createImageLoader
import com.example.memorytracker.util.IconWithFallback
import com.example.memorytracker.util.FilterAlt
import com.example.memorytracker.util.MemoryImageWithFallback
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Состояние экрана "Коллекция", привязанное к приложению, а не к его
 * composition: фильтры, панель фильтров, позиция прокрутки сетки и
 * последний загруженный список карт. При переходе "коллекция -> карта ->
 * назад" экран пересоздаётся, и состояние из remember с ним терялось.
 * Синглтон переживает пересоздание экрана: возвращаемся к тем же картам
 * на том же месте. Список важен и для позиции -- без него свежесозданная
 * сетка собирается с 0 элементами и принудительно сбрасывает
 * восстановленный индекс на 0, пока база перечитывается. Живёт до
 * перезапуска приложения (по аналогии с AppModule.apiSyncVersion).
 */
private object CollectionUiState {
    val characters = mutableStateOf(setOf("Все"))
    val rarities = mutableStateOf(setOf("Все"))
    val slots = mutableStateOf("Все")
    val stellactrums = mutableStateOf(setOf("Все"))
    val owned = mutableStateOf("Все")
    val showFilters = mutableStateOf(false)
    val memories = mutableStateOf<List<MemoryEntity>>(emptyList())
    var firstVisibleItemIndex = 0
    var firstVisibleItemScrollOffset = 0
}

fun Color.isDark(): Boolean {
    val darkness = 1 - (0.299 * red + 0.587 * green + 0.114 * blue)
    return darkness > 0.5
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionScreen(
    repository: MemoryRepository,
    onBack: () -> Unit,
    onCardClick: (String) -> Unit
) {
    var showInfo by remember { mutableStateOf(false) }

    // Фильтры, панель фильтров и список карт -- в синглтоне
    // CollectionUiState, чтобы пережить переход "коллекция -> карта ->
    // назад" (см. объект выше)
    var memories by CollectionUiState.memories
    var selectedCharacters by CollectionUiState.characters
    var selectedRarities by CollectionUiState.rarities
    var selectedSlots by CollectionUiState.slots
    var selectedStellactrums by CollectionUiState.stellactrums
    var showOwned by CollectionUiState.owned
    var showFilters by CollectionUiState.showFilters

    val context = LocalContext.current
    val imageLoader = remember { createImageLoader(context) }

    // Перечитываем базу после каждого этапа синхронизации с API:
    // при первом запуске экран может открыться раньше, чем данные
    // догрузятся (пользователь отказался от картинок и пошёл смотреть)
    val syncVersion = AppModule.apiSyncVersion.intValue
    LaunchedEffect(syncVersion) {
        memories = repository.getAllFromDatabase()
    }

    // Инструкция показывается один раз -- при первом заходе на экран
    // (по аналогии с одноразовой инструкцией на экране прокачки)
    LaunchedEffect(Unit) {
        if (!AppModule.collectionPreferences.isInfoShown()) {
            AppModule.collectionPreferences.setInfoShown()
            showInfo = true
        }
    }

    // Позиция прокрутки берётся из синглтона при создании сетки, чтобы
    // при возврате с экрана карты показать те же карты, что были перед
    // переходом; изменения пишем обратно в синглтон
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = CollectionUiState.firstVisibleItemIndex,
        initialFirstVisibleItemScrollOffset = CollectionUiState.firstVisibleItemScrollOffset
    )
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                CollectionUiState.firstVisibleItemIndex = index
                CollectionUiState.firstVisibleItemScrollOffset = offset
            }
    }

    val characters = listOf("Все", "Xavier", "Zayne", "Rafayel", "Sylus", "Caleb")
    val rarities = listOf("Все", "5", "4", "3")
    val slots = listOf("Все", "Solar", "Lunar")
    val stellactrums = listOf("Все", "Ruby", "Amber", "Emerald", "Sapphire", "Violet", "Pearl")
    val ownedOptions = listOf("Все", "Полученные", "Неполученные")

    fun <T> toggleFilter(current: Set<T>, value: T, allValue: T): Set<T> {
        return if (value == allValue) {
            setOf(allValue)
        } else {
            val withoutAll = current - allValue
            if (value in withoutAll) {
                val newSet = withoutAll - value
                if (newSet.isEmpty()) setOf(allValue) else newSet
            } else {
                withoutAll + value
            }
        }
    }

    val filtered = memories
        .filter { memory ->
            ("Все" in selectedCharacters || memory.featuredCharacter in selectedCharacters) &&
                    ("Все" in selectedRarities || memory.rarity in selectedRarities) &&
                    (selectedSlots == "Все" || memory.slotType == selectedSlots) &&
                    ("Все" in selectedStellactrums || memory.stellactrumType in selectedStellactrums) &&
                    (showOwned == "Все" || (showOwned == "Полученные" && memory.isOwned == 1) || (showOwned == "Неполученные" && memory.isOwned == 0))
        }
        // По дню релиза, новые первыми. Время суток из API не учитываем:
        // у карт одного дня релиза оно разное (05:00/09:00/12:00), иначе
        // старые 3★ с временем 12:00 сортировались бы выше 5★ того же дня.
        // При одинаковом дне -- сначала 5★, затем 4★, затем 3★, потом
        // по имени (порядок одинаков между запусками)
        .sortedWith(
            compareByDescending<MemoryEntity> { it.releaseDate.take(10).ifBlank { "9999-99-99" } }
                .thenByDescending { it.rarity.toIntOrNull() ?: 0 }
                .thenBy { it.name }
        )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Коллекция") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { showInfo = true }) {
                        Icon(Icons.Default.Info, "Как пользоваться")
                    }
                    IconButton(onClick = { showFilters = !showFilters }) {
                        Icon(Icons.Filled.FilterAlt, "Фильтры")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            AnimatedVisibility(visible = showFilters) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text("Персонаж", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 4.dp)) {
                        items(characters.size) { index ->
                            val char = characters[index]
                            FilterChip(
                                selected = char in selectedCharacters,
                                onClick = { selectedCharacters = toggleFilter(selectedCharacters, char, "Все") },
                                label = { Text(char) },
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Text("Редкость", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 4.dp)) {
                        items(rarities.size) { index ->
                            val rarity = rarities[index]
                            FilterChip(
                                selected = rarity in selectedRarities,
                                onClick = { selectedRarities = toggleFilter(selectedRarities, rarity, "Все") },
                                label = {
                                    if (rarity == "Все") Text("Все")
                                    else IconWithFallback(
                                        "rarity_${rarity}",
                                        imageLoader,
                                        Modifier.size(24.dp),
                                        contentDescription = "${rarity}★"
                                    )
                                },
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Text("Стеллактрум", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 4.dp)) {
                        items(stellactrums.size) { index ->
                            val stella = stellactrums[index]
                            FilterChip(
                                selected = stella in selectedStellactrums,
                                onClick = { selectedStellactrums = toggleFilter(selectedStellactrums, stella, "Все") },
                                label = {
                                    if (stella == "Все") Text("Все")
                                    else Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconWithFallback(
                                            "stellactrum_${stella.lowercase()}",
                                            imageLoader,
                                            Modifier.size(16.dp),
                                            contentDescription = stella
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(stella)
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Text("Слот", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 4.dp)) {
                        items(slots.size) { index ->
                            val slot = slots[index]
                            FilterChip(
                                selected = selectedSlots == slot,
                                onClick = { selectedSlots = slot },
                                label = {
                                    if (slot == "Все") Text("Все")
                                    else Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconWithFallback(
                                            "position_${slot.lowercase()}",
                                            imageLoader,
                                            Modifier.size(16.dp),
                                            contentDescription = slot
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(slot)
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Text("Наличие", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 4.dp)) {
                        items(ownedOptions.size) { index ->
                            val option = ownedOptions[index]
                            FilterChip(
                                selected = showOwned == option,
                                onClick = { showOwned = option },
                                label = { Text(option) },
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
            }

            // Столбцы под ширину экрана: подстраивается под любую ориентацию,
            // но всегда минимум 3
            val screenWidth = LocalConfiguration.current.screenWidthDp
            val columns = (screenWidth / 115).coerceAtLeast(3)

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filtered.isEmpty()) {
                    // пусто либо потому что данные ещё грузятся/не
                    // загрузились (первый запуск без сети), либо по вине
                    // фильтров -- различаем и подсказываем
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = if (memories.isEmpty()) {
                                "Загрузка данных с сервера...\n\nЕсли экран долго пустой -- проверьте подключение к интернету и перезапустите приложение."
                            } else {
                                "Ничего не найдено по заданным фильтрам"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(32.dp)
                        )
                    }
                } else items(filtered) { memory ->
                    val isOwned = memory.isOwned == 1
                    val emoji = AppModule.memoryRepository.getEmojiForCharacter(memory.featuredCharacter)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.7f)
                            .clickable { onCardClick(memory.pageName) },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {

                            Column(
                                modifier = Modifier.align(Alignment.TopCenter),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                MemoryImageWithFallback(
                                    model = "file://${context.filesDir}/icons/cards/${memory.iconArt}",
                                    emoji = emoji,
                                    imageLoader = imageLoader,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    contentScale = ContentScale.Crop,
                                    emojiFontSize = 32.sp,
                                    contentDescription = memory.name
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp)
                            ) {
                                IconWithFallback(
                                    "stellactrum_${memory.stellactrumType.lowercase()}",
                                    imageLoader,
                                    Modifier.size(16.dp)
                                )
                                IconWithFallback(
                                    "rarity_${memory.rarity}",
                                    imageLoader,
                                    Modifier.size(48.dp)
                                )
                                IconWithFallback(
                                    "position_${memory.slotType.lowercase()}",
                                    imageLoader,
                                    Modifier.size(16.dp)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 4.dp, start = 4.dp, end = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = memory.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 2.dp)
                                )
                            }

                            // Затемняющий слой для неполученных карточек
                            if (!isOwned) {
                                val alpha = if (MaterialTheme.colorScheme.background.isDark()) 0.5f else 0.3f
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = alpha))
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("Как пользоваться") },
            text = { Text("1. Листайте список и нажимайте на карточку, чтобы открыть её.\n\n2. Значок фильтра (воронка) открывает отбор по персонажу, редкости, стеллактруму, слоту и наличию.\n\n3. Неполученные карточки затемнены; отметить карту полученной и её ранг можно на экране карты.\n\n4. Экран запоминает позицию списка и фильтры: вернувшись с карты, вы окажетесь там же, где были.\n\n5. Вы можете вновь просмотреть это сообщение, нажав на знак ⓘ слева от фильтра.") },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Понятно") } }
        )
    }
}