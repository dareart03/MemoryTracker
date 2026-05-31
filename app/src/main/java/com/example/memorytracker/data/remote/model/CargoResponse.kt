package com.example.memorytracker.data.remote.model

import com.google.gson.annotations.SerializedName

data class CargoResponse(
    @SerializedName("cargoquery")
    val cargoquery: List<CargoItem>
)

data class CargoItem(
    @SerializedName("title")
    val title: MemoryDto
)

data class MemoryDto(
    @SerializedName("page")
    val page: String,

    @SerializedName("name")
    val name: String,

    @SerializedName("featuredCharacter")
    val featuredCharacter: String,

    @SerializedName("iconArt")
    val iconArt: String,

    @SerializedName("stellactrumType")
    val stellactrumType: String,

    @SerializedName("rarity")
    val rarity: String,

    @SerializedName("slotType")
    val slotType: String,

    @SerializedName("baseHp")
    val baseHp: String,

    @SerializedName("baseAtk")
    val baseAtk: String,

    @SerializedName("baseDef")
    val baseDef: String,

    @SerializedName("baseCritRate")
    val baseCritRate: String,

    @SerializedName("baseCritDamage")
    val baseCritDamage: String,

    @SerializedName("talent")
    val talent: String,

    @SerializedName("releaseDate")
    val releaseDate: String
)