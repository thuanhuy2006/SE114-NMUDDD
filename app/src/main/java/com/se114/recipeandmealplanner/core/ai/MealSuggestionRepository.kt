package com.se114.recipeandmealplanner.core.ai

/**
 * Hợp đồng tầng dữ liệu cho tính năng Gợi ý món bằng AI (Hồ Huy Thuận).
 * - Bản thật: [GeminiMealSuggestionRepository] gọi Gemini API rồi nối công thức TheMealDB.
 * - Bản giả: `core/ai/fake/FakeMealSuggestionRepository` cho Unit Test và Compose UI Test.
 */
interface MealSuggestionRepository {
    suspend fun suggestMeals(request: SuggestionRequest): Result<List<MealSuggestion>>
}
