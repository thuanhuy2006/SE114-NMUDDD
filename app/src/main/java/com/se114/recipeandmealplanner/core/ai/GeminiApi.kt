package com.se114.recipeandmealplanner.core.ai

import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentRequest
import com.se114.recipeandmealplanner.core.ai.dto.GenerateContentResponse
import com.se114.recipeandmealplanner.core.ai.dto.ListModelsResponse
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/**
 * Gọi thẳng Gemini API của Google bằng API key (không qua dịch vụ trung gian nào khác).
 *
 * API key gửi trong header `x-goog-api-key` thay vì query `?key=` để không bị ghi ra log URL.
 */
interface GeminiApi {

    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Header(API_KEY_HEADER) apiKey: String,
        @Body request: GenerateContentRequest
    ): GenerateContentResponse

    /** Danh sách model mà API key này gọi được, dùng cho chế độ tự chọn model. */
    @GET("v1beta/models")
    suspend fun listModels(
        @Header(API_KEY_HEADER) apiKey: String,
        @Query("pageSize") pageSize: Int = MODELS_PAGE_SIZE,
        @Query("pageToken") pageToken: String? = null
    ): ListModelsResponse

    companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/"
        const val API_KEY_HEADER = "x-goog-api-key"

        /**
         * Giá trị mặc định của `GEMINI_MODEL`: app tự hỏi Google danh sách model và dùng
         * các model miễn phí mới nhất, không ghi cứng tên model nào.
         */
        const val AUTO_MODEL = "auto"

        const val MODELS_PAGE_SIZE = 1000

        /** AI cần nhiều thời gian hơn TheMealDB nên đặt timeout dài hơn. */
        private const val TIMEOUT_SECONDS = 45L

        fun create(baseUrl: String = BASE_URL): GeminiApi {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader(API_KEY_HEADER)
            }

            val client = OkHttpClient.Builder()
                .connectTimeout(15L, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()

            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(GeminiApi::class.java)
        }
    }
}
