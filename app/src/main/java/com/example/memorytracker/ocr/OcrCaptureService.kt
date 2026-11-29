package com.example.memorytracker.ocr

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.memorytracker.AppModule
import com.example.memorytracker.MainActivity
import com.example.memorytracker.R
import com.example.memorytracker.ocr.overlay.RegionSelectView
import com.example.memorytracker.ocr.overlay.ScanFabView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Длительный OCR-сервис. Режимы (макеты F2→F3→F18):
 *
 *  REGION_SETUP -- поверх игры показывает рамку выделения области.
 *  Визуальный слой (затемнение + рамка + пример) -- НЕ сенсорный: касания
 *  проходят в игру/на рабочий стол. Сенсорны только маленькие окна:
 *  сама рамка (двигать/тянуть) и кнопки «Готово»/«Отмена».
 *
 *  ACTIVE -- держит MediaProjection и показывает плавающую кнопку
 *  (если включена в настройках): тап = мгновенный захват кадра с кропом
 *  по области; долгое нажатие -- меню «Завершить OCR». Остановка --
 *  из уведомления или меню (кадры F5/F18).
 */
class OcrCaptureService : Service() {

    companion object {
        const val ACTION_START_SETUP = "com.example.memorytracker.ocr.START_SETUP"
        const val ACTION_START_SCANNING = "com.example.memorytracker.ocr.START_SCANNING"
        const val ACTION_SCAN_NOW = "com.example.memorytracker.ocr.SCAN_NOW"
        const val ACTION_STOP = "com.example.memorytracker.ocr.STOP"

        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"

        private const val NOTIFICATION_ID = 42
        private const val CHANNEL_ID = "ocr_capture"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureSurfaceReady = false
    private var capturing = false

    private var regionVisualRoot: View? = null
    private var fabView: ScanFabView? = null
    private var fabPending = false
    private var flashView: View? = null
    private var finishPopup: View? = null
    private var mode = OcrServiceMode.STOPPED

    /** Различение "система остановила захват" и нашего stop(). */
    private var stoppedIntentionally = false

    private val windowManager: WindowManager
        get() = getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val prefs: com.example.memorytracker.data.local.OcrPreferences
        get() = AppModule.ocrPreferences

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_SETUP -> {
                releaseProjection()
                begin(intent, OcrServiceMode.REGION_SETUP)
            }
            ACTION_START_SCANNING -> {
                releaseProjection()
                begin(intent, OcrServiceMode.ACTIVE)
            }
            ACTION_SCAN_NOW -> {
                serviceScope.launch { captureAndPublish() }
            }
            ACTION_STOP -> fullStop()
        }
        return START_NOT_STICKY
    }

    private fun begin(intent: Intent, targetMode: OcrServiceMode) {
        createNotificationChannel()

        if (Build.VERSION.SDK_INT >= 34 &&
            ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            CaptureStateBus.publish(CaptureState.Failed("Нет разрешения mediaProjection"))
            fullStop()
            return
        }

        ServiceCompat.startForeground(
            this, NOTIFICATION_ID,
            buildNotification(
                if (targetMode == OcrServiceMode.REGION_SETUP)
                    "Выделите область захвата в игре"
                else "Сканирование работает"
            ),
            foregroundServiceType()
        )

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_DATA)
        }
        val manager = getSystemService(MediaProjectionManager::class.java)
        val mediaProjection = data?.let { manager.getMediaProjection(resultCode, it) }
        if (mediaProjection == null) {
            CaptureStateBus.publish(CaptureState.Failed("MediaProjection не выдан системой"))
            fullStop()
            return
        }
        projection = mediaProjection

        // Обязательно с Android 14: без callback createVirtualDisplay бросает
        mediaProjection.registerCallback(
            object : MediaProjection.Callback() {
                override fun onStop() {
                    if (!stoppedIntentionally) {
                        CaptureStateBus.publish(
                            CaptureState.Failed("Захват экрана остановлен системой")
                        )
                        fullStop()
                    }
                }
            },
            Handler(Looper.getMainLooper())
        )

        mode = targetMode
        ServiceStateBus.publish(mode)

        // Тумблер FAB из настроек применяем на лету
        serviceScope.launch {
            prefs.showFabFlow.collect { applyFabVisibility() }
        }

        if (mode == OcrServiceMode.REGION_SETUP) {
            serviceScope.launch {
                val region = prefs.regionFlow.first()?.normalized() ?: RegionFractions.DEFAULT
                withContext(Dispatchers.Main) { showRegionOverlay(region) }
            }
        } else {
            // Один длительный дисплей на всё сканирование: API 34+ запрещает
            // createVirtualDisplay дважды на одном projection
            runCatching { prepareCaptureSurface() }
                .onFailure {
                    CaptureStateBus.publish(
                        CaptureState.Failed(it.message ?: "Не удалось создать дисплей захвата")
                    )
                }
            applyFabVisibility()
        }
    }

    // ---------- Оверлей настройки области ----------

    private fun showRegionOverlay(initial: RegionFractions) {
        removeOverlay()
        val density = resources.displayMetrics.density

        val root = FrameLayout(this)
        val selectView = RegionSelectView(this, initial)
        root.addView(selectView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))

        val doneButton = Button(this).apply {
            text = "Готово"
            setTextColor(0xFF0A2010.toInt())
            backgroundTintList = ColorStateList.valueOf(0xFF4AFF8C.toInt())
            setOnClickListener {
                val fractions = selectView.fractions()
                serviceScope.launch {
                    prefs.setRegion(fractions)
                    withContext(Dispatchers.Main) {
                        removeOverlay()
                        mode = OcrServiceMode.ACTIVE
                        ServiceStateBus.publish(mode)
                        updateNotification("Сканирование работает")
                        applyFabVisibility()
                    }
                }
            }
        }
        val cancelButton = Button(this).apply {
            text = "Отмена"
            setOnClickListener {
                removeOverlay()
                fullStop()
            }
        }
        val buttonsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(doneButton)
            addView(cancelButton)
        }
        val buttonsParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply { bottomMargin = (48 * density).toInt() }
        root.addView(buttonsRow, buttonsParams)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // FLAG_LAYOUT_IN_SCREEN: окно рамки должно покрывать экран целиком,
            // включая статус-бар, -- кадр захватывается в полноэкранных
            // координатах, и без флага сохранённая область смещалась вверх
            // относительно нарисованной (в кадр попадало лишнее сверху,
            // а низ области обрезался).
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        runCatching { windowManager.addView(root, params) }
        regionVisualRoot = root
    }

    private fun removeOverlay() {
        regionVisualRoot?.let { runCatching { windowManager.removeView(it) } }
        regionVisualRoot = null
    }

    // ---------- FAB ----------

    private fun applyFabVisibility() {
        serviceScope.launch {
            val show = prefs.showFabFlow.first()
            withContext(Dispatchers.Main) {
                if (mode == OcrServiceMode.ACTIVE && show) ensureFab() else removeFab()
            }
        }
    }

    private fun ensureFab() {
        // Защита от гонки: applyFabVisibility может прийти несколько раз
        if (fabView != null || fabPending) return
        fabPending = true
        val metrics = resources.displayMetrics
        val size = (72 * metrics.density).toInt()
        val params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        serviceScope.launch {
            val (fx, fy) = prefs.fabPositionFlow.first()
            params.x = (fx * metrics.widthPixels).toInt()
                .coerceIn(0, (metrics.widthPixels - size).coerceAtLeast(0))
            params.y = (fy * metrics.heightPixels).toInt()
                .coerceIn(0, (metrics.heightPixels - size).coerceAtLeast(0))

            val view = ScanFabView(
                this@OcrCaptureService,
                windowManager,
                params,
                onScan = { serviceScope.launch { captureAndPublish() } },
                onLongPress = { mainHandler.post { showFinishPopup() } },
                onMoved = {
                    serviceScope.launch {
                        prefs.setFabPosition(
                            params.x.toFloat() / metrics.widthPixels,
                            params.y.toFloat() / metrics.heightPixels
                        )
                    }
                }
            )
            withContext(Dispatchers.Main) {
                runCatching { windowManager.addView(view, params) }
                fabView = view
                fabPending = false
            }
        }
    }

    private fun removeFab() {
        fabView?.let { runCatching { windowManager.removeView(it) } }
        fabView = null
    }

    /** Долгое нажатие на FAB: меню завершения OCR. */
    private fun showFinishPopup() {
        removeFinishPopup()
        val density = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xF21A1A2E.toInt())
            val pad = (16 * density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        val title = TextView(this).apply {
            text = "OCR"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 16f
        }
        val finishButton = Button(this).apply {
            text = "Завершить OCR"
            setOnClickListener {
                removeFinishPopup()
                fullStop()
                // Возвращаем пользователя на экран OCR сверять данные
                MainActivity.pendingRoute = "ocr"
                runCatching {
                    startActivity(
                        Intent(this@OcrCaptureService, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
        val cancelButton = Button(this).apply {
            text = "Отмена"
            setOnClickListener { removeFinishPopup() }
        }
        root.addView(title)
        root.addView(finishButton)
        root.addView(cancelButton)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }
        runCatching { windowManager.addView(root, params) }
        finishPopup = root
    }

    private fun removeFinishPopup() {
        finishPopup?.let { runCatching { windowManager.removeView(it) } }
        finishPopup = null
    }

    // ---------- Захват ----------

    /** Захват кадра + кроп по настроенной области + публикация результата. */
    private suspend fun captureAndPublish() {
        if (mode != OcrServiceMode.ACTIVE || projection == null || capturing) return
        capturing = true
        try {
            CaptureStateBus.publish(CaptureState.Capturing)
            // FAB не должна попасть в кадр -- убираем на время захвата
            withContext(Dispatchers.Main) { removeFab() }
            val frame = captureFrame()
            val cropped = cropToRegion(frame)
            withContext(Dispatchers.Main) { showFlash() }
            CaptureStateBus.publish(CaptureState.Ready(cropped))
            updateNotification("Кадр захвачен")
            // Даём вспышке доиграть, затем возвращаем кнопку
            delay(280)
        } catch (t: Throwable) {
            CaptureStateBus.publish(CaptureState.Failed(t.message ?: "Ошибка захвата кадра"))
        } finally {
            capturing = false
        }
        withContext(Dispatchers.Main) { applyFabVisibility() }
    }

    /** Белая «вспышка» на весь экран -- обратная связь, что кадр снят. */
    private fun showFlash() {
        removeFlash()
        val view = View(this).apply { setBackgroundColor(0x8CFFFFFF.toInt()) }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        )
        runCatching { windowManager.addView(view, params) }
        flashView = view
        mainHandler.postDelayed({ removeFlash() }, 200)
    }

    private fun removeFlash() {
        flashView?.let { runCatching { windowManager.removeView(it) } }
        flashView = null
    }

    private suspend fun cropToRegion(frame: Bitmap): Bitmap {
        val region = prefs.regionFlow.first()?.normalized() ?: return frame
        val px = region.toPixels(frame.width, frame.height)
        if (px.width <= 1 || px.height <= 1) return frame
        return Bitmap.createBitmap(frame, px.left, px.top, px.width, px.height)
    }

    private fun releaseCaptureSurfaces() {
        runCatching { virtualDisplay?.release() }
        runCatching { imageReader?.close() }
        virtualDisplay = null
        imageReader = null
        captureSurfaceReady = false
    }

    /** Невидимое глазу 2px-мерцание в углу: заставляет SurfaceFlinger
     *  перерисовать кадр для виртуального дисплея (на статичном экране
     *  новые буферы не приходят без изменения контента). */
    private fun triggerFrameDamage() {
        val view = View(this).apply { setBackgroundColor(0xFF000000.toInt()) }
        val params = WindowManager.LayoutParams(
            2, 2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        runCatching { windowManager.addView(view, params) }
        mainHandler.postDelayed({ runCatching { windowManager.removeView(view) } }, 60)
    }

    /**
     * Создаёт ВИРТУАЛЬНЫЙ дисплей и ImageReader один раз на projection.
     * API 34+: повторный createVirtualDisplay на том же projection
     * бросает исключение ("Don't take multiple captures...").
     */
    private fun prepareCaptureSurface() {
        if (captureSurfaceReady || projection == null) return
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        val width = metrics.widthPixels
        val height = metrics.heightPixels

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        virtualDisplay = projection!!.createVirtualDisplay(
            "ocr_capture",
            width, height, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface, null, null
        )
        captureSurfaceReady = true
    }

    /** Забирает один кадр с длительного дисплея. */
    private suspend fun captureFrame(): Bitmap {
        if (!captureSurfaceReady) prepareCaptureSurface()
        val reader = imageReader
            ?: throw IllegalStateException("Дисплей захвата не создан")

        withContext(Dispatchers.Main) { triggerFrameDamage() }
        delay(100)

        var image: Image? = null
        repeat(30) {
            if (image == null) {
                image = reader.acquireLatestImage()
                if (image == null) delay(100)
            }
        }
        val captured = image ?: throw IllegalStateException("Кадр не получен")

        val metricsWidth = captured.width
        val metricsHeight = captured.height
        val plane = captured.planes[0]
        val rowPadding = plane.rowStride - plane.pixelStride * metricsWidth
        val fullWidth = metricsWidth + rowPadding / plane.pixelStride
        val raw = Bitmap.createBitmap(fullWidth, metricsHeight, Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(plane.buffer)
        captured.close()

        if (fullWidth == metricsWidth) return raw
        val cropped = Bitmap.createBitmap(raw, 0, 0, metricsWidth, metricsHeight)
        raw.recycle()
        return cropped
    }

    // ---------- Остановка ----------

    private fun releaseProjection() {
        stoppedIntentionally = true
        releaseCaptureSurfaces()
        runCatching { projection?.stop() }
        projection = null
        stoppedIntentionally = false
    }

    private fun fullStop() {
        releaseProjection()
        removeOverlay()
        removeFab()
        removeFinishPopup()
        removeFlash()
        mode = OcrServiceMode.STOPPED
        ServiceStateBus.publish(mode)
        CaptureStateBus.reset()
        serviceScope.coroutineContext.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        runCatching { virtualDisplay?.release() }
        runCatching { imageReader?.close() }
        runCatching { projection?.stop() }
        removeOverlay()
        removeFab()
        removeFinishPopup()
        removeFlash()
        ServiceStateBus.publish(OcrServiceMode.STOPPED)
        serviceScope.cancel()
        super.onDestroy()
    }

    // ---------- Уведомление ----------

    private fun foregroundServiceType(): Int =
        if (Build.VERSION.SDK_INT >= 29) {
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        } else 0

    private fun createNotificationChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "OCR", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val stopPending = PendingIntent.getService(
            this, 0,
            Intent(this, OcrCaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val scanPending = PendingIntent.getService(
            this, 1,
            Intent(this, OcrCaptureService::class.java).setAction(ACTION_SCAN_NOW),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("OCR активен")
            .setContentText(text)
            .setColor(0xFF7C4DFF.toInt())
            .setColorized(true)
            .addAction(0, "Сканировать", scanPending)
            .addAction(0, "Стоп", stopPending)
            .setOngoing(true)
            .build()
    }
}
