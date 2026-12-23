package com.se114.recipeandmealplanner.core.data.real

import com.se114.recipeandmealplanner.core.database.dao.FavoriteRecipeDao
import com.se114.recipeandmealplanner.core.database.dao.PlannedMealDao
import com.se114.recipeandmealplanner.core.database.dao.ShoppingItemDao
import com.se114.recipeandmealplanner.core.database.entity.FavoriteRecipeEntity
import com.se114.recipeandmealplanner.core.database.entity.PlannedMealEntity
import com.se114.recipeandmealplanner.core.database.entity.ShoppingItemEntity
import com.se114.recipeandmealplanner.core.network.TheMealDbApi
import com.se114.recipeandmealplanner.core.network.dto.MealsResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.io.IOException

/** API TheMealDB giả: trả dữ liệu cố định, ghi lại tham số và có thể giả lập mất mạng. */
class FakeTheMealDbApi : TheMealDbApi {
    var failWithNetworkError = false
    val searchByName = mutableMapOf<String, MealsResponse>()
    val byIngredient = mutableMapOf<String, MealsResponse>()
    val byCategory = mutableMapOf<String, MealsResponse>()
    val lookups = mutableMapOf<String, MealsResponse>()
    val byCountry = mutableMapOf<String, MealsResponse>()
    var categories = MealsResponse()
    var countries = MealsResponse()
    val calls = mutableListOf<String>()

    private fun check() {
        if (failWithNetworkError) throw IOException("offline")
    }

    override suspend fun searchMeals(query: String): MealsResponse {
        calls += "search:$query"; check()
        return searchByName[query] ?: MealsResponse(null)
    }

    override suspend fun filterByIngredient(ingredient: String): MealsResponse {
        calls += "ingredient:$ingredient"; check()
        return byIngredient[ingredient] ?: MealsResponse(null)
    }

    override suspend fun filterByCategory(category: String): MealsResponse {
        calls += "category:$category"; check()
        return byCategory[category] ?: MealsResponse(null)
    }

    override suspend fun listCategories(): MealsResponse {
        calls += "categories"; check()
        return categories
    }

    override suspend fun filterByCountry(country: String): MealsResponse {
        calls += "country:$country"; check()
        return byCountry[country] ?: MealsResponse(null)
    }

    override suspend fun listCountries(): MealsResponse {
        calls += "countries"; check()
        return countries
    }

    override suspend fun lookupMeal(idMeal: String): MealsResponse {
        calls += "lookup:$idMeal"; check()
        return lookups[idMeal] ?: MealsResponse(null)
    }
}

fun meal(
    id: String,
    name: String,
    category: String? = null,
    vararg ingredients: Pair<String, String>
): Map<String, String?> = buildMap {
    put("idMeal", id)
    put("strMeal", name)
    put("strCategory", category)
    put("strArea", "Test")
    put("strMealThumb", "https://img/$id.jpg")
    put("strInstructions", "Cook.")
    ingredients.forEachIndexed { i, (ingredient, measure) ->
        put("strIngredient${i + 1}", ingredient)
        put("strMeasure${i + 1}", measure)
    }
}

/** DAO Yêu thích trong bộ nhớ, hành xử như các câu truy vấn Room thật. */
class InMemoryFavoriteRecipeDao : FavoriteRecipeDao {
    private val rows = MutableStateFlow<Map<String, FavoriteRecipeEntity>>(emptyMap())

    override fun observeAll(): Flow<List<FavoriteRecipeEntity>> =
        rows.map { it.values.sortedByDescending { e -> e.savedAt } }

    override fun observeIsFavorite(idMeal: String): Flow<Boolean> =
        rows.map { it.containsKey(idMeal) }

    override suspend fun getById(idMeal: String): FavoriteRecipeEntity? = rows.value[idMeal]

    override suspend fun upsert(entity: FavoriteRecipeEntity) {
        rows.value = rows.value + (entity.idMeal to entity)
    }

    override suspend fun deleteById(idMeal: String) {
        rows.value = rows.value - idMeal
    }
}

/** DAO Đi chợ trong bộ nhớ với id tự tăng như SQLite AUTOINCREMENT. */
class InMemoryShoppingItemDao : ShoppingItemDao {
    private val rows = MutableStateFlow<Map<Long, ShoppingItemEntity>>(emptyMap())
    private var nextId = 1L

    override fun observeAll(): Flow<List<ShoppingItemEntity>> =
        rows.map { it.values.sortedByDescending { e -> e.id } }

    override suspend fun getById(id: Long): ShoppingItemEntity? = rows.value[id]

    override suspend fun insert(entity: ShoppingItemEntity): Long {
        val id = if (entity.id > 0L) entity.id else nextId
        nextId = maxOf(nextId, id + 1)
        rows.value = rows.value + (id to entity.copy(id = id))
        return id
    }

    override suspend fun insertAll(entities: List<ShoppingItemEntity>) {
        entities.forEach { insert(it) }
    }

    override suspend fun update(entity: ShoppingItemEntity): Int {
        if (!rows.value.containsKey(entity.id)) return 0
        rows.value = rows.value + (entity.id to entity)
        return 1
    }

    override suspend fun updateChecked(id: Long, isChecked: Boolean) {
        val row = rows.value[id] ?: return
        rows.value = rows.value + (id to row.copy(isChecked = isChecked))
    }

    override suspend fun deleteById(id: Long) {
        rows.value = rows.value - id
    }

    override suspend fun deleteChecked() {
        rows.value = rows.value.filterValues { !it.isChecked }
    }

    override suspend fun deleteUncheckedOf(recipeName: String) {
        rows.value = rows.value.filterValues { it.isChecked || it.recipeName != recipeName }
    }
}

/** DAO Kế hoạch trong bộ nhớ, giữ ràng buộc "mỗi bữa một món chỉ có một lần" như chỉ mục của Room. */
class InMemoryPlannedMealDao : PlannedMealDao {
    private val rows = MutableStateFlow<List<PlannedMealEntity>>(emptyList())
    private var nextId = 1L

    override fun observeBetween(from: Long, to: Long): Flow<List<PlannedMealEntity>> = rows.map { all ->
        all.filter { it.epochDay in from..to }.sortedWith(compareBy({ it.epochDay }, { it.id }))
    }

    override suspend fun getByMealId(idMeal: String): PlannedMealEntity? =
        rows.value.lastOrNull { it.recipe.idMeal == idMeal }

    override suspend fun insert(entity: PlannedMealEntity): Long {
        val isTaken = rows.value.any {
            it.id == entity.id || (it.epochDay == entity.epochDay && it.slot == entity.slot &&
                it.recipe.idMeal == entity.recipe.idMeal)
        }
        if (isTaken) return -1L
        val id = if (entity.id > 0L) entity.id else nextId
        nextId = maxOf(nextId, id + 1)
        rows.value += entity.copy(id = id)
        return id
    }

    override suspend fun updatePortion(id: Long, portion: Double) {
        rows.value = rows.value.map { if (it.id == id) it.copy(portion = portion) else it }
    }

    override suspend fun deleteById(id: Long) {
        rows.value = rows.value.filterNot { it.id == id }
    }
}
