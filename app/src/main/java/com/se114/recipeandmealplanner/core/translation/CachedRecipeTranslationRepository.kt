package com.se114.recipeandmealplanner.core.translation

import com.se114.recipeandmealplanner.core.database.dao.RecipeTranslationDao
import com.se114.recipeandmealplanner.core.database.entity.RecipeTranslationEntity
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlin.coroutines.cancellation.CancellationException

/** Dịch bằng [TextTranslator] rồi lưu vào Room để lần sau mở là có ngay, kể cả khi mất mạng. */
class CachedRecipeTranslationRepository(
    private val translator: TextTranslator,
    private val dao: RecipeTranslationDao
) : RecipeTranslationRepository {

    private val recipeTranslator = RecipeTranslator(translator)

    override suspend fun prepare() {
        try {
            translator.prepare()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Chưa tải được thì thôi: lần mở app sau hoặc lúc xem món sẽ thử lại.
        }
    }

    override suspend fun translate(recipe: Recipe): Result<RecipeTranslation> = try {
        val sourceKey = sourceKeyOf(recipe)
        val saved = dao.getById(recipe.idMeal)?.takeIf { it.sourceKey == sourceKey }
        Result.success(
            saved?.toTranslation(recipe) ?: translateAndSave(recipe, sourceKey)
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: TranslationException) {
        Result.failure(e)
    } catch (e: Exception) {
        Result.failure(TranslationException("Chưa dịch được công thức này. Vui lòng thử lại.", e))
    }

    private suspend fun translateAndSave(recipe: Recipe, sourceKey: String): RecipeTranslation {
        translator.prepare()
        val translation = recipeTranslator.translate(recipe)
        dao.upsert(
            RecipeTranslationEntity(
                idMeal = recipe.idMeal,
                sourceKey = sourceKey,
                nameMeaning = translation.nameMeaning,
                category = translation.recipe.category,
                instructions = translation.recipe.instructions,
                ingredients = translation.recipe.ingredients
            )
        )
        return translation
    }

    private fun RecipeTranslationEntity.toTranslation(original: Recipe) = RecipeTranslation(
        nameMeaning = nameMeaning,
        recipe = original.copy(
            category = category,
            instructions = instructions,
            ingredients = ingredients
        )
    )

    private fun sourceKeyOf(recipe: Recipe): String {
        val content = listOf(recipe.name, recipe.category, recipe.instructions, recipe.ingredients)
        return "$GLOSSARY_VERSION-${content.hashCode()}"
    }

    private companion object {
        /** Tăng lên khi sửa CookingText / CookingGlossary để các món đã lưu được dịch lại. */
        const val GLOSSARY_VERSION = 2
    }
}
