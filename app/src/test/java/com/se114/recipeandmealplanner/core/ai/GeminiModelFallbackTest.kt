package com.se114.recipeandmealplanner.core.ai

import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

/** Tự đổi model khi model đang dùng bị giới hạn hoặc không miễn phí. */
class GeminiModelFallbackTest {

    private val answer = """{"suggestions":[{"dishName":"Phở gà","englishName":"Chicken Pho"}]}"""
    private var clock = 5_000_000L

    private val googleModels = listOf(
        textModel("gemini-4-carbon"),
        textModel("gemini-4-hydrogen"),
        textModel("gemini-3.8-flash"),
        textModel("gemini-3.6-flash"),
        textModel("gemini-3.5-flash-lite")
    )

    private fun repository(api: FakeGeminiApi, model: String = "auto") =
        GeminiMealSuggestionRepository(
            api = api,
            apiKey = "key",
            model = model,
            recipeRepository = FakeRecipeRepository(),
            now = { clock }
        )

    private val request = SuggestionRequest(preference = "món nước")

    private fun calledModels(api: FakeGeminiApi) = api.calls.map { it.first }

    @Test
    fun notFreeModel_isSkipped_andRememberedForNextRequests() = runTest {
        val api = FakeGeminiApi(answer = answer, models = googleModels).apply {
            errorsByModel["gemini-4-carbon"] = zeroQuotaError()
        }
        val repo = repository(api)

        assertEquals("gemini-4-hydrogen", repo.suggestMeals(request).getOrThrow().model)
        assertEquals("gemini-4-hydrogen", repo.suggestMeals(request).getOrThrow().model)

        // Model không miễn phí chỉ bị gọi thử đúng một lần.
        assertEquals(
            listOf("gemini-4-carbon", "gemini-4-hydrogen", "gemini-4-hydrogen"),
            calledModels(api)
        )
    }

    @Test
    fun rateLimitedModel_fallsBackToNextModel_thenComesBackAfterWait() = runTest {
        val api = FakeGeminiApi(answer = answer, models = googleModels).apply {
            errorsByModel["gemini-4-carbon"] = zeroQuotaError()
            errorsByModel["gemini-4-hydrogen"] = rateLimitError(30)
        }
        val repo = repository(api)

        assertEquals("gemini-3.8-flash", repo.suggestMeals(request).getOrThrow().model)

        api.errorsByModel.remove("gemini-4-hydrogen")
        assertEquals("gemini-3.8-flash", repo.suggestMeals(request).getOrThrow().model)

        clock += 30_000
        assertEquals("gemini-4-hydrogen", repo.suggestMeals(request).getOrThrow().model)
    }

    @Test
    fun allThreeModelsLimited_reportsShortestWait_andDoesNotUseOlderModels() = runTest {
        val api = FakeGeminiApi(answer = answer, models = googleModels).apply {
            errorsByModel["gemini-4-carbon"] = zeroQuotaError()
            errorsByModel["gemini-4-hydrogen"] = rateLimitError(40)
            errorsByModel["gemini-3.8-flash"] = rateLimitError(15)
            errorsByModel["gemini-3.6-flash"] = rateLimitError(25)
        }

        val error = repository(api).suggestMeals(request).exceptionOrNull() as SuggestionException

        assertEquals(SuggestionErrorType.RATE_LIMITED, error.type)
        assertEquals(SuggestionMessages.ALL_MODELS_LIMITED, error.message)
        assertEquals(15, error.retryAfterSeconds)
        assertEquals(
            listOf("gemini-4-carbon", "gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.6-flash"),
            calledModels(api)
        )
    }

    @Test
    fun allModelsOutForTheDay_reportsDailyQuota() = runTest {
        val daily = """{"error":{"code":429,"details":[{"violations":[
            {"quotaId":"GenerateRequestsPerDayPerProjectPerModel-FreeTier"}]}]}}"""
        val api = FakeGeminiApi(answer = answer, models = googleModels.drop(1)).apply {
            listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.6-flash").forEach {
                errorsByModel[it] = httpError(429, daily)
            }
        }

        val error = repository(api).suggestMeals(request).exceptionOrNull() as SuggestionException

        assertEquals(SuggestionErrorType.DAILY_QUOTA, error.type)
        assertEquals(SuggestionMessages.ALL_MODELS_DAILY_QUOTA, error.message)
    }

    @Test
    fun serverBusy_triesNextModel() = runTest {
        val api = FakeGeminiApi(answer = answer, models = googleModels.drop(1)).apply {
            errorsByModel["gemini-4-hydrogen"] = httpError(503)
        }

        assertEquals("gemini-3.8-flash", repository(api).suggestMeals(request).getOrThrow().model)
    }

    @Test
    fun timedOutModel_triesNextModel() = runTest {
        val api = FakeGeminiApi(answer = answer, models = googleModels.drop(1)).apply {
            errorsByModel["gemini-4-hydrogen"] = SocketTimeoutException("slow")
        }

        assertEquals("gemini-3.8-flash", repository(api).suggestMeals(request).getOrThrow().model)
    }

    @Test
    fun twoTimeouts_stopSoUserDoesNotWaitForever() = runTest {
        val api = FakeGeminiApi(answer = answer, models = googleModels).apply {
            error = SocketTimeoutException("slow")
        }

        val error = repository(api).suggestMeals(request).exceptionOrNull() as SuggestionException

        assertEquals(SuggestionErrorType.TIMEOUT, error.type)
        assertEquals(listOf("gemini-4-carbon", "gemini-4-hydrogen"), calledModels(api))
    }

    @Test
    fun invalidKeyOrOffline_stopsWithoutTryingOtherModels() = runTest {
        val invalidKey = FakeGeminiApi(answer = answer, models = googleModels).apply {
            error = httpError(400, """{"error":{"details":[{"reason":"API_KEY_INVALID"}]}}""")
        }
        assertEquals(
            SuggestionMessages.INVALID_KEY,
            repository(invalidKey).suggestMeals(request).exceptionOrNull()?.message
        )
        assertEquals(1, invalidKey.calls.size)

        val offline = FakeGeminiApi(answer = answer, models = googleModels).apply {
            error = IOException("offline")
        }
        assertEquals(
            SuggestionErrorType.OFFLINE,
            (repository(offline).suggestMeals(request).exceptionOrNull() as SuggestionException).type
        )
        assertEquals(1, offline.calls.size)
    }

    @Test
    fun cannotReadModelList_withInvalidKey_reportsConfigError() = runTest {
        val api = FakeGeminiApi(answer = answer).apply {
            listError = httpError(400, """{"error":{"details":[{"reason":"API_KEY_INVALID"}]}}""")
        }

        val error = repository(api).suggestMeals(request).exceptionOrNull() as SuggestionException

        assertEquals(SuggestionErrorType.CONFIG, error.type)
        assertEquals(SuggestionMessages.INVALID_KEY, error.message)
    }

    @Test
    fun noFreeModelAtAll_reportsNoUsableModel() = runTest {
        // Mỗi lỗi HTTP chỉ đọc body được một lần, nên mỗi model cần một lỗi riêng.
        val api = FakeGeminiApi(answer = answer, models = googleModels.take(2)).apply {
            errorsByModel["gemini-4-carbon"] = zeroQuotaError()
            errorsByModel["gemini-4-hydrogen"] = zeroQuotaError()
        }

        val error = repository(api).suggestMeals(request).exceptionOrNull() as SuggestionException

        assertEquals(SuggestionMessages.NO_USABLE_MODEL, error.message)
    }

    @Test
    fun manualList_fallsBackWithinListOnly() = runTest {
        val api = FakeGeminiApi(answer = answer, models = googleModels).apply {
            errorsByModel["gemini-3.6-flash"] = rateLimitError(10)
        }

        val result = repository(api, model = "gemini-3.6-flash,gemini-3.5-flash-lite")
            .suggestMeals(request)

        assertEquals("gemini-3.5-flash-lite", result.getOrThrow().model)
        assertEquals(0, api.listCalls)
    }
}
