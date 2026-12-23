package com.se114.recipeandmealplanner.core.ai

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.se114.recipeandmealplanner.core.ai.dto.Content
import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentRequest
import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentResponse
import com.se114.recipeandmealplanner.core.ai.dto.GenerationConfig
import com.se114.recipeandmealplanner.core.ai.dto.Part

/**
 * Dựng câu lệnh (prompt) gửi Gemini và đọc câu trả lời JSON thành [MealSuggestion].
 * Tách riêng khỏi repository để Unit Test được mà không cần mạng.
 */
internal object SuggestionPrompt {

    /** Giới hạn độ dài dữ liệu gửi đi để tiết kiệm token và tránh prompt quá dài. */
    const val MAX_PREFERENCE_LENGTH = 300
    const val MAX_CONTEXT_ITEMS = 30
    const val MAX_ITEM_LENGTH = 60

    private const val TEMPERATURE = 0.8

    val SYSTEM_INSTRUCTION = """
        Bạn là trợ lý nấu ăn trong ứng dụng Recipe & Meal Planner.
        Nhiệm vụ: gợi ý các món ăn phù hợp với mong muốn, khẩu vị và nguyên liệu của người dùng.
        Quy tắc:
        - Viết dishName, reason và tên nguyên liệu bằng tiếng Việt, ngắn gọn.
        - englishName là tên món phổ biến bằng tiếng Anh (2 đến 4 từ, ví dụ "Chicken Teriyaki")
          để ứng dụng tìm công thức trên TheMealDB.
        - Ưu tiên món dùng được nguyên liệu trong danh sách đi chợ và hợp khẩu vị các món yêu thích.
        - availableIngredients chỉ gồm nguyên liệu có trong danh sách đi chợ của người dùng;
          missingIngredients là nguyên liệu chính còn thiếu.
        - Không gợi ý món nguy hiểm hoặc không ăn được. Không thêm lời dẫn ngoài JSON.
        - Chỉ trả về đúng một đối tượng JSON theo mẫu:
          {"suggestions":[{"dishName":"","englishName":"","reason":"","availableIngredients":[""],"missingIngredients":[""],"cookingMinutes":30}]}
    """.trimIndent()

    fun buildRequest(request: SuggestionRequest): GenerateContentRequest =
        GenerateContentRequest(
            contents = listOf(
                Content(role = "user", parts = listOf(Part(text = buildUserPrompt(request))))
            ),
            systemInstruction = Content(parts = listOf(Part(text = SYSTEM_INSTRUCTION))),
            generationConfig = GenerationConfig(
                temperature = TEMPERATURE,
                responseMimeType = "application/json"
            )
        )

    fun buildUserPrompt(request: SuggestionRequest): String = buildString {
        val count = request.maxSuggestions.coerceIn(1, SuggestionRequest.DEFAULT_MAX_SUGGESTIONS)
        appendLine("Hãy gợi ý tối đa $count món ăn.")

        val preference = request.preference.trim().take(MAX_PREFERENCE_LENGTH)
        appendLine()
        appendLine("Mong muốn của người dùng: ${preference.ifEmpty { "(không có, hãy tự chọn món phù hợp)" }}")

        val homeCountry = request.homeCountry.trim().take(MAX_ITEM_LENGTH)
        if (homeCountry.isNotEmpty()) {
            appendLine()
            appendLine("Quốc gia của người dùng: $homeCountry")
            appendLine(
                "Ưu tiên món bản địa của quốc gia này vì nguyên liệu và cách nấu quen thuộc, " +
                    "trừ khi mong muốn ở trên nhắc tới món của nước khác."
            )
        }

        val favorites = request.favoriteDishes.cleanItems()
        if (favorites.isNotEmpty()) {
            appendLine()
            appendLine("Các món người dùng đã lưu yêu thích:")
            favorites.forEach { appendLine("- $it") }
        }

        val shopping = request.shoppingItems.cleanItems()
        if (shopping.isNotEmpty()) {
            appendLine()
            appendLine("Nguyên liệu trong danh sách đi chợ của người dùng:")
            shopping.forEach { appendLine("- $it") }
        }
    }.trimEnd()

    private fun List<String>.cleanItems(): List<String> =
        asSequence()
            .map { it.replace(Regex("\\s+"), " ").trim().take(MAX_ITEM_LENGTH) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(MAX_CONTEXT_ITEMS)
            .toList()

    /** Lấy phần chữ trả lời của Gemini; ném [SuggestionException] khi bị chặn hoặc rỗng. */
    fun extractText(response: GenerateContentResponse): String {
        if (response.promptFeedback?.blockReason != null) {
            throw SuggestionException(SuggestionMessages.BLOCKED, SuggestionErrorType.CONTENT)
        }
        val candidate = response.candidates?.firstOrNull()
            ?: throw SuggestionException(SuggestionMessages.NO_SUGGESTION, SuggestionErrorType.CONTENT)
        val text = candidate.content?.parts.orEmpty()
            .filter { it.thought != true }
            .mapNotNull { it.text }
            .joinToString("")
        if (text.isNotBlank()) return text

        throw SuggestionException(
            when (candidate.finishReason) {
                "SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII" -> SuggestionMessages.BLOCKED
                "MAX_TOKENS" -> SuggestionMessages.TOO_LONG
                else -> SuggestionMessages.NO_SUGGESTION
            },
            SuggestionErrorType.CONTENT
        )
    }

    /**
     * Đọc JSON của AI. Chấp nhận cả khi AI bọc JSON trong ```json ... ``` hoặc trả về mảng trực tiếp.
     * Bỏ qua món thiếu tên và món trùng tên.
     */
    fun parseSuggestions(rawText: String): List<MealSuggestion> {
        val root = JsonParser.parseString(extractJson(rawText))
        val array: JsonArray = when {
            root.isJsonArray -> root.asJsonArray
            root.isJsonObject && root.asJsonObject.get("suggestions")?.isJsonArray == true ->
                root.asJsonObject.getAsJsonArray("suggestions")
            else -> throw JsonParseException("Thiếu mảng suggestions trong câu trả lời của AI")
        }
        return array
            .mapNotNull { element -> element.takeIf { it.isJsonObject }?.asJsonObject?.toSuggestion() }
            .distinctBy { it.dishName.lowercase() }
    }

    private fun extractJson(rawText: String): String {
        val text = rawText.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (text.startsWith("{") || text.startsWith("[")) return text
        val start = text.indexOfFirst { it == '{' || it == '[' }
        val end = text.indexOfLast { it == '}' || it == ']' }
        if (start < 0 || end <= start) throw JsonParseException("Câu trả lời của AI không chứa JSON")
        return text.substring(start, end + 1)
    }

    private fun JsonObject.toSuggestion(): MealSuggestion? {
        val dishName = string("dishName")
        if (dishName.isEmpty()) return null
        return MealSuggestion(
            dishName = dishName,
            englishName = string("englishName"),
            reason = string("reason"),
            availableIngredients = stringList("availableIngredients"),
            missingIngredients = stringList("missingIngredients"),
            cookingMinutes = minutes("cookingMinutes")
        )
    }

    private fun JsonObject.string(key: String): String =
        get(key)?.takeIf(JsonElement::isJsonPrimitive)?.asString?.trim().orEmpty()

    private fun JsonObject.stringList(key: String): List<String> {
        val element = get(key) ?: return emptyList()
        if (!element.isJsonArray) return emptyList()
        return element.asJsonArray
            .filter(JsonElement::isJsonPrimitive)
            .map { it.asString.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
    }

    private fun JsonObject.minutes(key: String): Int? {
        val primitive = get(key)?.takeIf(JsonElement::isJsonPrimitive)?.asJsonPrimitive ?: return null
        val value = when {
            primitive.isNumber -> primitive.asDouble.toInt()
            // "20-30 phút" -> 20: lấy cụm số đầu tiên.
            primitive.isString -> Regex("\\d+").find(primitive.asString)?.value?.toIntOrNull()
            else -> null
        }
        return value?.takeIf { it in 1..MAX_COOKING_MINUTES }
    }

    private const val MAX_COOKING_MINUTES = 24 * 60
}
