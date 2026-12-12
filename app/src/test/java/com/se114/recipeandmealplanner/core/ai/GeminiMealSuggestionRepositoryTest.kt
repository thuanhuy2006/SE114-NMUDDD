package com.se114.recipeandmealplanner.core.ai

import com.se114.recipeandmealplanner.core.ai.dto.Candidate
import com.se114.recipeandmealplanner.core.ai.dto.Content
import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentRequest
import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentResponse
import com.se114.recipeandmealplanner.core.ai.dto.Part
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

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
