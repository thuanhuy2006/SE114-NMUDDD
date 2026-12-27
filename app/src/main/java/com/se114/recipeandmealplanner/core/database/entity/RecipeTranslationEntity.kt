package com.se114.recipeandmealplanner.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.se114.recipeandmealplanner.core.model.IngredientMeasure

/** Bản dịch tiếng Việt đã lưu của một công thức. */
@Entity(tableName = "recipe_translations")
data class RecipeTranslationEntity(
    @PrimaryKey val idMeal: String,
    /** Dấu vết của bản gốc và phiên bản bảng từ; khác đi thì phải dịch lại. */
    val sourceKey: String,
    val nameMeaning: String,
    val category: String,
    val instructions: String,
    val ingredients: List<IngredientMeasure>
)
