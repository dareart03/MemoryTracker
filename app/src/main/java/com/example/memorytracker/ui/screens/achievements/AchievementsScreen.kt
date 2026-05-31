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
import com.example.memorytracker.util.createImageLoader
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import androidx.compose.ui.draw.alpha

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val hiddenCategory: String? = null,
    val reward: String = "",
    val isCompleted: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val imageLoader = remember { createImageLoader(context) }
    var achievements by remember { mutableStateOf<List<Achievement>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Все") }

    LaunchedEffect(Unit) {
        val json = context.assets.open("achievements.json").bufferedReader().readText()
        val type = object : TypeToken<List<Achievement>>() {}.type
        achievements = Gson().fromJson(json, type)
    }

    // Группировка накопительных достижений
    val sequentialGroups = achievements
        .filter { it.title.contains(Regex(" I$| II$| III$| IV$| V$| VI$| VII$| VIII$| IX$| X$")) }
        .groupBy { it.title.replace(Regex(" (I|II|III|IV|V|VI|VII|VIII|IX|X)$"), "") }

    fun extractBaseAndSuffix(title: String): Pair<String, String?> {
        val parts = title.split(" / ")
        if (parts.size == 2) {
            val suffix = parts.last().split(" ").lastOrNull()?.trim()
            if (suffix in listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")) {
                val baseFirst = parts.first().removeSuffix(" $suffix")
                val base = "$baseFirst / ${parts.last().removeSuffix(" $suffix")}"
                return base to suffix
            }
        }
        val suffix = title.split(" ").lastOrNull()?.trim()
        if (suffix in listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")) {
            return title.removeSuffix(" $suffix") to suffix
        }
        return title to null
    }

    fun isLocked(ach: Achievement): Boolean {
        val (base, suffix) = extractBaseAndSuffix(ach.title)
        println("LOCKED CHECK: title=${ach.title}, base=$base, suffix=$suffix")
        if (suffix == null) return false

        val order = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
        val idx = order.indexOf(suffix)
        if (idx <= 0) return false

        val prevSuffix = order[idx - 1]
        val prevTitle = "$base $prevSuffix"
        println("LOCKED CHECK: looking for prevTitle=$prevTitle")
        val found = achievements.find { it.title == prevTitle }
        println("LOCKED CHECK: found=$found, isCompleted=${found?.isCompleted}")
        return found?.isCompleted != true
    }

    fun isAfterInChain(current: Achievement, other: Achievement): Boolean {
        val (currentBase, currentSuffix) = extractBaseAndSuffix(current.title)
        val (otherBase, otherSuffix) = extractBaseAndSuffix(other.title)

        if (currentSuffix == null || otherSuffix == null) return false
        if (currentBase != otherBase) return false

        val order = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
        val currentIdx = order.indexOf(currentSuffix)
        val otherIdx = order.indexOf(otherSuffix)

        return otherIdx > currentIdx
    }

    val totalDiamonds = achievements.sumOf { ach ->
        val patterns = listOf(
            "Diamond\\|(\\d+)".toRegex(), "Diamond x(\\d+)".toRegex(),
            "Diamond (\\d+)".toRegex(), "Diamonds x(\\d+)".toRegex(), "Diamond:(\\d+)".toRegex()
        )
        patterns.firstNotNullOfOrNull { regex -> regex.find(ach.reward)?.groupValues?.get(1)?.toIntOrNull() } ?: 0
    }
    val earnedDiamonds = achievements.filter { it.isCompleted }.sumOf { ach ->
        val patterns = listOf(
            "Diamond\\|(\\d+)".toRegex(), "Diamond x(\\d+)".toRegex(),
            "Diamond (\\d+)".toRegex(), "Diamonds x(\\d+)".toRegex(), "Diamond:(\\d+)".toRegex()
        )
        patterns.firstNotNullOfOrNull { regex -> regex.find(ach.reward)?.groupValues?.get(1)?.toIntOrNull() } ?: 0
    }

    val categories = listOf("Все") + achievements.flatMap { ach ->
        if (ach.category == "Hidden" && !ach.hiddenCategory.isNullOrEmpty()) listOf(ach.hiddenCategory)
        else listOf(ach.category)
    }.distinct()

    val filtered = achievements.filter {
        val categoryMatch = selectedCategory == "Все" || it.category == selectedCategory ||
                (it.category == "Hidden" && it.hiddenCategory == selectedCategory)
        categoryMatch && (searchQuery.isEmpty() || it.title.contains(searchQuery, ignoreCase = true) || it.description.contains(searchQuery, ignoreCase = true))
    }

    fun countForCategory(cat: String): String {
        if (cat == "Все") {
            val done = achievements.count { it.isCompleted }
            return "$done / ${achievements.size}"
        }
        val inCategory = achievements.filter {
            it.category == cat || (it.category == "Hidden" && it.hiddenCategory == cat)
        }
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
                        model = "file:///android_asset/icons/Diamond_icon.png",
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
                                if (achievement.category == "Hidden") {
                                    Text("hidden", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                }
                                Text(achievement.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (achievement.reward.isNotEmpty()) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        thickness = 1.dp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    )
                                    RewardRow(achievement.reward, imageLoader)
                                }
                            }
                            Checkbox(
                                checked = achievement.isCompleted,
                                onCheckedChange = { checked ->
                                    val updated = achievements.map { a ->
                                        if (a.id == achievement.id) {
                                            a.copy(isCompleted = checked)
                                        } else if (!checked && isAfterInChain(achievement, a)) {
                                            // Если снимаем галочку — сбрасываем все последующие
                                            a.copy(isCompleted = false)
                                        } else {
                                            a
                                        }
                                    }
                                    achievements = updated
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
fun RewardRow(reward: String, imageLoader: coil.ImageLoader) {
    val parts = reward.split(", ").filter { it.isNotEmpty() }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        parts.forEach { part ->
            when {
                part.startsWith("Diamond") -> {
                    val amount = part.replace(Regex("Diamond[|x: ]*"), "").trim().toIntOrNull() ?: 1
                    AsyncImage(
                        model = "file:///android_asset/icons/Diamond_icon.png",
                        contentDescription = null,
                        imageLoader = imageLoader,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("x$amount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                part.startsWith("Title") -> {
                    val titleName = part.replace(Regex("Title[:| ]*"), "").trim()
                    AsyncImage(
                        model = "file:///android_asset/icons/Title_icon.png",
                        contentDescription = null,
                        imageLoader = imageLoader,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Title: $titleName", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                else -> {
                    val cleaned = part.replace("|", " x")
                    Text(cleaned, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}