package com.se114.recipeandmealplanner.core.translation

/** Dịch một đoạn văn bản tiếng Anh sang tiếng Việt. */
interface TextTranslator {

    /** Chuẩn bị bộ dịch (tải gói ngôn ngữ nếu chưa có); ném [TranslationException] nếu chưa dùng được. */
    suspend fun prepare()

    suspend fun translate(english: String): String
}

/** Lỗi dịch kèm thông báo tiếng Việt hiển thị được cho người dùng. */
class TranslationException(message: String, cause: Throwable? = null) : Exception(message, cause)
