package com.se114.recipeandmealplanner.core.data

import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.PlannedMeal
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Hợp đồng tầng dữ liệu Kế hoạch bữa ăn. */
interface MealPlanRepository {

    /** Các món từ [from] đến hết [to], theo ngày rồi theo thứ tự thêm. */
    fun observeMeals(from: LocalDate, to: LocalDate): Flow<List<PlannedMeal>>

    /** Trả về false nếu bữa đó đã có món này. */
    suspend fun addMeal(date: LocalDate, slot: MealSlot, recipe: Recipe): Boolean

    suspend fun setPortion(id: Long, portion: Double)

    suspend fun removeMeal(id: Long)

    /** Hoàn tác xóa: thêm lại với đúng id cũ. */
    suspend fun restoreMeal(meal: PlannedMeal)
}
