package com.se114.recipeandmealplanner.core.network.dto

import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.Recipe

/**
 * Phản hồi chung của TheMealDB: `{"meals": [ {...}, ... ] }` hoặc `{"meals": null}`.
 *
 * Mỗi món là một object phẳng có tới 20 cặp `strIngredientN` / `strMeasureN`, nên được đọc
 * thành Map<String, String?> để không phải khai báo 40 thuộc tính lặp lại.
 */
data class MealsResponse(
    val meals: List<Map<String, String?>>? = null
)

private const val MAX_INGREDIENTS = 20

/**
 * Chuyển một món dạng JSON phẳng của TheMealDB sang mô hình [Recipe] dùng chung.
 * Trả về null nếu thiếu `idMeal` hoặc `strMeal` (dữ liệu hỏng).
 *
 * @param fallbackCategory dùng cho kết quả `filter.php?c=` vốn không kèm `strCategory`.
 */
fun Map<String, String?>.toRecipe(fallbackCategory: String = ""): Recipe? {
    val id = clean("idMeal") ?: return null
    val name = clean("strMeal") ?: return null

    val ingredients = (1..MAX_INGREDIENTS).mapNotNull { index ->
        val ingredient = clean("strIngredient$index") ?: return@mapNotNull null
        IngredientMeasure(
            name = ingredient,
            measure = clean("strMeasure$index").orEmpty()
        )
    }

    return Recipe(
        idMeal = id,
        name = name,
        category = clean("strCategory") ?: fallbackCategory,
        // Tên nước ("Vietnam") có tên tiếng Việt tương ứng; tính từ ("Vietnamese") thì không.
        area = (clean("strCountry") ?: clean("strArea")).orEmpty(),
        thumbnailUrl = clean("strMealThumb").orEmpty(),
        instructions = clean("strInstructions")
            ?.replace("\r\n", "\n")
            ?.replace('\r', '\n')
            .orEmpty(),
        ingredients = ingredients,
        youtubeUrl = clean("strYoutube")
    )
}

/** Danh sách món của một phản hồi; `meals: null` được coi là rỗng. */
fun MealsResponse.toRecipes(fallbackCategory: String = ""): List<Recipe> =
    meals.orEmpty().mapNotNull { it.toRecipe(fallbackCategory) }

/** Đọc giá trị chuỗi đã cắt khoảng trắng; chuỗi rỗng được coi như null. */
private fun Map<String, String?>.clean(key: String): String? =
    this[key]?.trim()?.takeIf { it.isNotEmpty() }
