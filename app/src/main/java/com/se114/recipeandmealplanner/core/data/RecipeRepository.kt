package com.se114.recipeandmealplanner.core.data

import com.se114.recipeandmealplanner.core.model.Country
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlinx.coroutines.flow.Flow

/**
 * Hợp đồng tầng dữ liệu Công thức & Món yêu thích.
 * - Dương Nguyễn Phú Quý triển khai thật bằng TheMealDB API (Retrofit) + Room Database.
 * - Lê Phi Trường gọi trong màn hình Khám phá.
 */
interface RecipeRepository {
    suspend fun searchRecipes(query: String): Result<List<Recipe>>
    suspend fun filterByIngredient(ingredient: String): Result<List<Recipe>>
    suspend fun filterByCategory(category: String): Result<List<Recipe>>
    suspend fun getCategories(): Result<List<String>>

    /** Các quốc gia có thể lọc. */
    suspend fun getCountries(): Result<List<Country>>

    /** Món của một quốc gia ([Country.apiName]), món tiêu biểu đứng trước. */
    suspend fun filterByCountry(countryApiName: String): Result<List<Recipe>>
    suspend fun getRecipeDetail(idMeal: String): Result<Recipe>

    fun observeFavorites(): Flow<List<Recipe>>
    fun observeIsFavorite(idMeal: String): Flow<Boolean>
    suspend fun saveFavorite(recipe: Recipe)
    suspend fun removeFavorite(idMeal: String)
}
