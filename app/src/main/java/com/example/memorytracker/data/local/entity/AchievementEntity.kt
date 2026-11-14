package com.example.memorytracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "achievement")
data class AchievementEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "description")
    val description: String,

    @ColumnInfo(name = "category")
    val category: String,

    // Легаси-колонка старого формата (category == "Hidden" + реальная
    // категория здесь). В данных API больше не заполняется -- у скрытых
    // достижений реальная категория лежит в category, а флаг -- в hidden.
    @ColumnInfo(name = "hidden_category")
    val hiddenCategory: String? = null,

    @ColumnInfo(name = "hidden")
    val hidden: Boolean = false,

    // JSON-массив RewardDto из API -- парсится экраном достижений
    @ColumnInfo(name = "reward")
    val reward: String = "",

    @ColumnInfo(name = "is_completed")
    val isCompleted: Boolean = false,

    @ColumnInfo(name = "prev_title")
    val prevTitle: String? = null  // явное указание предыдущего в цепочке; API не отдаёт,
    // остаётся null -- цепочки определяются по римским цифрам в названиях
)