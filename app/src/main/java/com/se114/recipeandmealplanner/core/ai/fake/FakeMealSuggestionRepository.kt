package com.se114.recipeandmealplanner.core.ai.fake

import com.se114.recipeandmealplanner.core.ai.MealSuggestion
import com.se114.recipeandmealplanner.core.ai.MealSuggestionRepository
import com.se114.recipeandmealplanner.core.ai.SuggestionErrorType
import com.se114.recipeandmealplanner.core.ai.SuggestionException
import com.se114.recipeandmealplanner.core.ai.SuggestionRequest
import com.se114.recipeandmealplanner.core.ai.SuggestionResult
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository

/**
 * Repository gợi ý giả lập để chạy Unit Test và Compose UI Test không cần mạng hay API key.
 * Ghi lại các yêu cầu đã nhận để test kiểm tra dữ liệu ViewModel gửi đi.
 */
class FakeMealSuggestionRepository(
    private val suggestions: List<MealSuggestion> = defaultSuggestions(),
    private val model: String = FAKE_MODEL
) : MealSuggestionRepository {

    val requests = mutableListOf<SuggestionRequest>()

    /** Đặt = true để giả lập lỗi mất mạng cho lần gọi kế tiếp. */
    var shouldFailNextRequest: Boolean = false

    /** Lỗi cụ thể (ví dụ vượt giới hạn lượt gọi) sẽ trả về cho lần gọi kế tiếp. */
    var nextError: SuggestionException? = null

    override suspend fun suggestMeals(request: SuggestionRequest): Result<SuggestionResult> {
        requests += request
        nextError?.let { error ->
            nextError = null
            return Result.failure(error)
        }
        if (shouldFailNextRequest) {
            shouldFailNextRequest = false
            return Result.failure(
                SuggestionException(
                    "Không có kết nối Internet. Vui lòng thử lại.",
                    SuggestionErrorType.OFFLINE
                )
            )
        }
        return Result.success(SuggestionResult(suggestions.take(request.maxSuggestions), model))
    }

    companion object {
        const val FAKE_MODEL = "gemini-fake"

        fun defaultSuggestions(): List<MealSuggestion> {
            val teriyaki = FakeRecipeRepository.defaultSampleRecipes().first { it.idMeal == "52772" }
            return listOf(
                MealSuggestion(
                    dishName = "Gà sốt teriyaki",
                    englishName = "Chicken Teriyaki",
                    reason = "Tận dụng ức gà và tỏi có sẵn, nấu nhanh trong 25 phút.",
                    availableIngredients = listOf("Ức gà", "Tỏi"),
                    missingIngredients = listOf("Nước tương", "Mật ong"),
                    cookingMinutes = 25,
                    recipe = teriyaki
                ),
                MealSuggestion(
                    dishName = "Canh rau ngót nấu thịt bằm",
                    englishName = "Vegetable Soup",
                    reason = "Món nhẹ, nhiều rau, hợp bữa tối.",
                    availableIngredients = emptyList(),
                    missingIngredients = listOf("Rau ngót", "Thịt heo bằm"),
                    cookingMinutes = 20,
                    recipe = null
                )
            )
        }
    }
}
