package com.se114.recipeandmealplanner.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.Recipe

/**
 * Bản sao đầy đủ của một công thức được lưu Yêu thích, để xem lại khi không có Internet.
 */
@Entity(tableName = "favorite_recipes")
data class FavoriteRecipeEntity(
    @PrimaryKey val idMeal: String,
    val name: String,
    val category: String,
    val area: String,
    val thumbnailUrl: String,
    val instructions: String,
    val ingredients: List<IngredientMeasure>,
    val youtubeUrl: String?,
    val savedAt: Long
)

fun FavoriteRecipeEntity.toRecipe(): Recipe = Recipe(
    idMeal = idMeal,
    name = name,
    category = category,
    area = area,
    thumbnailUrl = thumbnailUrl,
    instructions = instructions,
    ingredients = ingredients,
    youtubeUrl = youtubeUrl
)

fun Recipe.toFavoriteEntity(savedAt: Long = System.currentTimeMillis()): FavoriteRecipeEntity =
    FavoriteRecipeEntity(
        idMeal = idMeal,
        name = name,
        category = category,
        area = area,
        thumbnailUrl = thumbnailUrl,
        instructions = instructions,
        ingredients = ingredients,
        youtubeUrl = youtubeUrl,
        savedAt = savedAt
    )
