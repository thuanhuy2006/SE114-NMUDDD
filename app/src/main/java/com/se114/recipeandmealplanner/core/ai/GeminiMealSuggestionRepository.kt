package com.se114.recipeandmealplanner.core.ai

import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.coroutines.cancellation.CancellationException

/**
 * Triển khai thật của [MealSuggestionRepository]:
 * 1. Chọn model qua [GeminiModelPool] (mặc định tự lấy các model miễn phí mới nhất từ Google).
 * 2. Gửi mong muốn + món yêu thích + danh sách đi chợ cho Gemini, nhận về danh sách món dạng JSON.
 *    Model bị giới hạn lượt gọi, hết lượt trong ngày, không miễn phí, máy chủ bận hoặc
 *    phản hồi quá lâu (tối đa [MAX_TIMEOUTS] lần) thì tự chuyển sang model kế tiếp; chỉ báo lỗi khi không còn model nào dùng được.
 * 3. Với mỗi món, tìm công thức tham khảo trên TheMealDB theo tên tiếng Anh (chạy song song).
 *    Nếu không tìm thấy hoặc lỗi mạng thì món vẫn được hiển thị, chỉ không có nút xem công thức.
 *
 * @param apiKey lấy từ `BuildConfig.GEMINI_API_KEY` (khai báo trong local.properties, không commit).
 * @param model lấy từ `BuildConfig.GEMINI_MODEL`: "auto" (mặc định) hoặc danh sách model cách nhau bằng dấu phẩy.
 */
class GeminiMealSuggestionRepository(
    private val api: GeminiApi,
    private val apiKey: String,
    model: String,
    private val recipeRepository: RecipeRepository,
    modelStateStore: ModelStateStore = InMemoryModelStateStore(),
    now: () -> Long = System::currentTimeMillis
) : MealSuggestionRepository {

    private val modelPool = GeminiModelPool(
        api = api,
        apiKey = apiKey,
        configuredModels = model,
        store = modelStateStore,
        now = now
    )

    override suspend fun suggestMeals(request: SuggestionRequest): Result<SuggestionResult> {
        if (apiKey.isBlank()) {
            return Result.failure(
                SuggestionException(SuggestionMessages.MISSING_API_KEY, SuggestionErrorType.CONFIG)
            )
        }
        if (!request.hasInput) {
            return Result.failure(SuggestionException(SuggestionMessages.NO_INPUT))
        }

        val prompt = SuggestionPrompt.buildRequest(request)
        val tried = mutableSetOf<String>()
        var lastError: SuggestionException? = null
        var timeouts = 0

        repeat(MAX_MODEL_ATTEMPTS) {
            val pool = try {
                modelPool.activeModels()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return Result.failure(e.toSuggestionException())
            }
            if (pool.isEmpty()) return Result.failure(noUsableModel(lastError))

            val model = pool.firstOrNull { it !in tried && modelPool.blockOf(it) == null }
                ?: return Result.failure(allModelsBusy(pool, lastError))
            tried += model

            val error = try {
                val response = api.generateContent(model = model, apiKey = apiKey, request = prompt)
                val suggestions = SuggestionPrompt.parseSuggestions(SuggestionPrompt.extractText(response))
                    .take(request.maxSuggestions.coerceAtLeast(1))
                if (suggestions.isEmpty()) {
                    return Result.failure(
                        SuggestionException(SuggestionMessages.NO_SUGGESTION, SuggestionErrorType.CONTENT)
                    )
                }
                return Result.success(SuggestionResult(attachRecipes(suggestions), model))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.toSuggestionException()
            }

            // Lỗi riêng của model này thì thử model kế tiếp; lỗi chung (key sai, mất mạng...) thì dừng.
            when {
                error.modelUnavailable -> modelPool.markUnavailable(model)
                error.type == SuggestionErrorType.RATE_LIMITED -> modelPool.markRateLimited(
                    model,
                    error.retryAfterSeconds ?: DEFAULT_RETRY_AFTER_SECONDS
                )
                error.type == SuggestionErrorType.DAILY_QUOTA ->
                    modelPool.markDailyQuota(model, error.retryAfterSeconds)
                error.type == SuggestionErrorType.SERVER -> Unit
                error.type == SuggestionErrorType.TIMEOUT && ++timeouts < MAX_TIMEOUTS -> Unit
                else -> return Result.failure(error)
            }
            lastError = error
        }
        return Result.failure(lastError ?: SuggestionException(SuggestionMessages.UNKNOWN))
    }

    private fun noUsableModel(lastError: SuggestionException?): SuggestionException =
        if (!modelPool.isAuto && lastError != null) {
            lastError
        } else {
            SuggestionException(SuggestionMessages.NO_USABLE_MODEL, SuggestionErrorType.CONFIG)
        }

    /** Mọi model trong nhóm đều đang phải chờ (hoặc đã thử và lỗi). */
    private suspend fun allModelsBusy(
        pool: List<String>,
        lastError: SuggestionException?
    ): SuggestionException {
        val blocks = pool.mapNotNull { modelPool.blockOf(it) }
        val rateLimitWaits = blocks.filter { it.first == ModelBlockReason.RATE_LIMIT }.map { it.second }
        val single = pool.size == 1
        return when {
            rateLimitWaits.isNotEmpty() -> SuggestionException(
                if (single) SuggestionMessages.RATE_LIMITED else SuggestionMessages.ALL_MODELS_LIMITED,
                SuggestionErrorType.RATE_LIMITED,
                retryAfterSeconds = rateLimitWaits.min()
            )
            blocks.isNotEmpty() && blocks.all { it.first == ModelBlockReason.DAILY_QUOTA } &&
                blocks.size == pool.size -> SuggestionException(
                if (single) SuggestionMessages.DAILY_QUOTA else SuggestionMessages.ALL_MODELS_DAILY_QUOTA,
                SuggestionErrorType.DAILY_QUOTA
            )
            else -> lastError ?: SuggestionException(SuggestionMessages.UNKNOWN)
        }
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

    private companion object {
        /** Đủ để bỏ qua vài model không miễn phí mà vẫn không bắt người dùng chờ quá lâu. */
        const val MAX_MODEL_ATTEMPTS = 6

        /** Mỗi lần quá giờ mất khoảng 45 giây, nên chỉ thử thêm một model rồi báo lỗi. */
        const val MAX_TIMEOUTS = 2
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
