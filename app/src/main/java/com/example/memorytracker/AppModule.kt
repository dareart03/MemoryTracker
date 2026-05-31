package com.example.memorytracker

import android.content.Context
import com.example.memorytracker.data.local.database.AppDatabase
import com.example.memorytracker.data.remote.api.CargoApi
import com.example.memorytracker.data.repository.BannerRepository
import com.example.memorytracker.data.repository.MemoryRepository
import com.example.memorytracker.data.repository.UpgradeRepository
import com.example.memorytracker.data.repository.WishRepository
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import com.example.memorytracker.data.local.ThemePreferences
import com.example.memorytracker.data.local.UpgradePreferences

object AppModule {
    private const val BASE_URL = "https://lads.wiki/"

    private lateinit var database: AppDatabase
    private lateinit var api: CargoApi

    lateinit var memoryRepository: MemoryRepository
        private set
    lateinit var wishRepository: WishRepository
        private set
    lateinit var bannerRepository: BannerRepository
        private set
    lateinit var upgradeRepository: UpgradeRepository
        private set
    lateinit var themePreferences: ThemePreferences
        private set

    lateinit var upgradePreferences: UpgradePreferences
        private set

    fun init(context: Context) {
        database = AppDatabase.getDatabase(context)

        themePreferences = ThemePreferences(context)

        api = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CargoApi::class.java)

        memoryRepository = MemoryRepository(database.memoryDao(), context)
        wishRepository = WishRepository(database.wishRecordDao(), database.memoryDao())
        bannerRepository = BannerRepository(database.bannerDao(), context)
        upgradeRepository = UpgradeRepository(database.upgradePlanDao(), context)
        upgradePreferences = UpgradePreferences(context)
    }
}