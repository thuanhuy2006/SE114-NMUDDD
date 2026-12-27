package com.se114.recipeandmealplanner.core.ai.dto

/**
 * DTO cho endpoint `models/{model}:generateContent` của Gemini API (REST, bản v1beta).
 * Tài liệu: https://ai.google.dev/api/generate-content
 *
 * Mọi trường phản hồi đều nullable vì Gson không dùng giá trị mặc định của Kotlin
 * và Gemini có thể bỏ trống trường khi bị chặn an toàn hoặc hết token.
 */
data class GenerateContentRequest(
    val contents: List<Content>,
    val systemInstruction: Content? = null,
    val generationConfig: GenerationConfig? = null
)

data class Content(
    val parts: List<Part>,
    val role: String? = null
)

data class Part(
    val text: String? = null,
    /** true nếu là phần "suy nghĩ" của model (không phải câu trả lời); chỉ có trong phản hồi. */
    val thought: Boolean? = null
)

data class GenerationConfig(
    val temperature: Double? = null,
    val maxOutputTokens: Int? = null,
    /** "application/json" để Gemini trả về JSON thuần, không kèm lời dẫn. */
    val responseMimeType: String? = null
)

data class GenerateContentResponse(
    val candidates: List<Candidate>? = null,
    val promptFeedback: PromptFeedback? = null
)

data class Candidate(
    val content: Content? = null,
    val finishReason: String? = null
)

data class PromptFeedback(
    val blockReason: String? = null
)
