package com.example.memorytracker.ui.screens.upgrade

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.example.memorytracker.data.local.entity.UpgradePlanEntity
import com.example.memorytracker.data.repository.MemoryRepository
import com.example.memorytracker.data.repository.UpgradeRepository
import com.example.memorytracker.util.createImageLoader
import com.example.memorytracker.util.IconWithFallback
import com.example.memorytracker.util.MemoryImageWithFallback
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import kotlinx.coroutines.flow.first
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberUpdatedState
import com.example.memorytracker.data.local.BottlesOwnedData
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import com.example.memorytracker.R

fun formatNumber(n: Long): String = NumberFormat.getNumberInstance(Locale.getDefault()).format(n)

// Порядок редкостей при сортировке: сначала 5*, затем 4*, затем 3*
private fun raritySortKey(rarity: String): Int = when (rarity) {
    "5" -> 0
    "4" -> 1
    else -> 2
}

// Только цифры и не длиннее лимита -- защита полей ресурсов от переполнения
private fun String.cappedDigits(maxLength: Int = 9): String =
    this.filter(Char::isDigit).take(maxLength)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpgradeScreen(
    memoryRepository: MemoryRepository,
    upgradeRepository: UpgradeRepository,
    onBack: () -> Unit,
    initialMemoryPageName: String = ""
) {
    val context = LocalContext.current
    val imageLoader = remember { createImageLoader(context) }
    val scope = rememberCoroutineScope()

    var allMemories by remember { mutableStateOf<List<MemoryEntity>>(emptyList()) }
    var plans by remember { mutableStateOf<List<UpgradePlanEntity>>(emptyList()) }
    var showMemoryPicker by remember { mutableStateOf(false) }
    var selectedMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var showCalcDialog by remember { mutableStateOf(false) }
    var showSummary by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var editingPlanId by remember { mutableStateOf<Long?>(null) }
    var fromLevel by remember { mutableIntStateOf(0) }
    var toLevel by remember { mutableIntStateOf(20) }
    var showInfo by remember { mutableStateOf(false) }
    var planSearch by remember { mutableStateOf("") }
    var fromCardDetail by remember { mutableStateOf(false) }
    var showDeleteAllWarning by remember { mutableStateOf(false) }
    var planToDelete by remember { mutableStateOf<UpgradePlanEntity?>(null) }
    var showCrystalEditor by remember { mutableStateOf(false) }

    var ownedGoldGlobal by remember { mutableStateOf("") }
    var ownedCrystals by remember { mutableStateOf<Map<String, CrystalOwned>>(emptyMap()) }
    var ownedBottles by remember { mutableStateOf(BottlesOwned()) }

    var filterCharacter by remember { mutableStateOf("Все") }
    var filterRarity by remember { mutableStateOf("Все") }
    var filterSlot by remember { mutableStateOf("Все") }
    var filterStellactrum by remember { mutableStateOf("Все") }
    var searchQuery by remember { mutableStateOf("") }
    // меняется после загрузки/обновления таблицы затрат из API,
    // чтобы пересчитались уже отрисованные "Нужно: ..."
    var costsVersion by remember { mutableIntStateOf(0) }

    val characters = listOf("Все", "Xavier", "Zayne", "Rafayel", "Sylus", "Caleb")
    val rarities = listOf("Все", "5", "4", "3")
    val slots = listOf("Все", "Solar", "Lunar")
    val stellactrums = listOf("Все", "Ruby", "Amber", "Emerald", "Sapphire", "Violet", "Pearl")

    val planPageNames = plans.map { it.memoryPageName }.toSet()

    LaunchedEffect(Unit) {
        // Загружаем сохранённые ресурсы
        val savedGold = AppModule.upgradePreferences.goldFlow.first()
        if (savedGold.isNotEmpty()) ownedGoldGlobal = savedGold

        val savedCrystals = AppModule.upgradePreferences.loadAllCrystals()
        ownedCrystals = savedCrystals.mapValues { (_, data) ->
            CrystalOwned(n = data.n, r = data.r, sr = data.sr)
        }

        ownedBottles = AppModule.upgradePreferences.loadBottles().toUi()

        // Инструкция показывается один раз -- при первом заходе на экран
        if (!AppModule.upgradePreferences.isUpgradeInfoShown()) {
            AppModule.upgradePreferences.setUpgradeInfoShown()
            showInfo = true
        }
    }

    LaunchedEffect(Unit) {
        AppModule.upgradeRepository.refreshCosts()
        costsVersion++ // пересчитать "Нужно" после загрузки таблицы затрат
    }

    // Перечитываем базу после каждого этапа синхронизации с API
    // (при первом запуске экран может открыться раньше конца загрузки)
    val syncVersion = AppModule.apiSyncVersion.intValue
    LaunchedEffect(syncVersion) {
        allMemories = memoryRepository.getAllFromDatabase()
        plans = upgradeRepository.getAllPlans()
    }

    LaunchedEffect(initialMemoryPageName, allMemories) {
        if (initialMemoryPageName.isNotEmpty() && allMemories.isNotEmpty()) {
            val mem = allMemories.find { it.pageName == initialMemoryPageName }
            if (mem != null && !planPageNames.contains(initialMemoryPageName)) {
                selectedMemory = mem; fromLevel = 0; toLevel = 10; isEditing = false; editingPlanId = null; fromCardDetail = true; showCalcDialog = true
            }
        }
    }

    val levels = (0..80 step 10).toList()
    val filteredMemories = allMemories
        .filter {
            (filterCharacter == "Все" || it.featuredCharacter == filterCharacter) &&
                    (filterRarity == "Все" || it.rarity == filterRarity) &&
                    (filterSlot == "Все" || it.slotType == filterSlot) &&
                    (filterStellactrum == "Все" || it.stellactrumType == filterStellactrum) &&
                    (searchQuery.isEmpty() || it.name.contains(searchQuery, ignoreCase = true))
        }
        // Сначала карты без плана (они в конце списка и затемнены), затем
        // от новых к старым по дате релиза (сравнение строк yyyy-MM-dd --
        // хронологическое, время отбрасываем), затем редкость 5 -> 4 -> 3.
        // Сортировка стабильная: при равной дате и редкости порядок тот,
        // в котором карты пришли из API.
        .sortedWith(
            compareBy<MemoryEntity> { it.pageName in planPageNames }
                .thenByDescending { it.releaseDate.take(10) }
                .thenBy { raritySortKey(it.rarity) }
        )

    val filteredPlans = plans.filter { plan ->
        val memory = allMemories.find { it.pageName == plan.memoryPageName }
        memory != null && (planSearch.isEmpty() || memory.name.contains(planSearch, ignoreCase = true))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Прокачка") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } },
                actions = { IconButton(onClick = { showInfo = true }) { Icon(Icons.Default.Info, "Как пользоваться") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = { filterCharacter = "Все"; filterRarity = "Все"; filterSlot = "Все"; filterStellactrum = "Все"; searchQuery = ""; selectedMemory = null; fromCardDetail = false; showMemoryPicker = true }, modifier = Modifier.weight(1f)) { Text("+") }
                OutlinedButton(onClick = { showCrystalEditor = true }, modifier = Modifier.weight(1f)) { Text("Ресурсы", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(onClick = { showDeleteAllWarning = true }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Delete, null, Modifier.size(16.dp)) }
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            OutlinedTextField(value = planSearch, onValueChange = { planSearch = it }, label = { Text("Поиск по плану") }, leadingIcon = { Icon(Icons.Default.Search, null) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), singleLine = true)

            // Подсказки из карт, уже добавленных в планы: "sy" предложит карту Сайлуса из плана
            val planSuggestions = remember(planSearch, plans, allMemories) {
                if (planSearch.isBlank()) emptyList()
                else plans.mapNotNull { p -> allMemories.find { it.pageName == p.memoryPageName } }
                    .distinctBy { it.pageName }
                    .filter {
                        val q = planSearch.trim()
                        it.name.contains(q, ignoreCase = true) || it.featuredCharacter.contains(q, ignoreCase = true)
                    }
                    .take(4)
            }
            if (planSuggestions.isNotEmpty()) {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(planSuggestions, key = { it.pageName }) { mem ->
                        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.clickable { planSearch = mem.name }) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconWithFallback("stellactrum_${mem.stellactrumType.lowercase()}", imageLoader, Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(mem.name, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredPlans.size) { index ->
                    val plan = filteredPlans[index]; val memory = allMemories.find { it.pageName == plan.memoryPageName }
                    if (memory != null) {
                        Card(modifier = Modifier.fillMaxWidth().clickable { selectedMemory = memory; fromLevel = plan.fromLevel; toLevel = plan.toLevel; isEditing = true; editingPlanId = plan.id; fromCardDetail = false; showCalcDialog = true }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                MemoryImageWithFallback(
                                    model = "file://${context.filesDir}/icons/cards/${memory.iconArt}",
                                    emoji = AppModule.memoryRepository.getEmojiForCharacter(memory.featuredCharacter),
                                    imageLoader = imageLoader,
                                    modifier = Modifier.size(48.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    contentScale = ContentScale.Crop,
                                    emojiFontSize = 24.sp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconWithFallback("stellactrum_${memory.stellactrumType.lowercase()}", imageLoader, Modifier.size(14.dp))
                                        IconWithFallback("rarity_${memory.rarity}", imageLoader, Modifier.size(20.dp))
                                        IconWithFallback("position_${memory.slotType.lowercase()}", imageLoader, Modifier.size(14.dp))
                                    }
                                    Text(memory.name, style = MaterialTheme.typography.bodyMedium)
                                    Text("${plan.fromLevel} → ${plan.toLevel}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { planToDelete = plan }) { Icon(Icons.Default.Close, "Удалить") }
                            }
                        }
                    }
                }
            }

            if (plans.isNotEmpty()) {
                Button(onClick = { showSummary = true }, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("Итог") }
            }
        }
    }

    if (showDeleteAllWarning) {
        AlertDialog(onDismissRequest = { showDeleteAllWarning = false }, title = { Text("Удалить все планы") }, text = { Text("Вы уверены, что хотите удалить все планы?") }, confirmButton = { TextButton(onClick = { scope.launch { upgradeRepository.deleteAll(); plans = upgradeRepository.getAllPlans() }; showDeleteAllWarning = false }) { Text("Да") } }, dismissButton = { TextButton(onClick = { showDeleteAllWarning = false }) { Text("Нет") } })
    }

    planToDelete?.let { plan ->
        val planMemory = allMemories.find { it.pageName == plan.memoryPageName }
        AlertDialog(
            onDismissRequest = { planToDelete = null },
            title = { Text("Удалить план") },
            text = { Text("Вы уверены, что хотите удалить план «${planMemory?.name ?: plan.memoryPageName}»?") },
            confirmButton = { TextButton(onClick = { scope.launch { upgradeRepository.removePlan(plan); plans = upgradeRepository.getAllPlans() }; planToDelete = null }) { Text("Да") } },
            dismissButton = { TextButton(onClick = { planToDelete = null }) { Text("Нет") } }
        )
    }

    if (showCrystalEditor) {
        var editGold by remember { mutableStateOf(ownedGoldGlobal) }
        var editBottles by remember { mutableStateOf(ownedBottles) }
        val editCrystals = remember { mutableStateMapOf<String, CrystalOwned>() }
        LaunchedEffect(showCrystalEditor) { editGold = ownedGoldGlobal; editBottles = ownedBottles; editCrystals.clear(); editCrystals.putAll(ownedCrystals) }

        Dialog(onDismissRequest = { showCrystalEditor = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Scaffold(
                topBar = { TopAppBar(title = { Text("Мои ресурсы") }, navigationIcon = { IconButton(onClick = { showCrystalEditor = false }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } }) },
                bottomBar = { Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(16.dp)) { OutlinedButton(onClick = { showCrystalEditor = false }, Modifier.weight(1f)) { Text("Отмена") }; Button(onClick = {
                    ownedGoldGlobal = editGold
                    ownedBottles = editBottles
                    ownedCrystals = editCrystals.mapValues { (_, v) -> CrystalOwned(n = v.n, r = v.r, sr = v.sr) }.toMap()
                    scope.launch {
                        AppModule.upgradePreferences.setGold(editGold)
                        AppModule.upgradePreferences.setBottles(editBottles.toData())
                        editCrystals.forEach { (color, data) ->
                            AppModule.upgradePreferences.setCrystal(color, "N", data.n)
                            AppModule.upgradePreferences.setCrystal(color, "R", data.r)
                            AppModule.upgradePreferences.setCrystal(color, "SR", data.sr)
                        }
                    }
                    showCrystalEditor = false
                }, modifier = Modifier.weight(1f)) { Text("Сохранить") } } }
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("gold", imageLoader, Modifier.size(24.dp)); Spacer(Modifier.width(8.dp)); Text("Золото:", style = MaterialTheme.typography.titleSmall) }
                    OutlinedTextField(value = editGold, onValueChange = { editGold = it.cappedDigits() }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("exp_bottle_ssr", imageLoader, Modifier.size(24.dp)); Spacer(Modifier.width(8.dp)); Text("Бутылки опыта:", style = MaterialTheme.typography.titleSmall) }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = if (editBottles.n == 0L) "" else editBottles.n.toString(), onValueChange = { editBottles = editBottles.copy(n = it.cappedDigits().toLongOrNull() ?: 0) }, label = { Text("N") }, supportingText = { Text("10\nEXP", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = if (editBottles.r == 0L) "" else editBottles.r.toString(), onValueChange = { editBottles = editBottles.copy(r = it.cappedDigits().toLongOrNull() ?: 0) }, label = { Text("R") }, supportingText = { Text("50\nEXP", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = if (editBottles.sr == 0L) "" else editBottles.sr.toString(), onValueChange = { editBottles = editBottles.copy(sr = it.cappedDigits().toLongOrNull() ?: 0) }, label = { Text("SR") }, supportingText = { Text("250\nEXP", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = if (editBottles.ssr == 0L) "" else editBottles.ssr.toString(), onValueChange = { editBottles = editBottles.copy(ssr = it.cappedDigits().toLongOrNull() ?: 0) }, label = { Text("SSR") }, supportingText = { Text("1000\nEXP", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Spacer(Modifier.height(16.dp))
                    stellactrums.forEach { stella ->
                        if (stella != "Все") {
                            val cur = editCrystals[stella] ?: CrystalOwned()
                            Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("stellactrum_${stella.lowercase()}", imageLoader, Modifier.size(24.dp)); Spacer(Modifier.width(8.dp)); Text("Цвет $stella:", style = MaterialTheme.typography.titleSmall) }
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = if (cur.n == 0L) "" else cur.n.toString(), onValueChange = { editCrystals[stella] = CrystalOwned(n = it.cappedDigits().toLongOrNull() ?: 0, r = cur.r, sr = cur.sr, gold = cur.gold) }, label = { Text("N") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = if (cur.r == 0L) "" else cur.r.toString(), onValueChange = { editCrystals[stella] = CrystalOwned(n = cur.n, r = it.cappedDigits().toLongOrNull() ?: 0, sr = cur.sr, gold = cur.gold) }, label = { Text("R") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = if (cur.sr == 0L) "" else cur.sr.toString(), onValueChange = { editCrystals[stella] = CrystalOwned(n = cur.n, r = cur.r, sr = it.cappedDigits().toLongOrNull() ?: 0, gold = cur.gold) }, label = { Text("SR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }

    if (showInfo) {
        AlertDialog(onDismissRequest = { showInfo = false }, title = { Text("Как пользоваться") }, text = { Text("1. Нажмите «+», чтобы добавить карту в план прокачки.\n\n2. Укажите уровни «С» и «До».\n\n3. Введите количество имеющихся материалов.\n\n4. Кнопка «Итог» покажет сводку нужных ресурсов.\n\n5. Кнопка «Ресурсы» позволит вам записать запас ваших материалов.\n\n6. Вы можете вновь просмотреть информацию, нажав на знак ⓘ в верхнем правом углу.") }, confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Понятно") } })
    }

    if (showSummary) {
        Dialog(onDismissRequest = { showSummary = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Scaffold(topBar = { TopAppBar(title = { Text("Итог") }, navigationIcon = { IconButton(onClick = { showSummary = false }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } }) }) { padding ->
                val summaryByColor = mutableMapOf<String, CrystalOwned>()
                val heartsNeeded = mutableMapOf<String, Int>()
                val costsState = costsVersion // пересчитываем после загрузки таблицы затрат
                var totalExp = 0L
                plans.mapNotNull { p -> allMemories.find { it.pageName == p.memoryPageName }?.let { Triple(it, p.fromLevel, p.toLevel) } }.forEach { (mem, from, to) ->
                    val costs = upgradeRepository.calculateCosts(mem.rarity, from, to); val stella = mem.stellactrumType; val cur = summaryByColor[stella] ?: CrystalOwned()
                    summaryByColor[stella] = CrystalOwned(cur.n + costs.sumOf { it.n.toLong() }, cur.r + costs.sumOf { it.r.toLong() }, cur.sr + costs.sumOf { it.sr.toLong() }, cur.gold + costs.sumOf { it.gold.toLong() })
                    totalExp += upgradeRepository.calculateExp(mem.rarity, from, to)
                    costs.mapNotNull { it.heart }.forEach { h -> heartsNeeded[h] = (heartsNeeded[h] ?: 0) + 1 }
                }
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Text("Необходимые ресурсы на все активные планы:", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    summaryByColor.forEach { (stella, needed) ->
                        val on = ownedCrystals[stella]?.n ?: 0; val or = ownedCrystals[stella]?.r ?: 0; val osr = ownedCrystals[stella]?.sr ?: 0
                        Text("Цвет $stella:", style = MaterialTheme.typography.titleSmall)
                        if (needed.n > 0L) Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("crystal_n_${stella.lowercase()}", imageLoader, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("N: нужно ${formatNumber(needed.n)}, осталось ${formatNumber((needed.n - on).coerceAtLeast(0))}") }
                        if (needed.r > 0L) Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("crystal_r_${stella.lowercase()}", imageLoader, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("R: нужно ${formatNumber(needed.r)}, осталось ${formatNumber((needed.r - or).coerceAtLeast(0))}") }
                        if (needed.sr > 0L) Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("crystal_sr_${stella.lowercase()}", imageLoader, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("SR: нужно ${formatNumber(needed.sr)}, осталось ${formatNumber((needed.sr - osr).coerceAtLeast(0))}") }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    val totalGoldNeeded = summaryByColor.values.sumOf { it.gold }
                    val totalGoldOwned = ownedGoldGlobal.toLongOrNull() ?: 0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconWithFallback("gold", imageLoader, Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Золото: нужно ${formatNumber(totalGoldNeeded)}, осталось ${formatNumber((totalGoldNeeded - totalGoldOwned).coerceAtLeast(0))}")
                    }
                    if (totalExp > 0L) Row(verticalAlignment = Alignment.CenterVertically) {
                        IconWithFallback("exp_bottle_sr", imageLoader, Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Опыт: нужно ${formatNumber(totalExp)}, осталось ${formatNumber((totalExp - ownedBottles.expTotal).coerceAtLeast(0))}")
                    }
                    heartsNeeded.forEach { (heart, count) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconWithFallback("awakening_heart_${heart.lowercase()}", imageLoader, Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Сердце пробуждения $heart: $count")
                        }
                    }
                }
            }
        }
    }

    if (showMemoryPicker) {
        Dialog(onDismissRequest = { showMemoryPicker = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Scaffold(
                topBar = { TopAppBar(title = { Text("Выберите карту") }, navigationIcon = { IconButton(onClick = { showMemoryPicker = false }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } }) },
                bottomBar = { Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(16.dp)) { OutlinedButton(onClick = { showMemoryPicker = false }, Modifier.weight(1f)) { Text("Отмена") }; Button(onClick = {
                    if (selectedMemory != null) {
                        fromLevel = 0; toLevel = 10; isEditing = false; editingPlanId = null; fromCardDetail = false
                        showCalcDialog = true
                        showMemoryPicker = false
                    } }, Modifier.weight(1f), enabled = selectedMemory != null) { Text("Добавить") } } }
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding)) {
                    var showPickerFilters by remember { mutableStateOf(false) }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Поиск по названию") },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            modifier = Modifier.weight(0.85f),
                            singleLine = true
                        )
                        Box(
                            modifier = Modifier.weight(0.15f),
                            contentAlignment = Alignment.Center
                        ) {
                            IconButton(onClick = { showPickerFilters = !showPickerFilters }) {
                                Icon(painterResource(R.drawable.ic_filter), "Фильтры")
                            }
                        }
                    }

                    AnimatedVisibility(visible = showPickerFilters) {
                        Column {
                            Text("Персонаж", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 16.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) { items(characters) { char -> FilterChip(selected = filterCharacter == char, onClick = { filterCharacter = char }, label = { Text(char) }, modifier = Modifier.padding(horizontal = 4.dp)) } }
                            Text("Редкость", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 16.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) { items(rarities) { rarity -> FilterChip(selected = filterRarity == rarity, onClick = { filterRarity = rarity }, label = { if (rarity == "Все") Text("Все") else IconWithFallback("rarity_${rarity}", imageLoader, Modifier.size(24.dp)) }, modifier = Modifier.padding(horizontal = 4.dp)) } }
                            Text("Стеллактрум", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 16.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) { items(stellactrums) { stella -> FilterChip(selected = filterStellactrum == stella, onClick = { filterStellactrum = stella }, label = { if (stella == "Все") Text("Все") else Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("stellactrum_${stella.lowercase()}", imageLoader, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(stella) } }, modifier = Modifier.padding(horizontal = 4.dp)) } }
                            Text("Слот", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 16.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) { items(slots) { slot -> FilterChip(selected = filterSlot == slot, onClick = { filterSlot = slot }, label = { if (slot == "Все") Text("Все") else Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("position_${slot.lowercase()}", imageLoader, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(slot) } }, modifier = Modifier.padding(horizontal = 4.dp)) } }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    val pickerWidth = LocalConfiguration.current.screenWidthDp
                    val minCardWidthDp = 120f
                    // минимум 3 столбца даже на узком экране в вертикальной ориентации
                    val pickerColumns = (pickerWidth / minCardWidthDp).toInt().coerceIn(3, 8)

                    LazyVerticalGrid(columns = GridCells.Fixed(pickerColumns), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (filteredMemories.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = if (allMemories.isEmpty()) {
                                        "Загрузка данных с сервера...\n\nЕсли список долго пустой -- проверьте подключение к интернету и перезапустите приложение."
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
                        items(filteredMemories.size) { index ->
                            val memory = filteredMemories[index]; val alreadyPlanned = memory.pageName in planPageNames; val isSelected = selectedMemory?.pageName == memory.pageName
                            val emoji = AppModule.memoryRepository.getEmojiForCharacter(memory.featuredCharacter)
                            Card(modifier = Modifier.fillMaxWidth().aspectRatio(0.7f).alpha(if (alreadyPlanned) 0.4f else 1f).clickable(enabled = !alreadyPlanned) { selectedMemory = memory }, colors = CardDefaults.cardColors(containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                                Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                                    MemoryImageWithFallback(
                                        model = "file://${context.filesDir}/icons/cards/${memory.iconArt}",
                                        emoji = emoji,
                                        imageLoader = imageLoader,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).align(Alignment.TopCenter),
                                        shape = RoundedCornerShape(8.dp),
                                        contentScale = ContentScale.Crop,
                                        emojiFontSize = 32.sp,
                                        contentDescription = memory.name
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)) {
                                        IconWithFallback("stellactrum_${memory.stellactrumType.lowercase()}", imageLoader, Modifier.size(16.dp))
                                        IconWithFallback("rarity_${memory.rarity}", imageLoader, Modifier.size(48.dp))
                                        IconWithFallback("position_${memory.slotType.lowercase()}", imageLoader, Modifier.size(16.dp))
                                    }
                                    Column(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(text = memory.name, style = MaterialTheme.typography.labelSmall, maxLines = 2, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 2.dp)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCalcDialog && selectedMemory != null) {
        val mem = selectedMemory!!; val stella = mem.stellactrumType; val cur = ownedCrystals[stella] ?: CrystalOwned()
        var ownedN by remember(cur) { mutableStateOf(if (cur.n == 0L) "" else cur.n.toString()) }
        var ownedR by remember(cur) { mutableStateOf(if (cur.r == 0L) "" else cur.r.toString()) }
        var ownedSR by remember(cur) { mutableStateOf(if (cur.sr == 0L) "" else cur.sr.toString()) }
        var ownedBN by remember(ownedBottles) { mutableStateOf(if (ownedBottles.n == 0L) "" else ownedBottles.n.toString()) }
        var ownedBR by remember(ownedBottles) { mutableStateOf(if (ownedBottles.r == 0L) "" else ownedBottles.r.toString()) }
        var ownedBSR by remember(ownedBottles) { mutableStateOf(if (ownedBottles.sr == 0L) "" else ownedBottles.sr.toString()) }
        var ownedBSSR by remember(ownedBottles) { mutableStateOf(if (ownedBottles.ssr == 0L) "" else ownedBottles.ssr.toString()) }
        var ownedGold by remember { mutableStateOf(ownedGoldGlobal) }

        val costs = upgradeRepository.calculateCosts(mem.rarity, fromLevel, toLevel)
        val costsState = costsVersion // перечитываем таблицу после её загрузки из API
        val tN = costs.sumOf { it.n.toLong() }; val tR = costs.sumOf { it.r.toLong() }; val tSR = costs.sumOf { it.sr.toLong() }; val tG = costs.sumOf { it.gold.toLong() }
        val tExp = upgradeRepository.calculateExp(mem.rarity, fromLevel, toLevel)
        val awakeningHeart = costs.mapNotNull { it.heart }.firstOrNull()
        val oNI = ownedN.toLongOrNull() ?: 0; val oRI = ownedR.toLongOrNull() ?: 0; val oSRI = ownedSR.toLongOrNull() ?: 0; val oGI = ownedGold.toLongOrNull() ?: 0
        val oExp = BottlesOwned(
            n = ownedBN.toLongOrNull() ?: 0,
            r = ownedBR.toLongOrNull() ?: 0,
            sr = ownedBSR.toLongOrNull() ?: 0,
            ssr = ownedBSSR.toLongOrNull() ?: 0
        ).expTotal

        // Шаг уровня: тап меняет на 1, долгое удержание ускоряется (см. levelStepperClickable)
        val shiftFrom: (Int) -> Unit = { d ->
            fromLevel = (fromLevel + d).coerceIn(0, 70)
            if (toLevel <= fromLevel) toLevel = (fromLevel + 10).coerceAtMost(80)
        }
        val shiftTo: (Int) -> Unit = { d ->
            toLevel = (toLevel + d).coerceIn((fromLevel + 10).coerceAtMost(80), 80)
        }

        Dialog(onDismissRequest = { ownedCrystals = ownedCrystals + (stella to CrystalOwned(oNI, oRI, oSRI, oGI)); ownedBottles = BottlesOwned(n = ownedBN.toLongOrNull() ?: 0, r = ownedBR.toLongOrNull() ?: 0, sr = ownedBSR.toLongOrNull() ?: 0, ssr = ownedBSSR.toLongOrNull() ?: 0); showCalcDialog = false; if (fromCardDetail) onBack() else if (!isEditing) showMemoryPicker = true }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Scaffold(
                topBar = { TopAppBar(title = { Text(mem.name) }, navigationIcon = { IconButton(onClick = { ownedCrystals = ownedCrystals + (stella to CrystalOwned(oNI, oRI, oSRI, oGI)); ownedBottles = BottlesOwned(n = ownedBN.toLongOrNull() ?: 0, r = ownedBR.toLongOrNull() ?: 0, sr = ownedBSR.toLongOrNull() ?: 0, ssr = ownedBSSR.toLongOrNull() ?: 0); showCalcDialog = false; if (fromCardDetail) onBack() else if (!isEditing) showMemoryPicker = true }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } }) },
                bottomBar = { Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(16.dp)) { OutlinedButton(onClick = { ownedCrystals = ownedCrystals + (stella to CrystalOwned(oNI, oRI, oSRI, oGI)); ownedBottles = BottlesOwned(n = ownedBN.toLongOrNull() ?: 0, r = ownedBR.toLongOrNull() ?: 0, sr = ownedBSR.toLongOrNull() ?: 0, ssr = ownedBSSR.toLongOrNull() ?: 0); showCalcDialog = false; if (fromCardDetail) onBack() else if (!isEditing) showMemoryPicker = true }, Modifier.weight(1f)) { Text("Отмена") }; Button(onClick = { ownedCrystals = ownedCrystals + (stella to CrystalOwned(oNI, oRI, oSRI, oGI)); ownedBottles = BottlesOwned(n = ownedBN.toLongOrNull() ?: 0, r = ownedBR.toLongOrNull() ?: 0, sr = ownedBSR.toLongOrNull() ?: 0, ssr = ownedBSSR.toLongOrNull() ?: 0); scope.launch { if (isEditing && editingPlanId != null) upgradeRepository.updatePlan(editingPlanId!!, fromLevel, toLevel) else upgradeRepository.addPlan(UpgradePlanEntity(memoryPageName = mem.pageName, fromLevel = fromLevel, toLevel = toLevel)); plans = upgradeRepository.getAllPlans(); showCalcDialog = false } }, Modifier.weight(1f)) { Text(if (isEditing) "Завершить" else "Добавить") } } }
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("С уровня")
                            Box(Modifier.size(48.dp).levelStepperClickable { shiftFrom(1) }, contentAlignment = Alignment.Center) { Icon(Icons.Default.KeyboardArrowUp, "Увеличить") }
                            Text("$fromLevel", style = MaterialTheme.typography.headlineMedium)
                            Box(Modifier.size(48.dp).levelStepperClickable { shiftFrom(-1) }, contentAlignment = Alignment.Center) { Icon(Icons.Default.KeyboardArrowDown, "Уменьшить") }
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("До уровня")
                            Box(Modifier.size(48.dp).levelStepperClickable { shiftTo(1) }, contentAlignment = Alignment.Center) { Icon(Icons.Default.KeyboardArrowUp, "Увеличить") }
                            Text("$toLevel", style = MaterialTheme.typography.headlineMedium)
                            Box(Modifier.size(48.dp).levelStepperClickable { shiftTo(-1) }, contentAlignment = Alignment.Center) { Icon(Icons.Default.KeyboardArrowDown, "Уменьшить") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { OutlinedButton(onClick = { fromLevel = 0; toLevel = 10 }, Modifier.weight(1f)) { Text("Сброс") }; Button(onClick = { toLevel = 80 }, Modifier.weight(1f)) { Text("Max lvl") } }
                    Spacer(Modifier.height(12.dp)); HorizontalDivider(); Spacer(Modifier.height(8.dp))
                    Text("Нужно:", style = MaterialTheme.typography.titleSmall)
                    if (tN > 0L) Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("crystal_n_${stella.lowercase()}", imageLoader, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("N-кристаллы: ${formatNumber(tN)}") }
                    if (tR > 0L) Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("crystal_r_${stella.lowercase()}", imageLoader, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("R-кристаллы: ${formatNumber(tR)}") }
                    if (tSR > 0L) Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("crystal_sr_${stella.lowercase()}", imageLoader, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("SR-кристаллы: ${formatNumber(tSR)}") }
                    Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("gold", imageLoader, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("Золото: ${formatNumber(tG)}") }
                    if (tExp > 0L) Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("exp_bottle_sr", imageLoader, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("Опыт: ${formatNumber(tExp)}") }
                    if (awakeningHeart != null) Row(verticalAlignment = Alignment.CenterVertically) { IconWithFallback("awakening_heart_${awakeningHeart.lowercase()}", imageLoader, Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("Сердце пробуждения: $awakeningHeart") }
                    Spacer(Modifier.height(8.dp)); HorizontalDivider(); Spacer(Modifier.height(8.dp))
                    Text("Есть в наличии:", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(ownedN, { ownedN = it.cappedDigits() }, label = { Text("N") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(ownedR, { ownedR = it.cappedDigits() }, label = { Text("R") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(ownedSR, { ownedSR = it.cappedDigits() }, label = { Text("SR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Spacer(Modifier.height(4.dp)); OutlinedTextField(ownedGold, { ownedGold = it.cappedDigits(); ownedGoldGlobal = ownedGold }, label = { Text("Золото") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(8.dp)); Text("Бутылки опыта:", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(ownedBN, { ownedBN = it.cappedDigits() }, label = { Text("N") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(ownedBR, { ownedBR = it.cappedDigits() }, label = { Text("R") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(ownedBSR, { ownedBSR = it.cappedDigits() }, label = { Text("SR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(ownedBSSR, { ownedBSSR = it.cappedDigits() }, label = { Text("SSR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Ещё нужно:", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("N: ${formatNumber((tN - oNI).coerceAtLeast(0))}"); Text("R: ${formatNumber((tR - oRI).coerceAtLeast(0))}"); Text("SR: ${formatNumber((tSR - oSRI).coerceAtLeast(0))}"); Text("Золото: ${formatNumber((tG - oGI).coerceAtLeast(0))}")
                    if (tExp > 0L) Text("Опыт: ${formatNumber((tExp - oExp).coerceAtLeast(0))}")
                }
            }
        }
    }
}

data class CrystalOwned(val n: Long = 0, val r: Long = 0, val sr: Long = 0, val gold: Long = 0)

// Бутылки опыта (Bottle of Wishes): N = 10, R = 50, SR = 250, SSR = 1000 опыта
const val BOTTLE_EXP_N = 10L
const val BOTTLE_EXP_R = 50L
const val BOTTLE_EXP_SR = 250L
const val BOTTLE_EXP_SSR = 1000L

data class BottlesOwned(val n: Long = 0, val r: Long = 0, val sr: Long = 0, val ssr: Long = 0) {
    val expTotal: Long get() = n * BOTTLE_EXP_N + r * BOTTLE_EXP_R + sr * BOTTLE_EXP_SR + ssr * BOTTLE_EXP_SSR
}

/** Сколько бутылок каждого вида покрывает exp: жадно от старших к младшим */
fun bottlesForExp(exp: Long): BottlesOwned {
    var rest = exp.coerceAtLeast(0)
    val ssr = rest / BOTTLE_EXP_SSR; rest -= ssr * BOTTLE_EXP_SSR
    val sr = rest / BOTTLE_EXP_SR; rest -= sr * BOTTLE_EXP_SR
    val r = rest / BOTTLE_EXP_R; rest -= r * BOTTLE_EXP_R
    val n = rest / BOTTLE_EXP_N
    return BottlesOwned(n, r, sr, ssr)
}

fun BottlesOwned.toData() = BottlesOwnedData(n, r, sr, ssr)
fun BottlesOwnedData.toUi() = BottlesOwned(n, r, sr, ssr)

/**
 * Тап = один вызов onStep(1); пока палец удерживается, вызовы повторяются
 * с нарастающей скоростью, а шаг растёт: сначала по 1 уровню, затем по 5
 * и по 10 (как раньше прыгало за одно нажатие).
 */
fun Modifier.levelStepperClickable(onStep: (Int) -> Unit): Modifier = composed {
    val currentOnStep by rememberUpdatedState(onStep)
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            currentOnStep(1)
            var delayMs = 400L
            var heldMs = 0L
            while (true) {
                // null -- вышло время (палец ещё нажат), true -- палец отпущен
                val released = withTimeoutOrNull(delayMs) {
                    waitForUpOrCancellation()
                    true
                }
                if (released != null) break
                heldMs += delayMs
                val step = when {
                    heldMs < 1500 -> 1
                    heldMs < 3000 -> 5
                    else -> 10
                }
                currentOnStep(step)
                delayMs = (delayMs * 0.8f).toLong().coerceAtLeast(50L)
            }
        }
    }
}