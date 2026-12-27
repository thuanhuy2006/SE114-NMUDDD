package com.se114.recipeandmealplanner.core.ai

import com.google.gson.JsonParseException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

/** Nhóm lỗi để màn hình Gợi ý AI chọn biểu tượng, tiêu đề và cách cho người dùng thử lại. */
enum class SuggestionErrorType {
    /** Gọi quá nhanh so với giới hạn mỗi phút (HTTP 429). Có thể thử lại sau vài giây. */
    RATE_LIMITED,

    /** Đã hết hạn mức trong ngày của gói miễn phí (HTTP 429, quota theo ngày). */
    DAILY_QUOTA,

    /** Thiếu hoặc sai API key / model trong local.properties. Thử lại không giúp được. */
    CONFIG,

    /** Mất mạng. */
    OFFLINE,

    /** Gemini phản hồi quá lâu. */
    TIMEOUT,

    /** Máy chủ Gemini lỗi hoặc quá tải (HTTP 5xx). */
    SERVER,

    /** AI trả lời nhưng không dùng được (bị chặn, rỗng, sai định dạng). */
    CONTENT,

    UNKNOWN
}

/**
 * Lỗi của tính năng Gợi ý AI, đã chuyển sang câu tiếng Việt để UI hiển thị trực tiếp.
 *
 * @param retryAfterSeconds số giây nên chờ trước khi gọi lại (chỉ có khi bị giới hạn lượt gọi).
 * @param modelUnavailable true khi model này không dùng được với key (không tồn tại hoặc
 *   không có gói miễn phí), để app chuyển sang model khác.
 */
class SuggestionException(
    message: String,
    val type: SuggestionErrorType = SuggestionErrorType.UNKNOWN,
    val retryAfterSeconds: Int? = null,
    cause: Throwable? = null,
    val modelUnavailable: Boolean = false
) : Exception(message, cause)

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
    const val RATE_LIMITED =
        "Bạn đang gọi Gemini nhanh hơn giới hạn của gói miễn phí. Vui lòng đợi một lát rồi thử lại."
    const val DAILY_QUOTA =
        "Đã dùng hết lượt gọi Gemini miễn phí của hôm nay. Hãy thử lại sau, " +
            "hoặc đổi GEMINI_MODEL sang model khác trong local.properties."
    const val ALL_MODELS_LIMITED =
        "Các model Gemini miễn phí đều đang bị giới hạn lượt gọi. Vui lòng đợi một lát rồi thử lại."
    const val ALL_MODELS_DAILY_QUOTA =
        "Các model Gemini miễn phí đều đã hết lượt gọi của hôm nay. Vui lòng thử lại sau."
    const val NOT_FREE_MODEL = "Model Gemini đã cấu hình không có gói miễn phí cho API key này."
    const val NO_USABLE_MODEL =
        "Không có model Gemini nào dùng được với API key này. Hãy kiểm tra GEMINI_MODEL trong " +
            "local.properties, hoặc đặt GEMINI_MODEL=auto để app tự chọn model."
    const val UNKNOWN = "Không thể lấy gợi ý từ AI. Vui lòng thử lại."
}

/** Thời gian chờ mặc định khi Gemini báo 429 mà không nói phải chờ bao lâu. */
internal const val DEFAULT_RETRY_AFTER_SECONDS = 30
private const val MAX_RETRY_AFTER_SECONDS = 300

internal fun Throwable.toSuggestionException(): SuggestionException = when (this) {
    is SuggestionException -> this
    is SocketTimeoutException ->
        SuggestionException(SuggestionMessages.TIMEOUT, SuggestionErrorType.TIMEOUT, cause = this)
    is IOException ->
        SuggestionException(SuggestionMessages.OFFLINE, SuggestionErrorType.OFFLINE, cause = this)
    is HttpException -> httpError(this)
    is JsonParseException ->
        SuggestionException(SuggestionMessages.INVALID_FORMAT, SuggestionErrorType.CONTENT, cause = this)
    else -> SuggestionException(SuggestionMessages.UNKNOWN, SuggestionErrorType.UNKNOWN, cause = this)
}

private fun httpError(error: HttpException): SuggestionException {
    val code = error.code()
    // errorBody chỉ đọc được một lần nên đọc trước rồi dùng chung.
    val body = runCatching { error.response()?.errorBody()?.string() }.getOrNull().orEmpty()

    fun config(message: String) = SuggestionException(message, SuggestionErrorType.CONFIG, cause = error)

    return when {
        code == 400 && body.isInvalidApiKey() -> config(SuggestionMessages.INVALID_KEY)
        code == 400 -> config(SuggestionMessages.BAD_REQUEST)
        code == 401 || code == 403 -> config(SuggestionMessages.FORBIDDEN)
        code == 404 -> SuggestionException(
            SuggestionMessages.MODEL_NOT_FOUND,
            SuggestionErrorType.CONFIG,
            cause = error,
            modelUnavailable = true
        )
        code == 429 && body.isZeroQuota() -> SuggestionException(
            SuggestionMessages.NOT_FREE_MODEL,
            SuggestionErrorType.CONFIG,
            cause = error,
            modelUnavailable = true
        )
        code == 429 && body.isDailyQuota() -> SuggestionException(
            SuggestionMessages.DAILY_QUOTA,
            SuggestionErrorType.DAILY_QUOTA,
            cause = error
        )
        code == 429 -> SuggestionException(
            SuggestionMessages.RATE_LIMITED,
            SuggestionErrorType.RATE_LIMITED,
            retryAfterSeconds = retryAfterSeconds(error, body),
            cause = error
        )
        code in 500..599 -> SuggestionException(
            "Máy chủ Gemini đang bận (mã $code). Vui lòng thử lại sau.",
            SuggestionErrorType.SERVER,
            cause = error
        )
        else -> SuggestionException(
            "Gemini trả về lỗi (mã $code). Vui lòng thử lại sau.",
            SuggestionErrorType.UNKNOWN,
            cause = error
        )
    }
}

/** Gemini trả 400 kèm lý do "API_KEY_INVALID" khi key sai. */
private fun String.isInvalidApiKey(): Boolean =
    contains("API_KEY_INVALID") || contains("API key not valid", ignoreCase = true)

/** Model không có gói miễn phí: Gemini báo hạn mức bằng 0 (ví dụ "limit: 0"). */
private val ZERO_QUOTA_REGEX = Regex("\"?limit\"?\\s*:\\s*\"?0\\b")

private fun String.isZeroQuota(): Boolean = ZERO_QUOTA_REGEX.containsMatchIn(this)

/** Quota theo ngày có quotaId dạng "...PerDay..." trong chi tiết lỗi 429. */
private fun String.isDailyQuota(): Boolean = contains("PerDay", ignoreCase = true)

private val RETRY_DELAY_REGEX = Regex("\"retryDelay\"\\s*:\\s*\"(\\d+)(?:\\.\\d+)?s\"")

/**
 * Số giây nên chờ: ưu tiên header Retry-After, sau đó tới "retryDelay" (ví dụ "41s") trong
 * nội dung lỗi của Gemini, nếu không có thì dùng [DEFAULT_RETRY_AFTER_SECONDS].
 */
private fun retryAfterSeconds(error: HttpException, body: String): Int {
    val fromHeader = error.response()?.headers()?.get("Retry-After")?.trim()?.toIntOrNull()
    val fromBody = RETRY_DELAY_REGEX.find(body)?.groupValues?.get(1)?.toIntOrNull()
    return (fromHeader ?: fromBody ?: DEFAULT_RETRY_AFTER_SECONDS)
        .coerceIn(1, MAX_RETRY_AFTER_SECONDS)
}
