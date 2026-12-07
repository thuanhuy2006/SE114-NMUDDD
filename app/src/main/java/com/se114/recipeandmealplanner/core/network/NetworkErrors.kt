package com.se114.recipeandmealplanner.core.network

import com.google.gson.JsonParseException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Lỗi đã được chuyển sang câu thông báo tiếng Việt để UI hiển thị trực tiếp trong ErrorRetryState.
 */
class RecipeLoadException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Gọi API an toàn: bắt lỗi mạng/HTTP/JSON và trả về [Result] mang thông báo thân thiện.
 * CancellationException luôn được ném lại để không phá vỡ cơ chế hủy coroutine.
 */
suspend fun <T> safeApiCall(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e.toRecipeLoadException())
    }

fun Throwable.toRecipeLoadException(): Throwable = when (this) {
    is RecipeLoadException, is NoSuchElementException -> this
    is SocketTimeoutException -> RecipeLoadException(
        "Máy chủ phản hồi quá lâu. Vui lòng thử lại.", this
    )
    is IOException -> RecipeLoadException(
        "Không có kết nối Internet. Vui lòng kiểm tra mạng và thử lại.", this
    )
    is HttpException -> RecipeLoadException(
        "Máy chủ công thức đang gặp sự cố (mã ${code()}). Vui lòng thử lại sau.", this
    )
    is JsonParseException -> RecipeLoadException(
        "Dữ liệu công thức trả về không hợp lệ.", this
    )
    else -> RecipeLoadException(
        "Đã xảy ra lỗi khi tải công thức. Vui lòng thử lại.", this
    )
}
