package com.example.memorytracker.data.remote.api

import com.example.memorytracker.data.remote.model.CargoResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface CargoApi {

    @GET("w/api.php?action=cargoquery&format=json&limit=max")
    suspend fun getMemories(
        @Query("tables") tables: String = "Memory",
        @Query("fields") fields: String = "_pageName=page,name=name,featuredCharacter,iconArt,stellactrumType,rarity,slotType,baseHp,baseAtk,baseDef,baseCritRate,baseCritDamage,talent,releaseDate",
        @Query("order_by") orderBy: String = "releaseDate DESC, rarity DESC, featuredCharacter, slotType DESC, _pageName ASC",
        @Query("offset") offset: Int = 0
    ): CargoResponse
}