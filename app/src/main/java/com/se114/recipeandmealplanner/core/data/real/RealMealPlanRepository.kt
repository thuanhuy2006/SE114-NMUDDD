package com.se114.recipeandmealplanner.core.data.real

import com.se114.recipeandmealplanner.core.data.MealPlanRepository
import com.se114.recipeandmealplanner.core.database.dao.PlannedMealDao
import com.se114.recipeandmealplanner.core.database.entity.toEntity
import com.se114.recipeandmealplanner.core.database.entity.toModel
import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.PlannedMeal
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** Triển khai thật của [MealPlanRepository] bằng Room. */
class RealMealPlanRepository(private val dao: PlannedMealDao) : MealPlanRepository {

    override fun observeMeals(from: LocalDate, to: LocalDate): Flow<List<PlannedMeal>> =
        dao.observeBetween(from.toEpochDay(), to.toEpochDay())
            .map { entities -> entities.map { it.toModel() } }

    override suspend fun addMeal(date: LocalDate, slot: MealSlot, recipe: Recipe): Boolean =
        dao.insert(PlannedMeal(date = date, slot = slot, recipe = recipe).toEntity()) >= 0L

    override suspend fun setPortion(id: Long, portion: Double) = dao.updatePortion(id, portion)

    override suspend fun removeMeal(id: Long) = dao.deleteById(id)

    override suspend fun restoreMeal(meal: PlannedMeal) {
        dao.insert(meal.toEntity())
    }
}
