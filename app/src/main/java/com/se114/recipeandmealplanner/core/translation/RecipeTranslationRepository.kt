package com.se114.recipeandmealplanner.core.translation

import com.se114.recipeandmealplanner.core.model.Recipe

/** Bản dịch tiếng Việt của công thức; mỗi món chỉ dịch một lần rồi lưu trên máy. */
interface RecipeTranslationRepository {

    /** Tải sẵn bộ dịch khi mở app để lúc xem món không phải chờ. Không ném lỗi. */
    suspend fun prepare()

    suspend fun translate(recipe: Recipe): Result<RecipeTranslation>
}
