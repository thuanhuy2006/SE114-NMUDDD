package com.se114.recipeandmealplanner.core.data.fake

import com.se114.recipeandmealplanner.core.data.MealPlanRepository
import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.PlannedMeal
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** Kế hoạch bữa ăn trong bộ nhớ, dùng cho Unit Test và Compose UI Test. */
class FakeMealPlanRepository(initial: List<PlannedMeal> = emptyList()) : MealPlanRepository {

    private val meals = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1L

    override fun observeMeals(from: LocalDate, to: LocalDate): Flow<List<PlannedMeal>> =
        meals.map { all ->
            all.filter { it.date in from..to }.sortedWith(compareBy({ it.date }, { it.id }))
        }

    override suspend fun addMeal(date: LocalDate, slot: MealSlot, recipe: Recipe): Boolean {
        val exists = meals.value.any {
            it.date == date && it.slot == slot && it.recipe.idMeal == recipe.idMeal
        }
        if (exists) return false
        meals.value += PlannedMeal(nextId++, date, slot, recipe)
        return true
    }

    override suspend fun setPortion(id: Long, portion: Double) {
        meals.value = meals.value.map { if (it.id == id) it.copy(portion = portion) else it }
    }

    override suspend fun removeMeal(id: Long) {
        meals.value = meals.value.filterNot { it.id == id }
    }

    override suspend fun restoreMeal(meal: PlannedMeal) {
        meals.value += meal
    }
}
