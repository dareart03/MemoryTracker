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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.local.entity.BannerEntity
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.example.memorytracker.data.repository.BannerRepository
import com.example.memorytracker.data.repository.MemoryRepository
import com.example.memorytracker.util.createImageLoader
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailScreen(
    pageName: String,
    memoryRepository: MemoryRepository,
    bannerRepository: BannerRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val imageLoader = remember { createImageLoader(context) }
    var memory by remember { mutableStateOf<MemoryEntity?>(null) }
    var banners by remember { mutableStateOf<List<BannerEntity>>(emptyList()) }
    var showRankWarning by remember { mutableStateOf(false) }
    var showUnmarkWarning by remember { mutableStateOf(false) }
    var showChangeRankWarning by remember { mutableStateOf(false) }
    var pendingRank by remember { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(pageName) {
        memory = memoryRepository.getByPageName(pageName)
        banners = bannerRepository.getAll()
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
            val relevantBanners = banners.filter { banner ->
                val mems = banner.featuredMemories.split(";;").map { it.trim() }
                mems.any { it.equals(mem.name, ignoreCase = true) }
            }
            val emoji = AppModule.memoryRepository.getEmojiForCharacter(mem.featuredCharacter)
            val portraitFilename = mem.iconArt.replace(" icon.png", "_portrait.png").replace(" ", "_")
            println("PORTRAIT: file:///android_asset/icons/portraits/$portraitFilename")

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
                    SubcomposeAsyncImage(
                        model = "file:///android_asset/icons/portraits/$portraitFilename",
                        contentDescription = mem.name,
                        imageLoader = imageLoader,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.FillWidth,
                        loading = {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().height(400.dp)) {
                                Text(emoji, style = MaterialTheme.typography.displayLarge)
                            }
                        },
                        error = {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().height(400.dp)) {
                                Text(emoji, style = MaterialTheme.typography.displayLarge)
                            }
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Строка: стеллактрум + редкость + слот
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SubcomposeAsyncImage(
                        model = "file:///android_asset/icons/${mem.stellactrumType}_icon.png",
                        contentDescription = null,
                        imageLoader = imageLoader,
                        modifier = Modifier.size(24.dp),
                        error = { Text("●") }
                    )
                    SubcomposeAsyncImage(
                        model = "file:///android_asset/icons/${mem.rarity}_star.png",
                        contentDescription = "${mem.rarity}★",
                        imageLoader = imageLoader,
                        modifier = Modifier.size(64.dp),
                        error = { Text("★") }
                    )
                    SubcomposeAsyncImage(
                        model = "file:///android_asset/icons/${mem.slotType}_icon.png",
                        contentDescription = null,
                        imageLoader = imageLoader,
                        modifier = Modifier.size(24.dp),
                        error = { Text("◉") }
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

                // Баннеры
                if (relevantBanners.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Доступна в баннерах:", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            relevantBanners.forEach { banner ->
                                Text("• ${banner.name}", style = MaterialTheme.typography.bodySmall)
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
                    listOf("R0", "R1", "R2", "R3").forEachIndexed { index, label ->
                        FilterChip(
                            selected = index == currentRank,
                            onClick = {
                                if (mem.isOwned == 0 && index >= 0) {
                                    pendingRank = index
                                    showRankWarning = true
                                } else if (mem.isOwned == 1 && index != currentRank) {
                                    pendingRank = index
                                    showChangeRankWarning = true
                                } else {
                                    val newRank = if (index == currentRank) null else index
                                    scope.launch {
                                        memoryRepository.updateRank(pageName, newRank)
                                        memory = memory?.copy(currentRank = newRank)
                                    }
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (mem.isOwned == 1) {
                    OutlinedButton(
                        onClick = { showUnmarkWarning = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Убрать из полученных")
                    }
                }
            }
        }
    }

    if (showRankWarning) {
        AlertDialog(
            onDismissRequest = { showRankWarning = false },
            title = { Text("Изменение ранга") },
            text = { Text("Эта карточка ещё не отмечена как полученная. Отметить как полученную и установить ранг R$pendingRank?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        memoryRepository.updateOwned(pageName, isOwned = 1)
                        memoryRepository.updateRank(pageName, pendingRank)
                        memory = memory?.copy(isOwned = 1, currentRank = pendingRank)
                    }
                    showRankWarning = false
                }) { Text("Да") }
            },
            dismissButton = { TextButton(onClick = { showRankWarning = false }) { Text("Нет") } }
        )
    }

    if (showChangeRankWarning) {
        val currentRankLabel = memory?.currentRank?.let { "R$it" } ?: "R0"
        AlertDialog(
            onDismissRequest = { showChangeRankWarning = false },
            title = { Text("Изменение ранга") },
            text = { Text("Изменить ранг с $currentRankLabel на R$pendingRank?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        memoryRepository.updateRank(pageName, pendingRank)
                        memory = memory?.copy(currentRank = pendingRank)
                    }
                    showChangeRankWarning = false
                }) { Text("Да") }
            },
            dismissButton = { TextButton(onClick = { showChangeRankWarning = false }) { Text("Нет") } }
        )
    }

    if (showUnmarkWarning) {
        AlertDialog(
            onDismissRequest = { showUnmarkWarning = false },
            title = { Text("Убрать из полученных") },
            text = { Text("Снять отметку о получении карточки и сбросить ранг?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        memoryRepository.updateOwned(pageName, isOwned = 0)
                        memoryRepository.updateRank(pageName, null)
                        memory = memory?.copy(isOwned = 0, currentRank = null)
                    }
                    showUnmarkWarning = false
                }) { Text("Да") }
            },
            dismissButton = { TextButton(onClick = { showUnmarkWarning = false }) { Text("Нет") } }
        )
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