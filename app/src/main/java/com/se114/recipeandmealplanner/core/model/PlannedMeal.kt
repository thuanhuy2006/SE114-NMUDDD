package com.se114.recipeandmealplanner.core.model

import java.time.LocalDate

/** Bữa trong ngày của Kế hoạch bữa ăn. */
enum class MealSlot(val label: String) {
    BREAKFAST("Sáng"),
    LUNCH("Trưa"),
    DINNER("Tối")
}

/**
 * Một món đã xếp vào lịch.
 *
 * @param recipe bản sao đầy đủ của công thức gốc, để xem và gom nguyên liệu cả khi mất mạng.
 * @param portion nấu gấp mấy lần công thức. TheMealDB không ghi công thức dành cho mấy người nên
 *   không quy ra số người được.
 */
data class PlannedMeal(
    val id: Long = 0L,
    val date: LocalDate,
    val slot: MealSlot,
    val recipe: Recipe,
    val portion: Double = 1.0
)
