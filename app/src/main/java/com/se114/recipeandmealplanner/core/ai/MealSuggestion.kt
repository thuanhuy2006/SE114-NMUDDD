package com.se114.recipeandmealplanner.core.ai

import com.se114.recipeandmealplanner.core.model.Recipe

/**
 * Dữ liệu người dùng gửi cho AI để gợi ý món.
 *
 * @param preference mong muốn tự do, ví dụ "món nhẹ, nhiều rau, nấu dưới 30 phút".
 * @param favoriteDishes tên các món đã lưu Yêu thích (để AI hiểu khẩu vị).
 * @param shoppingItems tên các mục trong Danh sách đi chợ (nguyên liệu sẵn có hoặc sắp mua).
 * @param homeCountry tên quốc gia của người dùng, để AI ưu tiên món bản địa; rỗng nếu không rõ.
 */
data class SuggestionRequest(
    val preference: String = "",
    val favoriteDishes: List<String> = emptyList(),
    val shoppingItems: List<String> = emptyList(),
    val homeCountry: String = "",
    val maxSuggestions: Int = DEFAULT_MAX_SUGGESTIONS
) {
    val hasInput: Boolean
        get() = preference.isNotBlank() || favoriteDishes.isNotEmpty() || shoppingItems.isNotEmpty()

    companion object {
        const val DEFAULT_MAX_SUGGESTIONS = 5
    }
}

/**
 * Một món AI gợi ý.
 *
 * @param englishName tên tiếng Anh ngắn gọn, dùng để tìm công thức tương ứng trên TheMealDB.
 * @param recipe công thức tham khảo tìm được trên TheMealDB (null nếu không tìm thấy hoặc lỗi mạng).
 */
data class MealSuggestion(
    val dishName: String,
    val englishName: String,
    val reason: String,
    val availableIngredients: List<String> = emptyList(),
    val missingIngredients: List<String> = emptyList(),
    val cookingMinutes: Int? = null,
    val recipe: Recipe? = null
)

/**
 * Kết quả một lần hỏi AI.
 *
 * @param model tên model Gemini đã trả lời, để hiển thị cho người dùng.
 */
data class SuggestionResult(
    val suggestions: List<MealSuggestion>,
    val model: String
)
