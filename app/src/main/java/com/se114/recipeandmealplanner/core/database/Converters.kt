package com.se114.recipeandmealplanner.core.database

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.se114.recipeandmealplanner.core.model.IngredientMeasure

/**
 * Lưu danh sách nguyên liệu của món yêu thích dưới dạng chuỗi JSON trong một cột.
 */
class Converters {

    private val gson = Gson()
    private val ingredientListType = object : TypeToken<List<IngredientMeasure>>() {}.type

    @TypeConverter
    fun fromIngredients(value: List<IngredientMeasure>): String = gson.toJson(value)

    @TypeConverter
    fun toIngredients(value: String): List<IngredientMeasure> =
        runCatching { gson.fromJson<List<IngredientMeasure>>(value, ingredientListType) }
            .getOrNull()
            .orEmpty()
}
