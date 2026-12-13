package com.se114.recipeandmealplanner.core.ai.dto

/**
 * DTO cho endpoint `GET v1beta/models` (models.list) của Gemini API.
 * Dùng để app tự tìm các model mới nhất thay vì ghi cứng tên model trong code.
 */
data class ListModelsResponse(
    val models: List<GeminiModelInfo>? = null,
    val nextPageToken: String? = null
)

data class GeminiModelInfo(
    /** Dạng "models/gemini-4-hydrogen". */
    val name: String? = null,
    val baseModelId: String? = null,
    val version: String? = null,
    val displayName: String? = null,
    /** Ví dụ ["generateContent", "countTokens"]. */
    val supportedGenerationMethods: List<String>? = null
)
