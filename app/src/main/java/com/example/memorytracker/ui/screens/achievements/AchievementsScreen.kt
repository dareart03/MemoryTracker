package com.example.memorytracker.ui.screens.achievements

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.remote.model.RewardDto
import com.example.memorytracker.util.createImageLoader
import androidx.compose.ui.draw.alpha
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.launch

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val hidden: Boolean = false,
    val rewards: List<RewardDto> = emptyList(),
    val isCompleted: Boolean = false,
    val prevTitle: String? = null  // явное указание предыдущего в цепочке,
    // используется когда автоопределение по названию
    // не работает из-за непоследовательных имён на вики
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val imageLoader = remember { createImageLoader(context) }
    val scope = rememberCoroutineScope()
    var achievements by remember { mutableStateOf<List<Achievement>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Все") }
    val gson = remember { Gson() }

    LaunchedEffect(Unit) {
        val entities = AppModule.achievementRepository.getAll()
        val rewardType = object : TypeToken<List<RewardDto>>() {}.type
        achievements = entities.map { entity ->
            Achievement(
                id = entity.id,
                title = entity.title,
                description = entity.description,
                category = entity.category,
                hidden = entity.hidden,
                rewards = gson.fromJson(entity.reward, rewardType) ?: emptyList(),
                isCompleted = entity.isCompleted,
                prevTitle = entity.prevTitle
            )
        }
    }

    fun extractBaseAndSuffix(title: String): Pair<String, String?> {
        // Суффикс -- последнее слово всего названия (после последнего " / " если есть).
        // В LADS названия цепочек бывают двух видов:
        //   1. "Stargazer I"  ->  убираем " I" с конца, база = "Stargazer"
        //   2. "Under Deepspace Clear I / Main Story Clear I"  ->  суффикс " I"
        //      присутствует в ОБЕИХ частях, поэтому убираем его из каждой части
        //      отдельно, база = "Under Deepspace Clear / Main Story Clear"
        val romanNumerals = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
        val lastWord = title.split(" ").lastOrNull()?.trim() ?: return title to null
        if (lastWord !in romanNumerals) return title to null

        val parts = title.split(" / ")
        val baseParts = parts.map { part ->
            val partLastWord = part.split(" ").lastOrNull()?.trim()
            if (partLastWord == lastWord) part.dropLast(lastWord.length).trimEnd()
            else part
        }
        val base = baseParts.joinToString(" / ")
        return base to lastWord
    }

    fun isLocked(ach: Achievement): Boolean {
        // Если в данных явно указан prevTitle -- используем его напрямую,
        // не полагаясь на автоопределение по названию. API такое поле не
        // отдаёт (всегда null), но цепочки с последовательными римскими
        // цифрами в названиях определяются автоматически ниже.
        if (ach.prevTitle != null) {
            return achievements.find { it.title == ach.prevTitle }?.isCompleted != true
        }

        val (base, suffix) = extractBaseAndSuffix(ach.title)
        if (suffix == null) return false

        val order = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
        val idx = order.indexOf(suffix)
        if (idx <= 0) return false

        val prevSuffix = order[idx - 1]
        // Восстанавливаем prevTitle: добавляем prevSuffix к каждой части базы,
        // чтобы получить "Under Deepspace Clear I / Main Story Clear I" из базы
        // "Under Deepspace Clear / Main Story Clear" и prevSuffix "I"
        val prevTitle = base.split(" / ").joinToString(" / ") { "$it $prevSuffix" }
        return achievements.find { it.title == prevTitle }?.isCompleted != true
    }

    fun isAfterInChain(current: Achievement, other: Achievement): Boolean {
        val (currentBase, currentSuffix) = extractBaseAndSuffix(current.title)
        val (otherBase, otherSuffix) = extractBaseAndSuffix(other.title)

        if (currentSuffix == null || otherSuffix == null) return false
        // Сравниваем базы: у обоих это title без последнего слова (суффикса)
        if (currentBase != otherBase) return false

        val order = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
        val currentIdx = order.indexOf(currentSuffix)
        val otherIdx = order.indexOf(otherSuffix)

        return otherIdx > currentIdx
    }

    fun diamondSum(list: List<Achievement>) = list.sumOf { ach ->
        ach.rewards.filter { it.name == "Diamond" }.sumOf { it.amount.toIntOrNull() ?: 0 }
    }
    val totalDiamonds = diamondSum(achievements)
    val earnedDiamonds = diamondSum(achievements.filter { it.isCompleted })

    val categories = listOf("Все") + achievements.map { it.category }.distinct()

    val filtered = achievements.filter {
        (selectedCategory == "Все" || it.category == selectedCategory) &&
                (searchQuery.isEmpty() || it.title.contains(searchQuery, ignoreCase = true) || it.description.contains(searchQuery, ignoreCase = true))
    }

    fun countForCategory(cat: String): String {
        if (cat == "Все") {
            val done = achievements.count { it.isCompleted }
            return "$done / ${achievements.size}"
        }
        val inCategory = achievements.filter { it.category == cat }
        val done = inCategory.count { it.isCompleted }
        return "$done / ${inCategory.size}"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Достижения") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = AppModule.iconRepository.iconUrl("diamond"),
                        contentDescription = null,
                        imageLoader = imageLoader,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("$earnedDiamonds / $totalDiamonds", style = MaterialTheme.typography.titleMedium)
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Поиск") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true
            )

            ScrollableTabRow(
                selectedTabIndex = categories.indexOf(selectedCategory).coerceAtLeast(0),
                modifier = Modifier.fillMaxWidth()
            ) {
                categories.forEach { cat ->
                    Tab(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        text = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(cat, style = MaterialTheme.typography.labelSmall)
                                Text(countForCategory(cat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered.size) { index ->
                    val achievement = filtered[index]
                    val locked = isLocked(achievement)
                    Card(
                        modifier = Modifier.fillMaxWidth().alpha(if (locked) 0.5f else 1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(achievement.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                if (achievement.hidden) {
                                    Text("hidden", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(achievement.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (achievement.rewards.isNotEmpty()) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        thickness = 1.dp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    )
                                    RewardRow(achievement.rewards, imageLoader)
                                }
                            }
                            Checkbox(
                                checked = achievement.isCompleted,
                                onCheckedChange = { checked ->
                                    val updated = achievements.map { a ->
                                        if (a.id == achievement.id) {
                                            a.copy(isCompleted = checked)
                                        } else if (!checked && isAfterInChain(achievement, a)) {
                                            a.copy(isCompleted = false)
                                        } else {
                                            a
                                        }
                                    }
                                    achievements = updated
                                    scope.launch {
                                        AppModule.achievementRepository.updateCompleted(achievement.id, checked)
                                        // Если снимаем галочку — сбрасываем все последующие в БД
                                        if (!checked) {
                                            updated.forEach { a ->
                                                if (isAfterInChain(achievement, a) && a.isCompleted != (achievements.find { it.id == a.id }?.isCompleted ?: false)) {
                                                    AppModule.achievementRepository.updateCompleted(a.id, false)
                                                }
                                            }
                                        }
                                    }
                                },
                                enabled = !locked
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RewardRow(rewards: List<RewardDto>, imageLoader: coil.ImageLoader) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        rewards.forEach { reward ->
            when (reward.name) {
                "Diamond" -> {
                    AsyncImage(
                        model = AppModule.iconRepository.iconUrl("diamond"),
                        contentDescription = null,
                        imageLoader = imageLoader,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("x${reward.amount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                else -> {
                    // У наград-званий/рамок/эффектов тип уже вписан в name,
                    // напр. "Invincible (Prefix)" -- показываем как есть
                    Text("${reward.name} x${reward.amount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}