package com.example.memorytracker

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import com.example.memorytracker.data.local.database.AppDatabase
import com.example.memorytracker.data.remote.api.LadsDataSource
import com.example.memorytracker.data.repository.BannerRepository
import com.example.memorytracker.data.repository.EventRepository
import com.example.memorytracker.data.repository.IconRepository
import com.example.memorytracker.data.repository.ImagesRepository
import com.example.memorytracker.data.repository.MemoryRepository
import com.example.memorytracker.data.repository.OcrScanRepository
import com.example.memorytracker.data.repository.UpgradeRepository
import com.example.memorytracker.data.repository.WishRepository
import com.example.memorytracker.data.local.ThemePreferences
import com.example.memorytracker.data.local.OcrPreferences
import com.example.memorytracker.data.local.UpgradePreferences
import com.example.memorytracker.data.local.ImagesPreferences
import com.example.memorytracker.data.local.CollectionPreferences
import com.example.memorytracker.data.local.AchievementPreferences
import com.example.memorytracker.data.repository.AchievementRepository
import com.example.memorytracker.ocr.OcrTextRecognizer

object AppModule {
    private lateinit var database: AppDatabase
    private lateinit var api: LadsDataSource

    lateinit var memoryRepository: MemoryRepository
        private set
    lateinit var wishRepository: WishRepository
        private set
    lateinit var bannerRepository: BannerRepository
        private set
    lateinit var eventRepository: EventRepository
        private set
    lateinit var upgradeRepository: UpgradeRepository
        private set
    lateinit var themePreferences: ThemePreferences
        private set

    lateinit var upgradePreferences: UpgradePreferences
        private set

    lateinit var collectionPreferences: CollectionPreferences
        private set

    lateinit var achievementRepository: AchievementRepository
        private set

    lateinit var achievementPreferences: AchievementPreferences
        private set

    lateinit var ocrScanRepository: OcrScanRepository
        private set

    lateinit var ocrPreferences: OcrPreferences
        private set

    /** ML Kit обёртка; состояния не хранит -- можно держать синглтоном. */
    val ocrTextRecognizer by lazy { OcrTextRecognizer() }

    lateinit var imagesPreferences: ImagesPreferences
        private set
    lateinit var imagesRepository: ImagesRepository
        private set
    lateinit var iconRepository: IconRepository
        private set

    /**
     * Счётчик этапов синхронизации с API. Экраны читают его в composition
     * и перечитывают базу, когда синхронизация догоняет UI (иначе при
     * первом запуске экраны оставались бы пустыми, если открылись раньше
     * конца загрузки данных). IconWithFallback по изменению перезапускает
     * запросы недозагруженных иконок.
     */
    val apiSyncVersion = mutableIntStateOf(0)

    /** Размер images.zip в МБ для текста в диалогах; null -- не узнали. */
    suspend fun fetchImagesSizeMb(): Int? =
        runCatching { api.fetchImagesZipSizeBytes()?.let { (it / 1_000_000).toInt() } }.getOrNull()

    fun init(context: Context) {
        database = AppDatabase.getDatabase(context)

        themePreferences = ThemePreferences(context)
        ocrPreferences = OcrPreferences(context)
        imagesPreferences = ImagesPreferences(context)
        imagesRepository = ImagesRepository(context, imagesPreferences)

        api = LadsDataSource(context)

        memoryRepository = MemoryRepository(database.memoryDao(), context, api)
        wishRepository = WishRepository(database.wishRecordDao(), database.memoryDao())
        bannerRepository = BannerRepository(database.bannerDao(), api)
        eventRepository = EventRepository(database.eventDao(), api)
        upgradeRepository = UpgradeRepository(database.upgradePlanDao(), api)
        iconRepository = IconRepository(context, api)
        upgradePreferences = UpgradePreferences(context)
        collectionPreferences = CollectionPreferences(context)
        achievementRepository = AchievementRepository(database.achievementDao(), api)
        achievementPreferences = AchievementPreferences(context)
        ocrScanRepository = OcrScanRepository(
            database.ocrScanDao(),
            database.wishRecordDao(),
            wishRepository,
            database.memoryDao(),
            database.bannerDao()
        )
    }
}
