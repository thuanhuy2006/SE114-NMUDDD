package com.se114.recipeandmealplanner.core.data.real

import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.database.dao.FavoriteRecipeDao
import com.se114.recipeandmealplanner.core.database.dao.PlannedMealDao
import com.se114.recipeandmealplanner.core.database.entity.toFavoriteEntity
import com.se114.recipeandmealplanner.core.database.entity.toRecipe
import com.se114.recipeandmealplanner.core.domain.CountryCatalog
import com.se114.recipeandmealplanner.core.domain.FeaturedMeals
import com.se114.recipeandmealplanner.core.domain.VietnameseDishNames
import com.se114.recipeandmealplanner.core.model.Country
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.network.TheMealDbApi
import com.se114.recipeandmealplanner.core.network.dto.toRecipe
import com.se114.recipeandmealplanner.core.network.dto.toRecipes
import com.se114.recipeandmealplanner.core.network.safeApiCall
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.coroutines.cancellation.CancellationException

/**
 * Triển khai thật của [RecipeRepository]:
 * - Tìm kiếm / lọc / chi tiết lấy từ TheMealDB qua Retrofit.
 * - Món yêu thích lưu bản sao đầy đủ trong Room để xem offline.
 *
 * Lưu ý cho màn hình Khám phá: kết quả của [filterByIngredient] và [filterByCategory] chỉ có
 * idMeal, tên và ảnh (giới hạn của API `filter.php`); area và ingredients sẽ rỗng.
 * Màn hình Chi tiết luôn gọi [getRecipeDetail] để có dữ liệu đầy đủ.
 */
class RealRecipeRepository(
    private val api: TheMealDbApi,
    private val favoriteDao: FavoriteRecipeDao,
    private val clock: () -> Long = System::currentTimeMillis,
    private val plannedMealDao: PlannedMealDao? = null
) : RecipeRepository {

    /**
     * Tìm theo tên món trước; nếu không có kết quả thì thử tìm theo nguyên liệu,
     * để người dùng gõ "chicken" hay "Teriyaki" đều ra món. Món Việt Nam khớp tên tiếng Việt
     * ("phở bò") đứng trước, vì TheMealDB chỉ biết tên tiếng Anh.
     */
    override suspend fun searchRecipes(query: String): Result<List<Recipe>> {
        val ids = VietnameseDishNames.search(query)
        val found = searchTheMealDb(query)
        if (ids.isEmpty()) return found
        val local = filterByCountry(VietnameseDishNames.COUNTRY).getOrNull().orEmpty()
            .filter { it.idMeal in ids }
        return found.map { recipes -> (local + recipes).distinctBy { it.idMeal } }
    }

    private suspend fun searchTheMealDb(query: String): Result<List<Recipe>> {
        val trimmed = query.trim()
        val byName = safeApiCall { api.searchMeals(trimmed).toRecipes() }
        if (trimmed.isEmpty() || byName.getOrNull()?.isNotEmpty() == true) return byName
        if (byName.isFailure) return byName
        return filterByIngredient(trimmed)
    }

    override suspend fun filterByIngredient(ingredient: String): Result<List<Recipe>> {
        val trimmed = ingredient.trim()
        if (trimmed.isEmpty()) return searchRecipes("")
        // TheMealDB dùng dấu gạch dưới cho nguyên liệu nhiều từ: "chicken breast" -> "chicken_breast".
        val apiIngredient = trimmed.replace(Regex("\\s+"), "_")
        return safeApiCall { api.filterByIngredient(apiIngredient).toRecipes() }
    }

    override suspend fun filterByCategory(category: String): Result<List<Recipe>> {
        val trimmed = category.trim()
        if (trimmed.isEmpty() || trimmed.equals(ALL_CATEGORIES, ignoreCase = true)) {
            return searchRecipes("")
        }
        return safeApiCall {
            api.filterByCategory(trimmed).toRecipes(fallbackCategory = trimmed)
        }
    }

    override suspend fun getCategories(): Result<List<String>> = safeApiCall {
        api.listCategories().meals.orEmpty()
            .mapNotNull { it["strCategory"]?.trim()?.takeIf(String::isNotEmpty) }
            .distinct()
    }

    override suspend fun getCountries(): Result<List<Country>> = safeApiCall {
        api.listCountries().meals.orEmpty()
            .mapNotNull { it["strCountry"]?.trim()?.takeIf(String::isNotEmpty) }
            .distinct()
            .map(CountryCatalog::fromApiName)
    }

    override suspend fun filterByCountry(countryApiName: String): Result<List<Recipe>> =
        safeApiCall {
            FeaturedMeals.featuredFirst(countryApiName, api.filterByCountry(countryApiName).toRecipes())
        }

    /**
     * Lấy chi tiết từ API; nếu mất mạng nhưng món đã lưu Yêu thích hoặc nằm trong Kế hoạch thì trả về bản offline.
     */
    override suspend fun getRecipeDetail(idMeal: String): Result<Recipe> {
        val remote = safeApiCall {
            api.lookupMeal(idMeal).meals?.firstOrNull()?.toRecipe()
                ?: throw NoSuchElementException("Không tìm thấy công thức với mã $idMeal")
        }
        if (remote.isSuccess) return remote

        val offline = try {
            favoriteDao.getById(idMeal)?.toRecipe()
                ?: plannedMealDao?.getByMealId(idMeal)?.recipe
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        return if (offline != null) Result.success(offline) else remote
    }

    override fun observeFavorites(): Flow<List<Recipe>> =
        favoriteDao.observeAll().map { entities -> entities.map { it.toRecipe() } }

    override fun observeIsFavorite(idMeal: String): Flow<Boolean> =
        favoriteDao.observeIsFavorite(idMeal).distinctUntilChanged()

    override suspend fun saveFavorite(recipe: Recipe) {
        // Giữ nguyên thời điểm lưu ban đầu nếu món đã có, để thứ tự danh sách không nhảy.
        val savedAt = favoriteDao.getById(recipe.idMeal)?.savedAt ?: clock()
        favoriteDao.upsert(recipe.toFavoriteEntity(savedAt))
    }

    override suspend fun removeFavorite(idMeal: String) {
        favoriteDao.deleteById(idMeal)
    }

    companion object {
        /** Nhãn "tất cả danh mục" mà màn hình Khám phá dùng (giống FakeRecipeRepository). */
        const val ALL_CATEGORIES = "Tất cả"
    }
}
