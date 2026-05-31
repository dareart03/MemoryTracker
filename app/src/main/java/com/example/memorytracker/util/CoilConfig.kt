package com.example.memorytracker.util

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

fun createImageLoader(context: Context): ImageLoader {
    val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "MemoryTracker/1.0")
                .build()
            chain.proceed(request)
        }
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    return ImageLoader.Builder(context)
        .okHttpClient(client)
        .memoryCache(MemoryCache.Builder(context).build())
        .diskCache(DiskCache.Builder().directory(context.cacheDir.resolve("image_cache")).build())
        .build()
}