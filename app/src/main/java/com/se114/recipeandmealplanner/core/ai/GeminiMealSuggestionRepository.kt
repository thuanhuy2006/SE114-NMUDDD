package com.se114.recipeandmealplanner.core.ai

import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.coroutines.cancellation.CancellationException

/**
 * Triển khai thật của [MealSuggestionRepository]:
 * 1. Gửi mong muốn + món yêu thích + danh sách đi chợ cho Gemini, nhận về danh sách món dạng JSON.
 * 2. Với mỗi món, tìm công thức tham khảo trên TheMealDB theo tên tiếng Anh (chạy song song).
 *    Nếu không tìm thấy hoặc lỗi mạng thì món vẫn được hiển thị, chỉ không có nút xem công thức.
 *
 * @param apiKey lấy từ `BuildConfig.GEMINI_API_KEY` (khai báo trong local.properties, không commit).
 */
class GeminiMealSuggestionRepository(
    private val api: GeminiApi,
    private val apiKey: String,
    private val model: String,
    private val recipeRepository: RecipeRepository
) : MealSuggestionRepository {

    override suspend fun suggestMeals(request: SuggestionRequest): Result<List<MealSuggestion>> {
        if (apiKey.isBlank()) {
            return Result.failure(SuggestionException(SuggestionMessages.MISSING_API_KEY, SuggestionErrorType.CONFIG))
        }
        if (!request.hasInput) {
            return Result.failure(SuggestionException(SuggestionMessages.NO_INPUT))
        }

        val suggestions = try {
            val response = api.generateContent(
                model = model.ifBlank { GeminiApi.DEFAULT_MODEL },
                apiKey = apiKey,
                request = SuggestionPrompt.buildRequest(request)
            )
            SuggestionPrompt.parseSuggestions(SuggestionPrompt.extractText(response))
                .take(request.maxSuggestions.coerceAtLeast(1))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(e.toSuggestionException())
        }

        if (suggestions.isEmpty()) {
            return Result.failure(SuggestionException(SuggestionMessages.NO_SUGGESTION, SuggestionErrorType.CONTENT))
        }
        return Result.success(attachRecipes(suggestions))
    }

    private suspend fun attachRecipes(suggestions: List<MealSuggestion>): List<MealSuggestion> =
        coroutineScope {
            suggestions.map { suggestion ->
                async { suggestion.copy(recipe = findRecipe(suggestion)) }
            }.awaitAll()
        }

    private suspend fun findRecipe(suggestion: MealSuggestion): Recipe? {
        val keyword = suggestion.englishName.ifBlank { return null }
        val results = recipeRepository.searchRecipes(keyword).getOrNull().orEmpty()
        return pickBestMatch(keyword, results)
    }
}

/**
 * Chọn công thức khớp nhất với tên tiếng Anh AI đưa ra:
 * trùng tên > tên chứa từ khóa (hoặc ngược lại) > kết quả đầu tiên.
 */
internal fun pickBestMatch(keyword: String, recipes: List<Recipe>): Recipe? {
    val key = keyword.trim()
    if (key.isEmpty() || recipes.isEmpty()) return null
    return recipes.firstOrNull { it.name.equals(key, ignoreCase = true) }
        ?: recipes.firstOrNull {
            it.name.contains(key, ignoreCase = true) || key.contains(it.name, ignoreCase = true)
        }
        ?: recipes.first()
}
