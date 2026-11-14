package com.example.memorytracker.ui.screens.collection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.example.memorytracker.data.repository.MemoryRepository
import com.example.memorytracker.util.createImageLoader
import androidx.compose.ui.platform.LocalConfiguration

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
    var memories by remember { mutableStateOf<List<MemoryEntity>>(emptyList()) }
    var selectedCharacters by rememberSaveable { mutableStateOf(setOf("Все")) }
    var selectedRarities by rememberSaveable { mutableStateOf(setOf("Все")) }
    var selectedSlots by rememberSaveable { mutableStateOf("Все") }
    var selectedStellactrums by rememberSaveable { mutableStateOf(setOf("Все")) }
    var showOwned by rememberSaveable { mutableStateOf("Все") }
    var showFilters by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val imageLoader = remember { createImageLoader(context) }

    LaunchedEffect(Unit) {
        // Данные уже синхронизированы с API в MainActivity при запуске
        memories = repository.getAllFromDatabase()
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
        .sortedByDescending { it.releaseDate.ifBlank { "9999-99-99 99:99:99" } }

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
                    IconButton(onClick = { showFilters = !showFilters }) {
                        Icon(Icons.Default.MoreVert, "Фильтры")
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
                                    else AsyncImage(
                                        model = AppModule.iconRepository.iconUrl("rarity_${rarity}"),
                                        contentDescription = "${rarity}★",
                                        imageLoader = imageLoader,
                                        modifier = Modifier.size(24.dp)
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
                                        AsyncImage(
                                            model = AppModule.iconRepository.iconUrl("stellactrum_${stella.lowercase()}"),
                                            contentDescription = stella,
                                            imageLoader = imageLoader,
                                            modifier = Modifier.size(16.dp)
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
                                        AsyncImage(
                                            model = AppModule.iconRepository.iconUrl("position_${slot.lowercase()}"),
                                            contentDescription = slot,
                                            imageLoader = imageLoader,
                                            modifier = Modifier.size(16.dp)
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

            val screenWidth = LocalConfiguration.current.screenWidthDp
            val minCardWidthDp = 120f
            val columns = (screenWidth / minCardWidthDp).toInt().coerceIn(2, 8)

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered) { memory ->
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
                                Spacer(modifier = Modifier.height(8.dp))

                                SubcomposeAsyncImage(
                                    model = "file://${context.filesDir}/icons/cards/${memory.iconArt}",
                                    contentDescription = memory.name,
                                    imageLoader = imageLoader,
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Fit,
                                    loading = {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            Text(
                                                emoji,
                                                style = MaterialTheme.typography.headlineLarge
                                            )
                                        }
                                    },
                                    error = {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            Text(
                                                emoji,
                                                style = MaterialTheme.typography.headlineLarge
                                            )
                                        }
                                    }
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp)
                            ) {
                                AsyncImage(
                                    model = AppModule.iconRepository.iconUrl("stellactrum_${memory.stellactrumType.lowercase()}"),
                                    contentDescription = null,
                                    imageLoader = imageLoader,
                                    modifier = Modifier.size(16.dp)
                                )
                                AsyncImage(
                                    model = AppModule.iconRepository.iconUrl("rarity_${memory.rarity}"),
                                    contentDescription = null,
                                    imageLoader = imageLoader,
                                    modifier = Modifier.size(48.dp)
                                )
                                AsyncImage(
                                    model = AppModule.iconRepository.iconUrl("position_${memory.slotType.lowercase()}"),
                                    contentDescription = null,
                                    imageLoader = imageLoader,
                                    modifier = Modifier.size(16.dp)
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
}