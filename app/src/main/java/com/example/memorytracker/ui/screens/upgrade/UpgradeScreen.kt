package com.example.memorytracker.ui.screens.upgrade

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.local.entity.MemoryEntity
import com.example.memorytracker.data.local.entity.UpgradePlanEntity
import com.example.memorytracker.data.repository.MemoryRepository
import com.example.memorytracker.data.repository.UpgradeRepository
import com.example.memorytracker.util.createImageLoader
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.MoreVert
import kotlinx.coroutines.flow.first
import androidx.compose.ui.platform.LocalConfiguration

fun formatNumber(n: Long): String = NumberFormat.getNumberInstance(Locale.getDefault()).format(n)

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
    var showCrystalEditor by remember { mutableStateOf(false) }

    var ownedGoldGlobal by remember { mutableStateOf("") }
    var ownedCrystals by remember { mutableStateOf<Map<String, CrystalOwned>>(emptyMap()) }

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
    }

    LaunchedEffect(Unit) {
        AppModule.upgradeRepository.refreshCosts()
        costsVersion++ // пересчитать "Нужно" после загрузки таблицы затрат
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
        .sortedBy { it.pageName in planPageNames }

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

            LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredPlans.size) { index ->
                    val plan = filteredPlans[index]; val memory = allMemories.find { it.pageName == plan.memoryPageName }
                    if (memory != null) {
                        Card(modifier = Modifier.fillMaxWidth().clickable { selectedMemory = memory; fromLevel = plan.fromLevel; toLevel = plan.toLevel; isEditing = true; editingPlanId = plan.id; fromCardDetail = false; showCalcDialog = true }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                SubcomposeAsyncImage(
                                    model = "file://${context.filesDir}/icons/cards/${memory.iconArt}",
                                    contentDescription = null,
                                    imageLoader = imageLoader,
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Fit,
                                    loading = {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Text(AppModule.memoryRepository.getEmojiForCharacter(memory.featuredCharacter),
                                                style = MaterialTheme.typography.headlineSmall)
                                        }
                                    },
                                    error = {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Text(AppModule.memoryRepository.getEmojiForCharacter(memory.featuredCharacter),
                                                style = MaterialTheme.typography.headlineSmall)
                                        }
                                    }
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("stellactrum_${memory.stellactrumType.lowercase()}"), null, imageLoader, Modifier.size(14.dp), error = { Text("●") })
                                        SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("rarity_${memory.rarity}"), null, imageLoader, Modifier.size(20.dp), error = { Text("★") })
                                        SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("position_${memory.slotType.lowercase()}"), null, imageLoader, Modifier.size(14.dp), error = { Text("◉") })
                                    }
                                    Text(memory.name, style = MaterialTheme.typography.bodyMedium)
                                    Text("${plan.fromLevel} → ${plan.toLevel}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { scope.launch { upgradeRepository.removePlan(plan); plans = upgradeRepository.getAllPlans() } }) { Icon(Icons.Default.Close, "Удалить") }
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

    if (showCrystalEditor) {
        var editGold by remember { mutableStateOf(ownedGoldGlobal) }
        val editCrystals = remember { mutableStateMapOf<String, CrystalOwned>() }
        LaunchedEffect(showCrystalEditor) { editGold = ownedGoldGlobal; editCrystals.clear(); editCrystals.putAll(ownedCrystals) }

        Dialog(onDismissRequest = { showCrystalEditor = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Scaffold(
                topBar = { TopAppBar(title = { Text("Мои ресурсы") }, navigationIcon = { IconButton(onClick = { showCrystalEditor = false }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } }) },
                bottomBar = { Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(16.dp)) { OutlinedButton(onClick = { showCrystalEditor = false }, Modifier.weight(1f)) { Text("Отмена") }; Button(onClick = {
                    ownedGoldGlobal = editGold
                    ownedCrystals = editCrystals.mapValues { (_, v) -> CrystalOwned(n = v.n, r = v.r, sr = v.sr) }.toMap()
                    scope.launch {
                        AppModule.upgradePreferences.setGold(editGold)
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
                    Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("gold"), null, imageLoader, Modifier.size(24.dp), error = { Text("🪙") }); Spacer(Modifier.width(8.dp)); Text("Золото:", style = MaterialTheme.typography.titleSmall) }
                    OutlinedTextField(value = editGold, onValueChange = { editGold = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(16.dp))
                    stellactrums.forEach { stella ->
                        if (stella != "Все") {
                            val cur = editCrystals[stella] ?: CrystalOwned()
                            Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("stellactrum_${stella.lowercase()}"), null, imageLoader, Modifier.size(24.dp), error = { Text("●") }); Spacer(Modifier.width(8.dp)); Text("Цвет $stella:", style = MaterialTheme.typography.titleSmall) }
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = if (cur.n == 0L) "" else cur.n.toString(), onValueChange = { editCrystals[stella] = CrystalOwned(n = it.toLongOrNull() ?: 0, r = cur.r, sr = cur.sr, gold = cur.gold) }, label = { Text("N") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = if (cur.r == 0L) "" else cur.r.toString(), onValueChange = { editCrystals[stella] = CrystalOwned(n = cur.n, r = it.toLongOrNull() ?: 0, sr = cur.sr, gold = cur.gold) }, label = { Text("R") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = if (cur.sr == 0L) "" else cur.sr.toString(), onValueChange = { editCrystals[stella] = CrystalOwned(n = cur.n, r = cur.r, sr = it.toLongOrNull() ?: 0, gold = cur.gold) }, label = { Text("SR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }

    if (showInfo) {
        AlertDialog(onDismissRequest = { showInfo = false }, title = { Text("Как пользоваться") }, text = { Text("1. Нажмите «+», чтобы добавить карту в план прокачки.\n\n2. Укажите уровни «С» и «До».\n\n3. Введите количество имеющихся материалов.\n\n4. Кнопка «Итог» покажет сводку нужных ресурсов.\n\n5. Кнопка «Ресурсы» позволит вам записать запас ваших материалов.") }, confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Понятно") } })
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
                    totalExp += costs.sumOf { it.exp }
                    costs.mapNotNull { it.heart }.forEach { h -> heartsNeeded[h] = (heartsNeeded[h] ?: 0) + 1 }
                }
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Text("Необходимые ресурсы на все активные планы:", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    summaryByColor.forEach { (stella, needed) ->
                        val on = ownedCrystals[stella]?.n ?: 0; val or = ownedCrystals[stella]?.r ?: 0; val osr = ownedCrystals[stella]?.sr ?: 0
                        Text("Цвет $stella:", style = MaterialTheme.typography.titleSmall)
                        if (needed.n > 0L) Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("crystal_n_${stella.lowercase()}"), null, imageLoader, Modifier.size(20.dp), error = { Text("💎") }); Spacer(Modifier.width(4.dp)); Text("N: нужно ${formatNumber(needed.n)}, осталось ${formatNumber((needed.n - on).coerceAtLeast(0))}") }
                        if (needed.r > 0L) Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("crystal_r_${stella.lowercase()}"), null, imageLoader, Modifier.size(20.dp), error = { Text("💎") }); Spacer(Modifier.width(4.dp)); Text("R: нужно ${formatNumber(needed.r)}, осталось ${formatNumber((needed.r - or).coerceAtLeast(0))}") }
                        if (needed.sr > 0L) Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("crystal_sr_${stella.lowercase()}"), null, imageLoader, Modifier.size(20.dp), error = { Text("💎") }); Spacer(Modifier.width(4.dp)); Text("SR: нужно ${formatNumber(needed.sr)}, осталось ${formatNumber((needed.sr - osr).coerceAtLeast(0))}") }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    val totalGoldNeeded = summaryByColor.values.sumOf { it.gold }
                    val totalGoldOwned = ownedGoldGlobal.toLongOrNull() ?: 0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("gold"), null, imageLoader, Modifier.size(20.dp), error = { Text("🪙") })
                        Spacer(Modifier.width(4.dp))
                        Text("Золото: нужно ${formatNumber(totalGoldNeeded)}, осталось ${formatNumber((totalGoldNeeded - totalGoldOwned).coerceAtLeast(0))}")
                    }
                    if (totalExp > 0L) Row(verticalAlignment = Alignment.CenterVertically) {
                        SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("exp_bottle_sr"), null, imageLoader, Modifier.size(20.dp), error = { Text("🧪") })
                        Spacer(Modifier.width(4.dp))
                        Text("Опыт: ${formatNumber(totalExp)}")
                    }
                    heartsNeeded.forEach { (heart, count) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("awakening_heart_${heart.lowercase()}"), null, imageLoader, Modifier.size(20.dp), error = { Text("💠") })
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
                                Icon(Icons.Default.MoreVert, "Фильтры")
                            }
                        }
                    }

                    AnimatedVisibility(visible = showPickerFilters) {
                        Column {
                            Text("Персонаж", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 16.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) { items(characters) { char -> FilterChip(selected = filterCharacter == char, onClick = { filterCharacter = char }, label = { Text(char) }, modifier = Modifier.padding(horizontal = 4.dp)) } }
                            Text("Редкость", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 16.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) { items(rarities) { rarity -> FilterChip(selected = filterRarity == rarity, onClick = { filterRarity = rarity }, label = { if (rarity == "Все") Text("Все") else SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("rarity_${rarity}"), null, imageLoader, Modifier.size(24.dp), error = { Text("★") }) }, modifier = Modifier.padding(horizontal = 4.dp)) } }
                            Text("Стеллактрум", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 16.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) { items(stellactrums) { stella -> FilterChip(selected = filterStellactrum == stella, onClick = { filterStellactrum = stella }, label = { if (stella == "Все") Text("Все") else Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("stellactrum_${stella.lowercase()}"), null, imageLoader, Modifier.size(16.dp), error = { Text("●") }); Spacer(Modifier.width(4.dp)); Text(stella) } }, modifier = Modifier.padding(horizontal = 4.dp)) } }
                            Text("Слот", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 16.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) { items(slots) { slot -> FilterChip(selected = filterSlot == slot, onClick = { filterSlot = slot }, label = { if (slot == "Все") Text("Все") else Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("position_${slot.lowercase()}"), null, imageLoader, Modifier.size(16.dp), error = { Text("◉") }); Spacer(Modifier.width(4.dp)); Text(slot) } }, modifier = Modifier.padding(horizontal = 4.dp)) } }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    val pickerWidth = LocalConfiguration.current.screenWidthDp
                    val minCardWidthDp = 120f
                    val pickerColumns = (pickerWidth / minCardWidthDp).toInt().coerceIn(2, 8)

                    LazyVerticalGrid(columns = GridCells.Fixed(pickerColumns), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredMemories.size) { index ->
                            val memory = filteredMemories[index]; val alreadyPlanned = memory.pageName in planPageNames; val isSelected = selectedMemory?.pageName == memory.pageName
                            val emoji = AppModule.memoryRepository.getEmojiForCharacter(memory.featuredCharacter)
                            Card(modifier = Modifier.fillMaxWidth().aspectRatio(0.7f).alpha(if (alreadyPlanned) 0.4f else 1f).clickable(enabled = !alreadyPlanned) { selectedMemory = memory }, colors = CardDefaults.cardColors(containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                                Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                                    SubcomposeAsyncImage(
                                        model = "file://${context.filesDir}/icons/cards/${memory.iconArt}",
                                        contentDescription = memory.name,
                                        imageLoader = imageLoader,
                                        modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).align(Alignment.TopCenter),
                                        contentScale = ContentScale.Fit,
                                        loading = { Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { Text(emoji, style = MaterialTheme.typography.headlineLarge) } },
                                        error = { Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { Text(emoji, style = MaterialTheme.typography.headlineLarge) } }
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)) {
                                        SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("stellactrum_${memory.stellactrumType.lowercase()}"), null, imageLoader, Modifier.size(16.dp), error = { Text("●") })
                                        SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("rarity_${memory.rarity}"), null, imageLoader, Modifier.size(48.dp), error = { Text("★") })
                                        SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("position_${memory.slotType.lowercase()}"), null, imageLoader, Modifier.size(16.dp), error = { Text("◉") })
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
        var ownedGold by remember { mutableStateOf(ownedGoldGlobal) }

        val costs = upgradeRepository.calculateCosts(mem.rarity, fromLevel, toLevel)
        val costsState = costsVersion // перечитываем таблицу после её загрузки из API
        val tN = costs.sumOf { it.n.toLong() }; val tR = costs.sumOf { it.r.toLong() }; val tSR = costs.sumOf { it.sr.toLong() }; val tG = costs.sumOf { it.gold.toLong() }
        val tExp = costs.sumOf { it.exp }
        val awakeningHeart = costs.mapNotNull { it.heart }.firstOrNull()
        val oNI = ownedN.toLongOrNull() ?: 0; val oRI = ownedR.toLongOrNull() ?: 0; val oSRI = ownedSR.toLongOrNull() ?: 0; val oGI = ownedGold.toLongOrNull() ?: 0

        Dialog(onDismissRequest = { ownedCrystals = ownedCrystals + (stella to CrystalOwned(oNI, oRI, oSRI, oGI)); showCalcDialog = false; if (fromCardDetail) onBack() else if (!isEditing) showMemoryPicker = true }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Scaffold(
                topBar = { TopAppBar(title = { Text(mem.name) }, navigationIcon = { IconButton(onClick = { ownedCrystals = ownedCrystals + (stella to CrystalOwned(oNI, oRI, oSRI, oGI)); showCalcDialog = false; if (fromCardDetail) onBack() else if (!isEditing) showMemoryPicker = true }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } }) },
                bottomBar = { Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(16.dp)) { OutlinedButton(onClick = { ownedCrystals = ownedCrystals + (stella to CrystalOwned(oNI, oRI, oSRI, oGI)); showCalcDialog = false; if (fromCardDetail) onBack() else if (!isEditing) showMemoryPicker = true }, Modifier.weight(1f)) { Text("Отмена") }; Button(onClick = { ownedCrystals = ownedCrystals + (stella to CrystalOwned(oNI, oRI, oSRI, oGI)); scope.launch { if (isEditing && editingPlanId != null) upgradeRepository.updatePlan(editingPlanId!!, fromLevel, toLevel) else upgradeRepository.addPlan(UpgradePlanEntity(memoryPageName = mem.pageName, fromLevel = fromLevel, toLevel = toLevel)); plans = upgradeRepository.getAllPlans(); showCalcDialog = false } }, Modifier.weight(1f)) { Text(if (isEditing) "Завершить" else "Добавить") } } }
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Text("С уровня"); IconButton(onClick = { fromLevel = (fromLevel + 10).coerceAtMost(70); if (toLevel <= fromLevel) toLevel = (fromLevel + 10).coerceAtMost(80) }) { Icon(Icons.Default.KeyboardArrowUp, "↑") }; Text("$fromLevel", style = MaterialTheme.typography.headlineMedium); IconButton(onClick = { fromLevel = (fromLevel - 10).coerceAtLeast(0) }) { Icon(Icons.Default.KeyboardArrowDown, "↓") } }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Text("До уровня"); IconButton(onClick = { toLevel = (toLevel + 10).coerceAtMost(80) }) { Icon(Icons.Default.KeyboardArrowUp, "↑") }; Text("$toLevel", style = MaterialTheme.typography.headlineMedium); IconButton(onClick = { toLevel = (toLevel - 10).coerceAtLeast(10); if (toLevel <= fromLevel) toLevel = (fromLevel + 10).coerceAtMost(80) }) { Icon(Icons.Default.KeyboardArrowDown, "↓") } }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { OutlinedButton(onClick = { fromLevel = 0; toLevel = 10 }, Modifier.weight(1f)) { Text("Сброс") }; Button(onClick = { toLevel = 80 }, Modifier.weight(1f)) { Text("Max lvl") } }
                    Spacer(Modifier.height(12.dp)); HorizontalDivider(); Spacer(Modifier.height(8.dp))
                    Text("Нужно:", style = MaterialTheme.typography.titleSmall)
                    if (tN > 0L) Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("crystal_n_${stella.lowercase()}"), null, imageLoader, Modifier.size(20.dp), error = { Text("💎") }); Spacer(Modifier.width(4.dp)); Text("N-кристаллы: ${formatNumber(tN)}") }
                    if (tR > 0L) Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("crystal_r_${stella.lowercase()}"), null, imageLoader, Modifier.size(20.dp), error = { Text("💎") }); Spacer(Modifier.width(4.dp)); Text("R-кристаллы: ${formatNumber(tR)}") }
                    if (tSR > 0L) Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("crystal_sr_${stella.lowercase()}"), null, imageLoader, Modifier.size(20.dp), error = { Text("💎") }); Spacer(Modifier.width(4.dp)); Text("SR-кристаллы: ${formatNumber(tSR)}") }
                    Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("gold"), null, imageLoader, Modifier.size(20.dp), error = { Text("🪙") }); Spacer(Modifier.width(4.dp)); Text("Золото: ${formatNumber(tG)}") }
                    if (tExp > 0L) Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("exp_bottle_sr"), null, imageLoader, Modifier.size(20.dp), error = { Text("🧪") }); Spacer(Modifier.width(4.dp)); Text("Опыт: ${formatNumber(tExp)}") }
                    if (awakeningHeart != null) Row(verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = AppModule.iconRepository.iconUrl("awakening_heart_${awakeningHeart.lowercase()}"), null, imageLoader, Modifier.size(20.dp), error = { Text("💠") }); Spacer(Modifier.width(4.dp)); Text("Сердце пробуждения: $awakeningHeart") }
                    Spacer(Modifier.height(8.dp)); HorizontalDivider(); Spacer(Modifier.height(8.dp))
                    Text("Есть в наличии:", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(ownedN, { ownedN = it }, label = { Text("N-кристаллы") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(4.dp)); OutlinedTextField(ownedR, { ownedR = it }, label = { Text("R-кристаллы") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(4.dp)); OutlinedTextField(ownedSR, { ownedSR = it }, label = { Text("SR-кристаллы") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(4.dp)); OutlinedTextField(ownedGold, { ownedGold = it; ownedGoldGlobal = it }, label = { Text("Золото") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    Text("Ещё нужно:", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("N: ${formatNumber((tN - oNI).coerceAtLeast(0))}"); Text("R: ${formatNumber((tR - oRI).coerceAtLeast(0))}"); Text("SR: ${formatNumber((tSR - oSRI).coerceAtLeast(0))}"); Text("Золото: ${formatNumber((tG - oGI).coerceAtLeast(0))}")
                }
            }
        }
    }
}

data class CrystalOwned(val n: Long = 0, val r: Long = 0, val sr: Long = 0, val gold: Long = 0)