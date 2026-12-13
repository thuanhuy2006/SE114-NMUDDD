package com.se114.recipeandmealplanner.core.ai

import com.se114.recipeandmealplanner.core.ai.dto.Candidate
import com.se114.recipeandmealplanner.core.ai.dto.Content
import com.se114.recipeandmealplanner.core.ai.dto.GeminiModelInfo
import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentRequest
import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentResponse
import com.se114.recipeandmealplanner.core.ai.dto.ListModelsResponse
import com.se114.recipeandmealplanner.core.ai.dto.Part
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response

/**
 * Gemini API giả: trả câu trả lời cố định hoặc ném lỗi (chung hoặc theo từng model),
 * trả danh sách model giả cho chế độ tự chọn, và ghi lại các lần gọi.
 */
internal class FakeGeminiApi(
    var answer: String = "",
    var error: Exception? = null,
    var models: List<GeminiModelInfo> = emptyList(),
    var listError: Exception? = null
) : GeminiApi {
    val calls = mutableListOf<Triple<String, String, GenerateContentRequest>>()
    val errorsByModel = mutableMapOf<String, Exception>()
    var listCalls = 0

    override suspend fun generateContent(
        model: String,
        apiKey: String,
        request: GenerateContentRequest
    ): GenerateContentResponse {
        calls += Triple(model, apiKey, request)
        error?.let { throw it }
        errorsByModel[model]?.let { throw it }
        return GenerateContentResponse(
            candidates = listOf(
                Candidate(content = Content(parts = listOf(Part(text = answer))), finishReason = "STOP")
            )
        )
    }

    override suspend fun listModels(
        apiKey: String,
        pageSize: Int,
        pageToken: String?
    ): ListModelsResponse {
        listCalls++
        listError?.let { throw it }
        return ListModelsResponse(models = models)
    }
}

internal fun textModel(id: String) = GeminiModelInfo(
    name = "models/$id",
    supportedGenerationMethods = listOf("generateContent", "countTokens")
)

internal fun httpError(code: Int, body: String = "{}"): HttpException =
    HttpException(Response.error<Any>(code, body.toResponseBody("application/json".toMediaType())))

/** Lỗi 429 của model không có gói miễn phí (hạn mức bằng 0). */
internal fun zeroQuotaError(): HttpException = httpError(
    429,
    """{"error":{"code":429,"message":"Quota exceeded for metric: generate_content_free_tier_requests, limit: 0","status":"RESOURCE_EXHAUSTED"}}"""
)

internal fun rateLimitError(seconds: Int): HttpException = httpError(
    429,
    """{"error":{"code":429,"status":"RESOURCE_EXHAUSTED","details":[
      {"@type":"type.googleapis.com/google.rpc.QuotaFailure","violations":[
        {"quotaId":"GenerateRequestsPerMinutePerProjectPerModel-FreeTier"}]},
      {"@type":"type.googleapis.com/google.rpc.RetryInfo","retryDelay":"${seconds}s"}]}}"""
)
