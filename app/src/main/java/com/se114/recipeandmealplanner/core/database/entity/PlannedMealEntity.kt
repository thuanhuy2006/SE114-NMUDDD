package com.se114.recipeandmealplanner.core.database.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.PlannedMeal
import com.se114.recipeandmealplanner.core.model.Recipe
import java.time.LocalDate

/** Một món đã xếp lịch, kèm bản sao công thức. Ngày lưu bằng số ngày để lọc theo khoảng. */
@Entity(
    tableName = "planned_meals",
    indices = [Index(value = ["epochDay", "slot", "idMeal"], unique = true)]
)
data class PlannedMealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val epochDay: Long,
    val slot: MealSlot,
    val portion: Double,
    @Embedded val recipe: Recipe
)

fun PlannedMealEntity.toModel(): PlannedMeal = PlannedMeal(
    id = id,
    date = LocalDate.ofEpochDay(epochDay),
    slot = slot,
    recipe = recipe,
    portion = portion
)

fun PlannedMeal.toEntity(): PlannedMealEntity = PlannedMealEntity(
    id = id,
    epochDay = date.toEpochDay(),
    slot = slot,
    portion = portion,
    recipe = recipe
)
