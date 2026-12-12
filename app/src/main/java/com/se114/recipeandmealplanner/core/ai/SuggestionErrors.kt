package com.se114.recipeandmealplanner.core.ai

import com.google.gson.JsonParseException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Lỗi của tính năng Gợi ý AI, đã chuyển sang câu tiếng Việt để UI hiển thị trực tiếp.
 */
class SuggestionException(message: String, cause: Throwable? = null) : Exception(message, cause)

internal object SuggestionMessages {
    const val MISSING_API_KEY =
        "Chưa cấu hình Gemini API key. Hãy thêm dòng GEMINI_API_KEY=... vào file local.properties rồi build lại app."
    const val NO_INPUT =
        "Hãy nhập mong muốn của bạn hoặc bật gợi ý theo Món yêu thích / Danh sách đi chợ."
    const val NO_SUGGESTION = "AI chưa đưa ra được món phù hợp. Hãy thử mô tả mong muốn khác."
    const val BLOCKED = "Gemini từ chối trả lời yêu cầu này. Hãy thử mô tả mong muốn khác."
    const val TOO_LONG = "Câu trả lời của AI bị cắt giữa chừng. Vui lòng thử lại."
    const val INVALID_FORMAT = "AI trả về dữ liệu không đúng định dạng. Vui lòng thử lại."
    const val TIMEOUT = "Gemini phản hồi quá lâu. Vui lòng thử lại."
    const val OFFLINE = "Không có kết nối Internet. Vui lòng kiểm tra mạng và thử lại."
    const val INVALID_KEY =
        "Gemini API key không hợp lệ. Hãy kiểm tra lại GEMINI_API_KEY trong local.properties."
    const val BAD_REQUEST = "Yêu cầu gửi tới Gemini không hợp lệ (mã 400)."
    const val FORBIDDEN =
        "API key chưa được phép dùng Gemini API. Hãy kiểm tra key trong Google AI Studio."
    const val MODEL_NOT_FOUND =
        "Không tìm thấy model Gemini đã cấu hình. Hãy kiểm tra GEMINI_MODEL trong local.properties."
    const val RATE_LIMITED = "Đã vượt giới hạn lượt gọi Gemini. Vui lòng đợi một lát rồi thử lại."
    const val UNKNOWN = "Không thể lấy gợi ý từ AI. Vui lòng thử lại."
}

internal fun Throwable.toSuggestionException(): SuggestionException = when (this) {
    is SuggestionException -> this
    is SocketTimeoutException -> SuggestionException(SuggestionMessages.TIMEOUT, this)
    is IOException -> SuggestionException(SuggestionMessages.OFFLINE, this)
    is HttpException -> SuggestionException(httpMessage(this), this)
    is JsonParseException -> SuggestionException(SuggestionMessages.INVALID_FORMAT, this)
    else -> SuggestionException(SuggestionMessages.UNKNOWN, this)
}

private fun httpMessage(error: HttpException): String {
    val code = error.code()
    return when {
        code == 400 && error.isInvalidApiKey() -> SuggestionMessages.INVALID_KEY
        code == 400 -> SuggestionMessages.BAD_REQUEST
        code == 401 || code == 403 -> SuggestionMessages.FORBIDDEN
        code == 404 -> SuggestionMessages.MODEL_NOT_FOUND
        code == 429 -> SuggestionMessages.RATE_LIMITED
        code in 500..599 -> "Máy chủ Gemini đang bận (mã $code). Vui lòng thử lại sau."
        else -> "Gemini trả về lỗi (mã $code). Vui lòng thử lại sau."
    }
}

/** Gemini trả 400 kèm lý do "API_KEY_INVALID" khi key sai. */
private fun HttpException.isInvalidApiKey(): Boolean {
    val body = runCatching { response()?.errorBody()?.string() }.getOrNull().orEmpty()
    return body.contains("API_KEY_INVALID") || body.contains("API key not valid", ignoreCase = true)
}
