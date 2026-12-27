package com.se114.recipeandmealplanner.core.model

/**
 * Nguyên liệu kèm định lượng dùng chung cho màn hình Chi tiết công thức và Đi chợ.
 */
data class IngredientMeasure(
    val name: String,
    val measure: String
)

/**
 * Mô hình công thức nấu ăn chuẩn hóa dùng chung giữa tầng API/Room (Quý) và UI (Quý, Trường).
 */
data class Recipe(
    val idMeal: String,
    val name: String,
    val category: String,
    val area: String,
    val thumbnailUrl: String,
    val instructions: String,
    val ingredients: List<IngredientMeasure>,
    val youtubeUrl: String? = null
)
