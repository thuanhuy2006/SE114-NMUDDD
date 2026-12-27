package com.se114.recipeandmealplanner.core.translation

import com.se114.recipeandmealplanner.core.domain.instructionSteps
import com.se114.recipeandmealplanner.core.model.Recipe

/**
 * Bản tiếng Việt của một công thức.
 *
 * @param nameMeaning nghĩa tiếng Việt của tên món; rỗng nếu tên không cần dịch. Tên gốc vẫn nằm ở
 *   [recipe], vì tên riêng của món ăn được giữ nguyên.
 * @param recipe công thức với danh mục, nguyên liệu và cách chế biến bằng tiếng Việt.
 */
data class RecipeTranslation(val nameMeaning: String, val recipe: Recipe)

/** Dịch từng phần của công thức: tra [CookingGlossary] trước, phần còn lại nhờ [TextTranslator]. */
internal class RecipeTranslator(private val translator: TextTranslator) {

    suspend fun translate(recipe: Recipe): RecipeTranslation {
        val meaning = CookingText.polish(recipe.name, translator.translate(recipe.name))
        return RecipeTranslation(
            nameMeaning = meaning.takeUnless { it.equals(recipe.name, ignoreCase = true) }.orEmpty(),
            recipe = recipe.copy(
                category = CookingGlossary.category(recipe.category),
                ingredients = recipe.ingredients.map { ingredient ->
                    ingredient.copy(
                        name = CookingGlossary.ingredient(ingredient.name)
                            ?: translateText(ingredient.name),
                        measure = CookingGlossary.measure(ingredient.measure)
                    )
                },
                instructions = instructionSteps(recipe.instructions)
                    .map { step ->
                        // Dịch từng câu: ML Kit bỏ sót ý khi gặp đoạn dài.
                        CookingText.splitSentences(step).map { translateText(it) }.joinToString(" ")
                    }
                    .joinToString("\n")
            )
        )
    }

    /** Câu bị mất hoặc sai con số sau khi dịch thì giữ nguyên tiếng Anh. */
    private suspend fun translateText(english: String): String {
        if (english.none(Char::isLetter)) return english
        val prepared = CookingText.prepare(english)
        val vietnamese = CookingText.polish(prepared, translator.translate(prepared))
        val isUsable = vietnamese.isNotBlank() && CookingText.hasSameNumbers(prepared, vietnamese)
        return if (isUsable) vietnamese else english
    }
}
