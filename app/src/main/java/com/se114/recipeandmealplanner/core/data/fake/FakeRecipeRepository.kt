package com.se114.recipeandmealplanner.core.data.fake

import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.domain.CountryCatalog
import com.se114.recipeandmealplanner.core.model.Country
import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * Repository giả lập trong bộ nhớ để:
 * 1) Lê Phi Trường phát triển giao diện Khám phá song song không cần chờ Retrofit/Room.
 * 2) Chạy Unit Test & UI Test ổn định không phụ thuộc mạng.
 */
class FakeRecipeRepository(
    initialRecipes: List<Recipe> = defaultSampleRecipes(),
    initialFavorites: List<Recipe> = emptyList()
) : RecipeRepository {

    private val recipes = initialRecipes
    private val favoritesFlow = MutableStateFlow(initialFavorites)

    /** Đặt = true để giả lập mất mạng / lỗi API khi test trạng thái Error + Retry. */
    var shouldFailNextRequest: Boolean = false

    override suspend fun searchRecipes(query: String): Result<List<Recipe>> {
        if (shouldFailNextRequest) {
            shouldFailNextRequest = false
            return Result.failure(IOException("Không có kết nối Internet. Vui lòng thử lại."))
        }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(recipes)
        val matched = recipes.filter { recipe ->
            recipe.name.contains(trimmed, ignoreCase = true) ||
                recipe.ingredients.any { it.name.contains(trimmed, ignoreCase = true) }
        }
        return Result.success(matched)
    }

    override suspend fun filterByIngredient(ingredient: String): Result<List<Recipe>> {
        if (shouldFailNextRequest) {
            shouldFailNextRequest = false
            return Result.failure(IOException("Lỗi tải công thức theo nguyên liệu."))
        }
        val trimmed = ingredient.trim()
        if (trimmed.isEmpty()) return Result.success(recipes)
        val matched = recipes.filter { recipe ->
            recipe.ingredients.any { it.name.contains(trimmed, ignoreCase = true) }
        }
        return Result.success(matched)
    }

    override suspend fun filterByCategory(category: String): Result<List<Recipe>> {
        if (shouldFailNextRequest) {
            shouldFailNextRequest = false
            return Result.failure(IOException("Lỗi tải danh sách theo danh mục."))
        }
        if (category.isBlank() || category.equals("Tất cả", ignoreCase = true)) {
            return Result.success(recipes)
        }
        return Result.success(
            recipes.filter { it.category.equals(category, ignoreCase = true) }
        )
    }

    override suspend fun getCategories(): Result<List<String>> {
        if (shouldFailNextRequest) {
            shouldFailNextRequest = false
            return Result.failure(IOException("Không thể tải danh mục món ăn."))
        }
        return Result.success(recipes.map { it.category }.distinct())
    }

    override suspend fun getCountries(): Result<List<Country>> {
        if (shouldFailNextRequest) {
            shouldFailNextRequest = false
            return Result.failure(IOException("Không thể tải danh sách quốc gia."))
        }
        return Result.success((AREA_OF_COUNTRY.keys + "France").map(CountryCatalog::fromApiName))
    }

    override suspend fun filterByCountry(countryApiName: String): Result<List<Recipe>> {
        if (shouldFailNextRequest) {
            shouldFailNextRequest = false
            return Result.failure(IOException("Lỗi tải danh sách món theo quốc gia."))
        }
        val area = AREA_OF_COUNTRY[countryApiName] ?: return Result.success(emptyList())
        return Result.success(recipes.filter { it.area == area })
    }

    override suspend fun getRecipeDetail(idMeal: String): Result<Recipe> {
        if (shouldFailNextRequest) {
            shouldFailNextRequest = false
            return Result.failure(IOException("Không thể tải chi tiết công thức."))
        }
        val found = recipes.firstOrNull { it.idMeal == idMeal }
            ?: favoritesFlow.value.firstOrNull { it.idMeal == idMeal }
        return if (found != null) {
            Result.success(found)
        } else {
            Result.failure(NoSuchElementException("Không tìm thấy công thức với mã $idMeal"))
        }
    }

    override fun observeFavorites(): Flow<List<Recipe>> = favoritesFlow.asStateFlow()

    override fun observeIsFavorite(idMeal: String): Flow<Boolean> =
        favoritesFlow.map { list -> list.any { it.idMeal == idMeal } }

    override suspend fun saveFavorite(recipe: Recipe) {
        val current = favoritesFlow.value
        if (current.none { it.idMeal == recipe.idMeal }) {
            favoritesFlow.value = listOf(recipe) + current
        }
    }

    override suspend fun removeFavorite(idMeal: String) {
        favoritesFlow.value = favoritesFlow.value.filterNot { it.idMeal == idMeal }
    }

    companion object {
        private val AREA_OF_COUNTRY = mapOf(
            "Vietnam" to "Vietnamese",
            "Japan" to "Japanese",
            "United States" to "American"
        )

        fun defaultSampleRecipes(): List<Recipe> = listOf(
            Recipe(
                idMeal = "52772",
                name = "Gà Teriyaki Sốt Mật Ong",
                category = "Chicken",
                area = "Japanese",
                thumbnailUrl = "https://www.themealdb.com/images/media/meals/wvpsxx1468256321.jpg",
                instructions = "1. Ướp thịt gà với nước tương và tỏi băm trong 15 phút.\n2. Áp chảo vàng đều hai mặt.\n3. Rưới mật ong và đun nhỏ lửa đến khi sốt sánh lại.",
                ingredients = listOf(
                    IngredientMeasure("Ức gà", "500g"),
                    IngredientMeasure("Nước tương", "3 muỗng canh"),
                    IngredientMeasure("Mật ong", "2 muỗng canh"),
                    IngredientMeasure("Tỏi băm", "2 tép")
                ),
                youtubeUrl = "https://www.youtube.com/watch?v=4aZr5hZXP_s"
            ),
            Recipe(
                idMeal = "52959",
                name = "Cá Hồi Áp Chảo Sốt Bơ Chanh",
                category = "Seafood",
                area = "European",
                thumbnailUrl = "https://www.themealdb.com/images/media/meals/1548772327.jpg",
                instructions = "1. Thấm khô phi lê cá hồi, rắc muối và tiêu.\n2. Áp chảo mặt da trước 4 phút.\n3. Thêm bơ, tỏi và nước cốt chanh rưới đều lên cá.",
                ingredients = listOf(
                    IngredientMeasure("Cá hồi phi lê", "350g"),
                    IngredientMeasure("Bơ lạt", "30g"),
                    IngredientMeasure("Chanh vàng", "1 quả"),
                    IngredientMeasure("Măng tây", "150g")
                ),
                youtubeUrl = "https://www.youtube.com/watch?v=exampleSeafood"
            ),
            Recipe(
                idMeal = "52785",
                name = "Đậu Hũ Sốt Cà Chua Chay",
                category = "Vegetarian",
                area = "Vietnamese",
                thumbnailUrl = "https://www.themealdb.com/images/media/meals/xxpqsy1511452222.jpg",
                instructions = "1. Chiên vàng đều các miếng đậu hũ.\n2. Xào thơm hành boa-rô với cà chua băm.\n3. Rim đậu hũ cùng sốt cà chua 8 phút và rắc hành ngò.",
                ingredients = listOf(
                    IngredientMeasure("Đậu hũ trắng", "300g"),
                    IngredientMeasure("Cà chua", "3 quả"),
                    IngredientMeasure("Hành lá", "2 nhánh")
                ),
                youtubeUrl = null
            ),
            Recipe(
                idMeal = "52893",
                name = "Bánh Chuối Yến Mạch Nướng",
                category = "Dessert",
                area = "American",
                thumbnailUrl = "https://www.themealdb.com/images/media/meals/sywswr1511383814.jpg",
                instructions = "1. Nghiền nhuyễn chuối chín.\n2. Trộn đều với yến mạch, trứng và sữa tươi.\n3. Nướng ở 180°C trong 25 phút.",
                ingredients = listOf(
                    IngredientMeasure("Chuối chín", "3 quả"),
                    IngredientMeasure("Yến mạch", "150g"),
                    IngredientMeasure("Trứng gà", "2 quả"),
                    IngredientMeasure("Sữa tươi", "100ml")
                ),
                youtubeUrl = "https://www.youtube.com/watch?v=exampleDessert"
            )
        )
    }
}
