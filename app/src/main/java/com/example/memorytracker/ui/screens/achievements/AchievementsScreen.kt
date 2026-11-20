package com.example.memorytracker.ui.screens.achievements

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.remote.model.RewardDto
import com.example.memorytracker.util.createImageLoader
import com.example.memorytracker.util.IconWithFallback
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
    // Галочка "сначала неполученные" -- не переключатель фильтра, а
    // одноразовая сортировка по нажатию: вниз отправляются только те
    // достижения, что были выполнены на момент нажатия; отмеченные позже
    // остаются на месте до следующего нажатия
    var sinkCompleted by remember { mutableStateOf(false) }
    var sunkCompletedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showInfo by remember { mutableStateOf(false) }
    val gson = remember { Gson() }

    // Перечитываем базу после каждого этапа синхронизации с API
    // (при первом запуске экран может открыться раньше конца загрузки)
    val syncVersion = AppModule.apiSyncVersion.intValue
    LaunchedEffect(syncVersion) {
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

    // Инструкция показывается один раз -- при первом заходе на экран
    // (по аналогии с экранами коллекции и прокачки)
    LaunchedEffect(Unit) {
        if (!AppModule.achievementPreferences.isInfoShown()) {
            AppModule.achievementPreferences.setInfoShown()
            showInfo = true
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

    fun rewardSum(list: List<Achievement>, count: (RewardDto) -> Boolean) = list.sumOf { ach ->
        ach.rewards.filter(count).sumOf { it.amount.toIntOrNull() ?: 0 }
    }
    val totalDiamonds = rewardSum(achievements) { it.name == "Diamond" }
    val earnedDiamonds = rewardSum(achievements.filter { it.isCompleted }) { it.name == "Diamond" }
    val totalMedals = rewardSum(achievements) { isMedalReward(it.name) }
    val earnedMedals = rewardSum(achievements.filter { it.isCompleted }) { isMedalReward(it.name) }

    val categories = listOf("Все") + achievements.map { it.category }.distinct()

    val filtered = achievements.filter {
        (selectedCategory == "Все" || it.category == selectedCategory) &&
                (searchQuery.isEmpty() || it.title.contains(searchQuery, ignoreCase = true) || it.description.contains(searchQuery, ignoreCase = true))
    }

    // Сортировка стабильная: внутри групп порядок исходный, меняется
    // только положение зафиксированных выполненных (в конец списка)
    val displayed = if (sinkCompleted) {
        filtered.sortedBy { it.id in sunkCompletedIds }
    } else {
        filtered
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
                },
                actions = {
                    IconButton(onClick = { showInfo = true }) {
                        Icon(Icons.Default.Info, "Как пользоваться")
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
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconWithFallback("medal", imageLoader, Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("$earnedMedals / $totalMedals", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconWithFallback("diamond", imageLoader, Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("$earnedDiamonds / $totalDiamonds", style = MaterialTheme.typography.titleMedium)
                    }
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = sinkCompleted,
                        role = Role.Checkbox,
                        onValueChange = { checked ->
                            sinkCompleted = checked
                            if (checked) {
                                // Фиксируем выполненные на момент нажатия:
                                // вниз уходят только они, позже отмеченные
                                // дождутся следующего нажатия
                                sunkCompletedIds = achievements
                                    .filter { it.isCompleted }
                                    .map { it.id }
                                    .toSet()
                            }
                        }
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Checkbox(checked = sinkCompleted, onCheckedChange = null)
                Spacer(Modifier.width(4.dp))
                Text("Сначала показывать неполученные", style = MaterialTheme.typography.bodyMedium)
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            text = if (achievements.isEmpty()) {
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
                }
                items(displayed.size) { index ->
                    val achievement = displayed[index]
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
                                    // Серийные достижения открываются по порядку:
                                    // снятие галочки со среднего этапа сбрасывает
                                    // и все следующие за ним -- и в списке, и в базе
                                    val resetIds = if (checked) {
                                        emptyList()
                                    } else {
                                        achievements
                                            .filter { it.isCompleted && isAfterInChain(achievement, it) }
                                            .map { it.id }
                                    }
                                    achievements = achievements.map { a ->
                                        when {
                                            a.id == achievement.id -> a.copy(isCompleted = checked)
                                            a.id in resetIds -> a.copy(isCompleted = false)
                                            else -> a
                                        }
                                    }
                                    scope.launch {
                                        AppModule.achievementRepository.updateCompleted(achievement.id, checked)
                                        resetIds.forEach { AppModule.achievementRepository.updateCompleted(it, false) }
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

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("Как пользоваться") },
            text = { Text("1. Отмечайте галочками выполненные достижения -- медали и алмазы посчитаются в карточке сверху.\n\n2. Серийные достижения (I, II, III...) открываются по порядку: снятие галочки со среднего этапа сбросит и все следующие за ним.\n\n3. Галочка «Сначала показывать неполученные» отправляет вниз списка достижения, выполненные на момент нажатия. Снимите её и нажмите снова, чтобы обновить порядок.\n\n4. Вкладки фильтруют по категориям, поиск ищет по названию и описанию.\n\n5. Это сообщение можно снова открыть кнопкой ⓘ в правом верхнем углу.") },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Понятно") } }
        )
    }
}

// Награды-звания: их тип вписан в конец имени -- "Invincible (Prefix)",
// "Wealth (Suffix)", "Moments With You (Sole Title)". Суффикс не показываем,
// вместо него -- иконка титула.
private fun isTitleReward(name: String): Boolean =
    name.endsWith("(Prefix)") || name.endsWith("(Suffix)") || name.endsWith("(Sole Title)")

// Медали: обычная "Medal" и именные "Medal: Cycling Star" и т.п.
// (одно достижение может давать несколько).
private fun isMedalReward(name: String): Boolean =
    name == "Medal" || name.startsWith("Medal:")

// Ключ иконки манифеста data/icons.json для награды; null -- иконки нет,
// награда показывается текстом. BGM и сундуки приходят как
// "Cosmic Encounter (BGM Item)" / "Destiny Café: Silver Bay (Chest)" --
// тип вписан в конец имени, как у званий.
private fun rewardIconKey(name: String): String? = when {
    name == "Diamond" -> "diamond"
    isTitleReward(name) -> "title"
    isMedalReward(name) -> "medal"
    name.endsWith("(BGM Item)") || name.endsWith("(BGM)") -> "bgm"
    name.endsWith("(Chest)") -> "chest"
    name.startsWith("Decor Set") -> "decor_set"
    else -> null
}

@Composable
fun RewardRow(rewards: List<RewardDto>, imageLoader: coil.ImageLoader) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rewards.forEach { reward ->
            val iconKey = rewardIconKey(reward.name)
            // У наград-типов скрываем служебный суффикс "(BGM Item)" и т.п.
            // (тип виден по иконке); имена медалей и декор-сетов значимы
            // целиком, их не обрезаем
            val displayName = when (iconKey) {
                "title", "bgm", "chest" -> reward.name.substringBefore(" (")
                else -> reward.name
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (iconKey != null) {
                    IconWithFallback(iconKey, imageLoader, Modifier.size(16.dp))
                }
                val label = if (iconKey == "diamond") "x${reward.amount}" else "$displayName x${reward.amount}"
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}