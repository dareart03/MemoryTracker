package com.example.memorytracker.ui.screens.ocr

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.memorytracker.AppModule
import com.example.memorytracker.data.local.entity.OcrScanRowEntity
import com.example.memorytracker.data.local.entity.ScanRowStatus
import com.example.memorytracker.data.ocr.WishHistoryParser
import com.example.memorytracker.data.ocr.WishHistoryParser.RawBlock
import com.example.memorytracker.ocr.CaptureState
import com.example.memorytracker.ocr.CaptureStateBus
import com.example.memorytracker.ocr.OcrCaptureService
import com.example.memorytracker.ocr.OcrServiceMode
import com.example.memorytracker.ocr.OcrTextRecognizer
import com.example.memorytracker.ocr.ServiceStateBus
import kotlinx.coroutines.launch

/**
 * Экран OCR по макетам F2 (туториал, пока область не настроена) и
 * F4 (управление, когда настроена). Сканирование -- кнопкой поверх игры
 * или действием из уведомления; результаты сканов текущей сессии
 * накапливаются здесь до сохранения в базу.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val state by CaptureStateBus.state.collectAsState()
    val serviceMode by ServiceStateBus.mode.collectAsState()
    val region by AppModule.ocrPreferences.regionFlow.collectAsState(initial = null)
    val showFab by AppModule.ocrPreferences.showFabFlow.collectAsState(initial = true)

    var blocks by remember { mutableStateOf<List<OcrTextRecognizer.OcrBlock>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var recognizedFor by remember { mutableStateOf(0) }
    var recognizing by remember { mutableStateOf(false) }

    // Диагностика последнего кадра: что распозналось как баннер и
    // загружена ли таблица баннеров (без неё имя не с чем сопоставить)
    var lastParsedBanner by remember { mutableStateOf<String?>(null) }
    var scanParsed by remember { mutableStateOf(false) }
    var bannerCount by remember { mutableStateOf(-1) }

    // Сессия сканирования: все захваты до сохранения складываются в неё
    var sessionId by remember { mutableStateOf<Long?>(null) }
    var sessionRows by remember { mutableStateOf<List<OcrScanRowEntity>>(emptyList()) }
    var commitMessage by remember { mutableStateOf<String?>(null) }
    var cardNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    // Режим правки: тап по строке открывает выбор карточки
    var editMode by remember { mutableStateOf(false) }
    var editingRow by remember { mutableStateOf<OcrScanRowEntity?>(null) }
    val scope = rememberCoroutineScope()

    /** Какой старт сервиса запросим после выдачи разрешений. */
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var showOverlayRationale by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cardNames = AppModule.memoryRepository.getAllFromDatabase()
            .associate { it.pageName to it.name }
        bannerCount = AppModule.bannerRepository.getAll().size

        // Восстанавливаем открытую сессию: сканы по FAB сохраняются в базу
        // сразу, даже если экран при этом пересоздавался (выход через
        // «Завершить OCR» возвращает сюда же, и результаты на месте)
        val sid = AppModule.ocrScanRepository.ensureOpenSession()
        val rows = AppModule.ocrScanRepository.sessionRows(sid)
        if (rows.isNotEmpty()) {
            sessionId = sid
            sessionRows = rows
        }
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val action = pendingAction
        pendingAction = null
        val data = result.data
        if (action != null && result.resultCode == Activity.RESULT_OK && data != null) {
            val intent = Intent(context, OcrCaptureService::class.java).apply {
                this.action = action
                putExtra(OcrCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(OcrCaptureService.EXTRA_DATA, data)
            }
            ContextCompat.startForegroundService(context, intent)
        } else {
            error = "Разрешение на запись экрана не выдано"
        }
    }

    val overlayLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* результат проверяем по возвращении на экран -- кнопку жмут повторно */ }

    /** Системный экран разрешения наложения. Часть прошивок (Huawei и др.)
     *  игнорирует прямую ссылку на приложение и открывает общий список --
     *  пробуем несколько известных вариантов по убыванию прямоты. */
    fun openOverlaySettings() {
        val packageUri = Uri.parse("package:${context.packageName}")
        val direct = Intent().apply {
            component = ComponentName(
                "com.android.settings",
                "com.android.settings.Settings\$AppDrawOverlaySettingsActivity"
            )
            data = packageUri
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(direct)
            return
        } catch (_: Exception) {
        }
        try {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri)
            )
            return
        } catch (_: Exception) {
        }
        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
    }

    fun continueStartAfterPermissions() {
        val action = pendingAction ?: return
        if (!Settings.canDrawOverlays(context)) {
            showOverlayRationale = true
            return
        }
        val manager = context.getSystemService(MediaProjectionManager::class.java)
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { // показ уведомления -- необязателен для работы, продолжаем в любом случае
        continueStartAfterPermissions()
    }

    fun startWithPermissions(action: String) {
        pendingAction = action
        error = null
        // Без POST_NOTIFICATIONS (API 33+) уведомление сервиса не покажется
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        continueStartAfterPermissions()
    }

    LaunchedEffect(state) {
        val s = state
        if (s is CaptureState.Ready && recognizedFor != s.hashCode()) {
            recognizedFor = s.hashCode()
            recognizing = true
            runCatching { AppModule.ocrTextRecognizer.recognize(s.bitmap) }
                .onSuccess { blocks = it }
                .onFailure {
                    error = it.message ?: "Ошибка распознавания"
                    recognizing = false
                }

            val history = WishHistoryParser.parse(
                blocks.map {
                    RawBlock(it.text, it.box.left, it.box.top, it.box.width(), it.box.height())
                }
            )
            lastParsedBanner = history.bannerName
            scanParsed = true
            if (history.rows.isNotEmpty()) {
                val sid = sessionId ?: AppModule.ocrScanRepository.ensureOpenSession()
                    .also { sessionId = it }
                AppModule.ocrScanRepository.addParsedScan(sid, history)
                sessionRows = AppModule.ocrScanRepository.sessionRows(sid)
                commitMessage = null
            }
            recognizing = false
        }
        if (s is CaptureState.Failed) {
            recognizing = false
            error = s.message
        }
    }

    if (showOverlayRationale) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showOverlayRationale = false },
            title = { Text("Требуется разрешение") },
            text = {
                Text(
                    "Чтобы показывать кнопку сканирования поверх игры, " +
                        "приложению нужно разрешение «отображение поверх других приложений». " +
                        "На некоторых прошивках откроется список приложений -- " +
                        "найдите в нём MemoryTracker через поиск сверху."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showOverlayRationale = false
                    openOverlaySettings()
                }) { Text("Разрешить") }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayRationale = false }) { Text("Запретить") }
            }
        )
    }

    // ---------- Диалог редактирования строки (редкость/карточка/дата) ----------
    editingRow?.let { row ->
        var raritySel by remember(row.id) { mutableStateOf(row.rarity) }
        var cardSel by remember(row.id) { mutableStateOf(row.cardPageName) }
        // Только валидное время; сырой мусор OCR (невидимые символы без цифр)
        // не подставляем -- иначе поле выглядит пустым, а ошибка горит
        var dateText by remember(row.id) {
            mutableStateOf(row.timeCanonical ?: "")
        }
        var query by remember(row.id) { mutableStateOf("") }
        val filtered = cardNames.entries
            .filter {
                query.isBlank() || it.value.contains(query, ignoreCase = true)
            }
            .sortedBy { it.value }
        val dateCanonical = com.example.memorytracker.data.ocr.OcrParsers.parseGameTime(dateText)

        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editingRow = null },
            title = { Text("Редактирование строки") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Распознано: ${row.cardNameRaw.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Text("Редкость", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("3", "4", "5").forEach { r ->
                            androidx.compose.material3.FilterChip(
                                selected = raritySel == r,
                                onClick = { raritySel = r },
                                label = { Text("$r★") }
                            )
                        }
                    }

                    Text("Карточка", style = MaterialTheme.typography.labelSmall)
                    Text(
                        cardSel?.let { cardNames[it] ?: it } ?: "не выбрана",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Поиск карточки") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(
                        Modifier
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        filtered.forEach { (pageName, name) ->
                            TextButton(
                                onClick = {
                                    cardSel = pageName
                                    query = name
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(name, modifier = Modifier.fillMaxWidth())
                            }
                        }
                        if (filtered.isEmpty()) {
                            Text("Ничего не найдено",
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Text("Дата и время", style = MaterialTheme.typography.labelSmall)
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { new ->
                            dateText = com.example.memorytracker.data.ocr.OcrParsers
                                .maskDateTimeInput(dateText, new)
                        },
                        label = { Text("Дата и время") },
                        placeholder = { Text("____-__-__ __:__:__") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        // Неполный ввод -- не ошибка: заполнен слот или нет,
                        // видно по маске. Ошибка только когда все слоты
                        // заполнены, а даты такой не существует.
                        isError = dateText.length == 19 && dateCanonical == null,
                        supportingText = if (dateText.length == 19 && dateCanonical == null) {
                            {
                                Text("Такой даты не существует -- проверьте цифры")
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val sid = sessionId
                    scope.launch {
                        if (sid != null) {
                            AppModule.ocrScanRepository.updateRow(
                                sessionId = sid,
                                rowId = row.id,
                                rarity = raritySel,
                                cardPageName = cardSel,
                                timeRaw = dateText,
                                timeCanonical = dateCanonical
                            )
                            sessionRows = AppModule.ocrScanRepository.sessionRows(sid)
                        }
                    }
                    editingRow = null
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { editingRow = null }) { Text("Отмена") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("OCR") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ---------- F2: туториал настройки области ----------
            if (region == null) {
                Text("Подготовка к настройке области", style = MaterialTheme.typography.titleMedium)
                Text(
                    "1. Заранее откройте игру, перейдите в раздел «История» и оставьте её " +
                        "открытой в списке последних приложений — во время выделения области " +
                        "можно будет мгновенно вернуться в игру двойным тапом по её иконке.\n" +
                        "2. Нажмите «Начать настройку», затем разрешите «отображение поверх " +
                        "других приложений» и запись экрана.\n" +
                        "3. Когда появится рамка, переключитесь в игру и выделите область " +
                        "по примеру ниже: название баннера, вся таблица (Type · Name · Time) " +
                        "и номер страницы внизу. Нажмите «Готово».",
                    style = MaterialTheme.typography.bodyMedium
                )
                Image(
                    painter = androidx.compose.ui.res.painterResource(id = com.example.memorytracker.R.drawable.ocr_region_example),
                    contentDescription = "Пример области захвата",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                )
                Button(
                    onClick = { startWithPermissions(OcrCaptureService.ACTION_START_SETUP) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Начать настройку")
                }
            } else {
                // ---------- F4: управление ----------
                Text("OCR настроен ✓", style = MaterialTheme.typography.titleMedium)
                Text(
                    when (serviceMode) {
                        OcrServiceMode.REGION_SETUP -> "Выделите область в игре и нажмите «Готово»"
                        OcrServiceMode.ACTIVE -> "Сканирование активно: тап по кнопке поверх игры — скан, долгое нажатие — завершить OCR"
                        OcrServiceMode.STOPPED -> "Сканирование остановлено"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )

                if (serviceMode != OcrServiceMode.ACTIVE) {
                    Button(
                        onClick = { startWithPermissions(OcrCaptureService.ACTION_START_SCANNING) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Начать считывание")
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Кнопка поверх игры", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = showFab,
                        onCheckedChange = { scope.launch { AppModule.ocrPreferences.setShowFab(it) } }
                    )
                }

                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        context.startService(
                            Intent(context, OcrCaptureService::class.java)
                                .setAction(OcrCaptureService.ACTION_STOP)
                        )
                        scope.launch { AppModule.ocrPreferences.clearRegion() }
                        sessionRows = emptyList()
                        sessionId = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Сбросить область распознавания", color = MaterialTheme.colorScheme.error)
                }
            }

            if (recognizing) {
                Text("Распознавание текста…", style = MaterialTheme.typography.bodyMedium)
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            val ready = state as? CaptureState.Ready
            if (ready != null) {
                Image(
                    bitmap = ready.bitmap.asImageBitmap(),
                    contentDescription = "Захваченный кадр",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                )
            }

            if (scanParsed) {
                Text(
                    "Баннер на кадре: " +
                        (lastParsedBanner?.let { "«$it»" } ?: "не найден") +
                        " · баннеров в базе: $bannerCount",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (bannerCount == 0) {
                    Text(
                        "Таблица баннеров пуста — проверьте интернет и перезапустите " +
                            "приложение, иначе названия баннеров не с чем сопоставить.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (sessionRows.isNotEmpty()) {
                val newCount = sessionRows.count { it.status == ScanRowStatus.NEW }
                val existingCount = sessionRows.count { it.status == ScanRowStatus.EXISTING }
                val problemCount = sessionRows.count {
                    it.status == ScanRowStatus.NAME_UNMATCHED || it.status == ScanRowStatus.TIME_INVALID
                }
                // Сколько записей в базе можно починить: строка совпала
                // с существующей записью и несёт распознанный баннер
                val backfillable = sessionRows.count {
                    it.status == ScanRowStatus.EXISTING && !it.bannerName.isNullOrBlank()
                }
                Text(
                    "Сессия: ${sessionRows.size} строк · новых: $newCount · в базе: $existingCount · проблем: $problemCount",
                    style = MaterialTheme.typography.titleSmall
                )

                val noBannerCount = sessionRows.count { it.bannerName.isNullOrBlank() }
                if (noBannerCount > 0) {
                    Text(
                        "⚠ У $noBannerCount строк не определён баннер — в счётчике они попадут " +
                            "в «Прочее». Проверьте, что рамка захвата включает название баннера " +
                            "над таблицей, и отсканируйте страницы заново: баннер допишется " +
                            "и в уже сохранённые записи.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Column {
                    sessionRows.forEach { row ->
                        val (color, mark) = when (row.status) {
                            ScanRowStatus.NEW ->
                                MaterialTheme.colorScheme.primary to "новая"
                            ScanRowStatus.EXISTING ->
                                MaterialTheme.colorScheme.onSurfaceVariant to "в базе"
                            ScanRowStatus.NAME_UNMATCHED ->
                                MaterialTheme.colorScheme.error to "имя?"
                            ScanRowStatus.TIME_INVALID ->
                                MaterialTheme.colorScheme.error to "время?"
                            ScanRowStatus.PENDING ->
                                MaterialTheme.colorScheme.onSurfaceVariant to "…"
                        }
                        val displayName = row.cardPageName
                            ?.let { cardNames[it] ?: it }
                            ?: row.cardNameRaw.ifBlank { "?" }
                        Text(
                            text = "${row.rarity ?: "?"}★ $displayName" +
                                " · ${row.timeCanonical ?: row.timeRaw} — $mark",
                            color = color,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.clickable(enabled = editMode) { editingRow = row }
                        )
                    }
                }

                if (editMode) {
                    Text(
                        "Тапните строку, чтобы исправить карточку",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                commitMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.primary)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    androidx.compose.material3.Button(
                        onClick = {
                            scope.launch {
                                sessionId?.let { AppModule.ocrScanRepository.discardSession(it) }
                                sessionRows = emptyList()
                                sessionId = null
                                commitMessage = null
                                editMode = false
                            }
                        },
                        enabled = sessionRows.isNotEmpty(),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Сброс")
                    }

                    androidx.compose.material3.OutlinedButton(
                        onClick = { editMode = !editMode },
                        enabled = sessionRows.isNotEmpty()
                    ) {
                        Text(if (editMode) "Готово" else "Редактировать")
                    }
                }

                androidx.compose.material3.Button(
                    onClick = {
                        val sid = sessionId ?: return@Button
                        scope.launch {
                            val result = AppModule.ocrScanRepository.commitSession(sid)
                            commitMessage = buildString {
                                append("Сохранено круток: ${result.inserted}")
                                if (result.bannersBackfilled > 0) {
                                    append(", дописан баннер у ${result.bannersBackfilled} записей")
                                }
                            }
                            sessionRows = AppModule.ocrScanRepository.sessionRows(sid)
                            sessionId = null
                            editMode = false
                        }
                    },
                    enabled = sessionId != null && (newCount > 0 || backfillable > 0),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (newCount > 0) "Сохранить в базу данных ($newCount новых)"
                        else "Дописать баннеры в существующие записи"
                    )
                }
            }
        }
    }
}
