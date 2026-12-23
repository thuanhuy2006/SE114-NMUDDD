package com.se114.recipeandmealplanner.core.translation

import com.se114.recipeandmealplanner.core.database.dao.RecipeTranslationDao
import com.se114.recipeandmealplanner.core.database.entity.RecipeTranslationEntity
import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.Recipe
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeTranslationTest {

    /** Bộ dịch giả: thêm "vi:" trước câu; dịch sẵn các câu trong [fixed]. */
    private class FakeTranslator(
        private val fixed: Map<String, String> = emptyMap(),
        var error: TranslationException? = null
    ) : TextTranslator {
        val requests = mutableListOf<String>()
        override suspend fun prepare() {
            error?.let { throw it }
        }
        override suspend fun translate(english: String): String {
            requests += english
            return fixed[english] ?: "vi:$english"
        }
    }

    private class InMemoryDao : RecipeTranslationDao {
        val rows = mutableMapOf<String, RecipeTranslationEntity>()
        override suspend fun getById(idMeal: String) = rows[idMeal]
        override suspend fun upsert(entity: RecipeTranslationEntity) {
            rows[entity.idMeal] = entity
        }
    }

    private val recipe = Recipe(
        idMeal = "1",
        name = "Beef pho",
        category = "Beef",
        area = "Vietnam",
        thumbnailUrl = "url",
        instructions = "step 1\nBoil water. Add 2 eggs.\nstep 2\nEat.",
        ingredients = listOf(
            IngredientMeasure("Lime", "1 tbsp"),
            IngredientMeasure("Moon dust", "2")
        )
    )

    @Test
    fun translatesContent_butKeepsTheOriginalDishName() = runTest {
        val result = RecipeTranslator(FakeTranslator(mapOf("Beef pho" to "Phở bò"))).translate(recipe)

        assertEquals("Beef pho", result.recipe.name)
        assertEquals("Phở bò", result.nameMeaning)
        assertEquals("Thịt bò", result.recipe.category)
        assertEquals(
            listOf(
                IngredientMeasure("Chanh xanh", "1 muỗng canh"),
                IngredientMeasure("Vi:Moon dust", "2")
            ),
            result.recipe.ingredients
        )
        assertEquals("Vi:Boil water. Vi:Add 2 eggs.\nVi:Eat.", result.recipe.instructions)
    }

    @Test
    fun sentenceThatLosesItsNumber_staysInEnglish() = runTest {
        val translator = FakeTranslator(mapOf("Add 2 eggs." to "Thêm trứng."))
        val result = RecipeTranslator(translator).translate(recipe)
        assertTrue(result.recipe.instructions.contains("Vi:Boil water. Add 2 eggs."))
    }

    @Test
    fun nameThatDoesNotChange_hasNoSeparateMeaning() = runTest {
        val translator = FakeTranslator(mapOf("Sushi" to "sushi"))
        assertEquals("", RecipeTranslator(translator).translate(recipe.copy(name = "Sushi")).nameMeaning)
    }

    @Test
    fun repository_translatesOnce_thenReadsTheSavedCopy_evenIfTranslatorBreaks() = runTest {
        val translator = FakeTranslator()
        val repository = CachedRecipeTranslationRepository(translator, InMemoryDao())
        val first = repository.translate(recipe).getOrThrow()
        val requests = translator.requests.size

        translator.error = TranslationException("mất mạng")
        assertEquals(first, repository.translate(recipe).getOrThrow())
        assertEquals(requests, translator.requests.size)
    }

    @Test
    fun repository_translatesAgain_whenTheOriginalChanged() = runTest {
        val repository = CachedRecipeTranslationRepository(FakeTranslator(), InMemoryDao())
        repository.translate(recipe)
        val changed = repository.translate(recipe.copy(instructions = "Fry it.")).getOrThrow()
        assertEquals("Vi:Fry it.", changed.recipe.instructions)
    }

    @Test
    fun repository_reportsFailure_andPrepareNeverThrows() = runTest {
        val dao = InMemoryDao()
        val repository = CachedRecipeTranslationRepository(
            FakeTranslator(error = TranslationException("Chưa tải được bộ dịch")), dao
        )
        repository.prepare()
        assertEquals("Chưa tải được bộ dịch", repository.translate(recipe).exceptionOrNull()?.message)
        assertTrue(dao.rows.isEmpty())
    }
}
