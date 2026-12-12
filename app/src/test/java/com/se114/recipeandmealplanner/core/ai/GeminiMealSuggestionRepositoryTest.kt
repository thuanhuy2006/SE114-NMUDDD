package com.se114.recipeandmealplanner.core.ai

import com.google.gson.JsonParseException
import com.se114.recipeandmealplanner.core.ai.dto.Candidate
import com.se114.recipeandmealplanner.core.ai.dto.Content
import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentRequest
import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentResponse
import com.se114.recipeandmealplanner.core.ai.dto.Part
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

/** Gemini API giả: trả câu trả lời cố định hoặc ném lỗi, ghi lại model/key/request đã nhận. */
private class FakeGeminiApi(
    var answer: String = "",
    var error: Exception? = null
) : GeminiApi {
    val calls = mutableListOf<Triple<String, String, GenerateContentRequest>>()

    override suspend fun generateContent(
        model: String,
        apiKey: String,
        request: GenerateContentRequest
    ): GenerateContentResponse {
        calls += Triple(model, apiKey, request)
        error?.let { throw it }
        return GenerateContentResponse(
            candidates = listOf(
                Candidate(content = Content(parts = listOf(Part(text = answer))), finishReason = "STOP")
            )
        )
    }
}

class GeminiMealSuggestionRepositoryTest {

    private val twoDishes = """
        {"suggestions":[
          {"dishName":"Gà sốt teriyaki","englishName":"Teriyaki","reason":"Có sẵn ức gà",
           "availableIngredients":["Ức gà"],"missingIngredients":["Mật ong"],"cookingMinutes":25},
          {"dishName":"Món lạ","englishName":"Unknown Dish","reason":"Thử món mới"}
        ]}
    """.trimIndent()

    private fun repository(
        api: GeminiApi,
        apiKey: String = "test-key",
        model: String = "test-model",
        recipes: FakeRecipeRepository = FakeRecipeRepository()
    ) = GeminiMealSuggestionRepository(api, apiKey, model, recipes)

    @Test
    fun missingApiKey_failsWithoutCallingGemini() = runTest {
        val api = FakeGeminiApi(answer = twoDishes)

        val result = repository(api, apiKey = " ").suggestMeals(SuggestionRequest(preference = "gà"))

        assertEquals(SuggestionMessages.MISSING_API_KEY, result.exceptionOrNull()?.message)
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun noInput_failsWithoutCallingGemini() = runTest {
        val api = FakeGeminiApi(answer = twoDishes)

        val result = repository(api).suggestMeals(SuggestionRequest(preference = "   "))

        assertEquals(SuggestionMessages.NO_INPUT, result.exceptionOrNull()?.message)
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun success_sendsKeyAndModel_andAttachesTheMealDbRecipeWhenFound() = runTest {
        val api = FakeGeminiApi(answer = twoDishes)

        val result = repository(api).suggestMeals(
            SuggestionRequest(preference = "món gà", shoppingItems = listOf("Ức gà"))
        )

        val suggestions = result.getOrThrow()
        assertEquals(listOf("Gà sốt teriyaki", "Món lạ"), suggestions.map { it.dishName })
        assertEquals("52772", suggestions[0].recipe?.idMeal)
        assertNull(suggestions[1].recipe)

        val (model, key, request) = api.calls.single()
        assertEquals("test-model", model)
        assertEquals("test-key", key)
        assertTrue(request.contents.single().parts.single().text!!.contains("- Ức gà"))
    }

    @Test
    fun blankModel_fallsBackToDefaultModel() = runTest {
        val api = FakeGeminiApi(answer = twoDishes)

        repository(api, model = "").suggestMeals(SuggestionRequest(preference = "gà"))

        assertEquals(GeminiApi.DEFAULT_MODEL, api.calls.single().first)
    }

    @Test
    fun recipeLookupFails_suggestionsStillReturnedWithoutRecipe() = runTest {
        val recipes = FakeRecipeRepository().apply { shouldFailNextRequest = true }

        val result = repository(FakeGeminiApi(answer = twoDishes), recipes = recipes)
            .suggestMeals(SuggestionRequest(preference = "gà"))

        assertEquals(2, result.getOrThrow().size)
    }

    @Test
    fun respectsMaxSuggestions() = runTest {
        val result = repository(FakeGeminiApi(answer = twoDishes))
            .suggestMeals(SuggestionRequest(preference = "gà", maxSuggestions = 1))

        assertEquals(listOf("Gà sốt teriyaki"), result.getOrThrow().map { it.dishName })
    }

    @Test
    fun emptySuggestionList_failsWithFriendlyMessage() = runTest {
        val result = repository(FakeGeminiApi(answer = "{\"suggestions\":[]}"))
            .suggestMeals(SuggestionRequest(preference = "gà"))

        assertEquals(SuggestionMessages.NO_SUGGESTION, result.exceptionOrNull()?.message)
    }

    @Test
    fun invalidJson_failsWithFormatMessage() = runTest {
        val result = repository(FakeGeminiApi(answer = "không phải JSON"))
            .suggestMeals(SuggestionRequest(preference = "gà"))

        assertEquals(SuggestionMessages.INVALID_FORMAT, result.exceptionOrNull()?.message)
    }

    @Test
    fun networkAndHttpErrors_areMappedToVietnameseMessages() = runTest {
        suspend fun messageFor(error: Exception): String? =
            repository(FakeGeminiApi(error = error))
                .suggestMeals(SuggestionRequest(preference = "gà"))
                .exceptionOrNull()?.message

        assertEquals(SuggestionMessages.OFFLINE, messageFor(IOException("offline")))
        assertEquals(SuggestionMessages.RATE_LIMITED, messageFor(httpError(429)))
        assertEquals(SuggestionMessages.FORBIDDEN, messageFor(httpError(403)))
        assertEquals(SuggestionMessages.MODEL_NOT_FOUND, messageFor(httpError(404)))
        assertEquals(SuggestionMessages.BAD_REQUEST, messageFor(httpError(400)))
        assertEquals(
            SuggestionMessages.INVALID_KEY,
            messageFor(httpError(400, """{"error":{"status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}"""))
        )
        assertTrue(messageFor(httpError(503))!!.contains("503"))
    }

    @Test
    fun errors_carryTypeSoTheScreenCanShowTheRightNotice() = runTest {
        suspend fun errorFor(error: Exception): SuggestionException =
            repository(FakeGeminiApi(error = error))
                .suggestMeals(SuggestionRequest(preference = "gà"))
                .exceptionOrNull() as SuggestionException

        assertEquals(SuggestionErrorType.OFFLINE, errorFor(IOException("offline")).type)
        assertEquals(SuggestionErrorType.TIMEOUT, errorFor(SocketTimeoutException("slow")).type)
        assertEquals(SuggestionErrorType.CONFIG, errorFor(httpError(403)).type)
        assertEquals(SuggestionErrorType.SERVER, errorFor(httpError(503)).type)
        assertEquals(
            SuggestionErrorType.CONTENT,
            errorFor(JsonParseException("bad json")).type
        )
        val missingKey = GeminiMealSuggestionRepository(FakeGeminiApi(), "", "", FakeRecipeRepository())
            .suggestMeals(SuggestionRequest(preference = "gà"))
            .exceptionOrNull() as SuggestionException
        assertEquals(SuggestionErrorType.CONFIG, missingKey.type)
    }

    @Test
    fun rateLimited_readsRetryDelayFromGeminiBody() = runTest {
        val body = """{"error":{"code":429,"status":"RESOURCE_EXHAUSTED","details":[
            {"@type":"type.googleapis.com/google.rpc.QuotaFailure","violations":[
              {"quotaId":"GenerateRequestsPerMinutePerProjectPerModel-FreeTier"}]},
            {"@type":"type.googleapis.com/google.rpc.RetryInfo","retryDelay":"41s"}]}}"""
        val error = repository(FakeGeminiApi(error = httpError(429, body)))
            .suggestMeals(SuggestionRequest(preference = "gà"))
            .exceptionOrNull() as SuggestionException

        assertEquals(SuggestionErrorType.RATE_LIMITED, error.type)
        assertEquals(41, error.retryAfterSeconds)
        assertEquals(SuggestionMessages.RATE_LIMITED, error.message)
    }

    @Test
    fun rateLimited_prefersRetryAfterHeader_andFallsBackToDefault() = runTest {
        val raw = okhttp3.Response.Builder()
            .code(429)
            .message("Too Many Requests")
            .protocol(Protocol.HTTP_1_1)
            .request(Request.Builder().url("https://example.com/").build())
            .header("Retry-After", "12")
            .build()
        val withHeader = HttpException(
            Response.error<Any>("{}".toResponseBody("application/json".toMediaType()), raw)
        )
        val fromHeader = repository(FakeGeminiApi(error = withHeader))
            .suggestMeals(SuggestionRequest(preference = "gà"))
            .exceptionOrNull() as SuggestionException
        assertEquals(12, fromHeader.retryAfterSeconds)

        val noHint = repository(FakeGeminiApi(error = httpError(429)))
            .suggestMeals(SuggestionRequest(preference = "gà"))
            .exceptionOrNull() as SuggestionException
        assertEquals(DEFAULT_RETRY_AFTER_SECONDS, noHint.retryAfterSeconds)
    }

    @Test
    fun dailyQuota_isReportedSeparately_withoutCountdown() = runTest {
        val body = """{"error":{"code":429,"status":"RESOURCE_EXHAUSTED","details":[
            {"@type":"type.googleapis.com/google.rpc.QuotaFailure","violations":[
              {"quotaId":"GenerateRequestsPerDayPerProjectPerModel-FreeTier"}]}]}}"""
        val error = repository(FakeGeminiApi(error = httpError(429, body)))
            .suggestMeals(SuggestionRequest(preference = "gà"))
            .exceptionOrNull() as SuggestionException

        assertEquals(SuggestionErrorType.DAILY_QUOTA, error.type)
        assertEquals(SuggestionMessages.DAILY_QUOTA, error.message)
        assertNull(error.retryAfterSeconds)
    }

    @Test
    fun pickBestMatch_prefersExactThenContainedName() {
        fun recipe(id: String, name: String) =
            Recipe(id, name, "", "", "", "", emptyList())
        val list = listOf(recipe("1", "Beef Pho Soup"), recipe("2", "Chicken Pho"), recipe("3", "Pho"))

        assertEquals("3", pickBestMatch("pho", list)?.idMeal)
        assertEquals("2", pickBestMatch("Chicken Pho", list)?.idMeal)
        assertEquals("1", pickBestMatch("Vietnamese Noodles", list)?.idMeal)
        assertNull(pickBestMatch("", list))
        assertNull(pickBestMatch("pho", emptyList()))
    }

    private fun httpError(code: Int, body: String = "{}"): HttpException =
        HttpException(Response.error<Any>(code, body.toResponseBody("application/json".toMediaType())))
}
