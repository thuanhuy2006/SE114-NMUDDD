package com.se114.recipeandmealplanner.core.ai

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.se114.recipeandmealplanner.core.ai.dto.Candidate
import com.se114.recipeandmealplanner.core.ai.dto.Content
import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentResponse
import com.se114.recipeandmealplanner.core.ai.dto.Part
import com.se114.recipeandmealplanner.core.ai.dto.PromptFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionPromptTest {

    @Test
    fun parse_readsSuggestionsObject() {
        val json = """
            {"suggestions":[{"dishName":"Gà sốt teriyaki","englishName":"Chicken Teriyaki",
            "reason":"Dùng ức gà có sẵn","availableIngredients":["Ức gà"," "],
            "missingIngredients":["Mật ong","mật ong"],"cookingMinutes":25}]}
        """.trimIndent()

        val result = SuggestionPrompt.parseSuggestions(json)

        assertEquals(1, result.size)
        val first = result.single()
        assertEquals("Gà sốt teriyaki", first.dishName)
        assertEquals("Chicken Teriyaki", first.englishName)
        assertEquals(listOf("Ức gà"), first.availableIngredients)
        assertEquals(listOf("Mật ong"), first.missingIngredients)
        assertEquals(25, first.cookingMinutes)
        assertNull(first.recipe)
    }

    @Test
    fun parse_acceptsCodeFenceAndTopLevelArray() {
        val fenced = "```json\n[{\"dishName\":\"Phở bò\",\"englishName\":\"Beef Pho\"}]\n```"

        val result = SuggestionPrompt.parseSuggestions(fenced)

        assertEquals(listOf("Phở bò"), result.map { it.dishName })
        assertTrue(result.single().missingIngredients.isEmpty())
    }

    @Test
    fun parse_skipsUnnamedAndDuplicateDishes_andReadsMinutesFromText() {
        val json = """
            Đây là gợi ý: {"suggestions":[
              {"dishName":"","englishName":"Nothing"},
              {"dishName":"Canh chua","cookingMinutes":"20-30 phút"},
              {"dishName":"canh chua","cookingMinutes":15},
              {"dishName":"Cơm chiên","cookingMinutes":-5}
            ]}
        """.trimIndent()

        val result = SuggestionPrompt.parseSuggestions(json)

        assertEquals(listOf("Canh chua", "Cơm chiên"), result.map { it.dishName })
        assertEquals(20, result[0].cookingMinutes)
        assertNull(result[1].cookingMinutes)
    }

    @Test
    fun parse_invalidJson_throwsJsonParseException() {
        assertThrows(JsonParseException::class.java) {
            SuggestionPrompt.parseSuggestions("Xin lỗi, tôi không thể gợi ý.")
        }
        assertThrows(JsonParseException::class.java) {
            SuggestionPrompt.parseSuggestions("{\"items\":[]}")
        }
    }

    @Test
    fun userPrompt_includesPreferenceFavoritesAndShopping_withLimits() {
        val manyItems = (1..50).map { "Nguyên liệu $it" } + listOf("  ", "nguyên liệu 1")
        val request = SuggestionRequest(
            preference = "  món nhẹ, nhiều rau  ",
            favoriteDishes = listOf("Gà Teriyaki"),
            shoppingItems = manyItems
        )

        val prompt = SuggestionPrompt.buildUserPrompt(request)

        assertTrue(prompt.contains("Mong muốn của người dùng: món nhẹ, nhiều rau"))
        assertTrue(prompt.contains("- Gà Teriyaki"))
        assertTrue(prompt.contains("- Nguyên liệu 30"))
        assertFalse(prompt.contains("- Nguyên liệu 31"))
        assertTrue(prompt.contains("tối đa 5 món"))
    }

    @Test
    fun userPrompt_withoutContext_omitsEmptySections() {
        val prompt = SuggestionPrompt.buildUserPrompt(SuggestionRequest(preference = "bún"))

        assertFalse(prompt.contains("yêu thích"))
        assertFalse(prompt.contains("đi chợ"))
    }

    @Test
    fun userPrompt_withHomeCountry_asksForLocalDishes() {
        val prompt = SuggestionPrompt.buildUserPrompt(
            SuggestionRequest(preference = "món nước", homeCountry = "Việt Nam")
        )
        assertTrue(prompt.contains("Quốc gia của người dùng: Việt Nam"))
        assertTrue(prompt.contains("Ưu tiên món bản địa"))
    }

    @Test
    fun userPrompt_withoutHomeCountry_doesNotMentionLocalDishes() {
        assertFalse(SuggestionPrompt.buildUserPrompt(SuggestionRequest("bún")).contains("bản địa"))
    }

    @Test
    fun request_serializesJsonModeAndSystemInstruction() {
        val body = Gson().toJson(SuggestionPrompt.buildRequest(SuggestionRequest(preference = "bún")))

        assertTrue(body.contains("\"responseMimeType\":\"application/json\""))
        assertTrue(body.contains("\"systemInstruction\""))
        assertTrue(body.contains("\"role\":\"user\""))
        assertFalse(body.contains("thought"))
    }

    @Test
    fun extractText_joinsAnswerParts_andSkipsThoughts() {
        val response = GenerateContentResponse(
            candidates = listOf(
                Candidate(
                    content = Content(
                        parts = listOf(
                            Part(text = "đang suy nghĩ", thought = true),
                            Part(text = "{\"suggestions\":"),
                            Part(text = "[]}")
                        )
                    ),
                    finishReason = "STOP"
                )
            )
        )

        assertEquals("{\"suggestions\":[]}", SuggestionPrompt.extractText(response))
    }

    @Test
    fun extractText_blockedOrCutOff_throwsFriendlyMessage() {
        val blocked = GenerateContentResponse(promptFeedback = PromptFeedback(blockReason = "SAFETY"))
        val cutOff = GenerateContentResponse(
            candidates = listOf(Candidate(content = null, finishReason = "MAX_TOKENS"))
        )
        val empty = GenerateContentResponse(candidates = emptyList())

        assertEquals(
            SuggestionMessages.BLOCKED,
            assertThrows(SuggestionException::class.java) { SuggestionPrompt.extractText(blocked) }.message
        )
        assertEquals(
            SuggestionMessages.TOO_LONG,
            assertThrows(SuggestionException::class.java) { SuggestionPrompt.extractText(cutOff) }.message
        )
        assertEquals(
            SuggestionMessages.NO_SUGGESTION,
            assertThrows(SuggestionException::class.java) { SuggestionPrompt.extractText(empty) }.message
        )
    }
}
