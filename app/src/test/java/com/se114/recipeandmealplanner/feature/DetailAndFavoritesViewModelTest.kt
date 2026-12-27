package com.se114.recipeandmealplanner.feature

import com.se114.recipeandmealplanner.feature.detail.TranslationState
import com.se114.recipeandmealplanner.core.translation.TranslationException
import com.se114.recipeandmealplanner.core.translation.RecipeTranslationRepository
import com.se114.recipeandmealplanner.core.translation.RecipeTranslation
import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.MainDispatcherRule
import com.se114.recipeandmealplanner.core.data.fake.FakeMealPlanRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeShoppingRepository
import com.se114.recipeandmealplanner.core.ui.state.UiState
import com.se114.recipeandmealplanner.feature.detail.RecipeDetailViewModel
import com.se114.recipeandmealplanner.feature.detail.splitInstructions
import com.se114.recipeandmealplanner.feature.favorites.FavoritesViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DetailAndFavoritesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val teriyakiId = "52772" // 4 nguyên liệu trong dữ liệu mẫu

    @Test
    fun detail_loadsRecipe_withAllIngredientsSelected() = runTest {
        val viewModel = RecipeDetailViewModel(teriyakiId, FakeRecipeRepository(), FakeShoppingRepository())
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is UiState.Success)
        assertEquals(setOf(0, 1, 2, 3), viewModel.selectedIngredients.value)
    }

    @Test
    fun detail_addsOnlySelectedIngredientsToShoppingList() = runTest {
        val shopping = FakeShoppingRepository(initialItems = emptyList())
        val viewModel = RecipeDetailViewModel(teriyakiId, FakeRecipeRepository(), shopping)
        advanceUntilIdle()

        viewModel.toggleIngredient(1)
        viewModel.toggleIngredient(3)
        viewModel.addSelectedIngredientsToShoppingList()
        advanceUntilIdle()

        val names = shopping.observeAllItems().first().map { it.name }.toSet()
        assertEquals(setOf("Ức gà", "Mật ong"), names)
        assertTrue(viewModel.addedToShoppingMessage.value!!.contains("2 nguyên liệu"))
    }

    @Test
    fun detail_withNothingSelected_showsHintAndAddsNothing() = runTest {
        val shopping = FakeShoppingRepository(initialItems = emptyList())
        val viewModel = RecipeDetailViewModel(teriyakiId, FakeRecipeRepository(), shopping)
        advanceUntilIdle()

        viewModel.toggleSelectAllIngredients() // bỏ chọn tất cả
        viewModel.addSelectedIngredientsToShoppingList()
        advanceUntilIdle()

        assertTrue(shopping.observeAllItems().first().isEmpty())
        assertNotNull(viewModel.addedToShoppingMessage.value)
    }

    @Test
    fun detail_errorThenRetry_succeeds() = runTest {
        val repository = FakeRecipeRepository().apply { shouldFailNextRequest = true }
        val viewModel = RecipeDetailViewModel(teriyakiId, repository, FakeShoppingRepository())
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is UiState.Error)

        viewModel.loadDetail()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is UiState.Success)
    }

    @Test
    fun detail_toggleFavorite_savesThenRemoves() = runTest {
        val repository = FakeRecipeRepository()
        val viewModel = RecipeDetailViewModel(teriyakiId, repository, FakeShoppingRepository())
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.isFavorite.collect {}
        }
        advanceUntilIdle()

        viewModel.toggleFavorite()
        advanceUntilIdle()
        assertTrue(viewModel.isFavorite.value)

        viewModel.toggleFavorite()
        advanceUntilIdle()
        assertFalse(viewModel.isFavorite.value)
        job.cancel()
    }

    @Test
    fun detail_addsTheOriginalRecipeToThePlan_onlyOncePerMeal() = runTest {
        val plan = FakeMealPlanRepository()
        val viewModel = RecipeDetailViewModel(
            teriyakiId, FakeRecipeRepository(), FakeShoppingRepository(), FakeTranslations(), plan
        )
        advanceUntilIdle()
        val date = LocalDate.of(2026, 12, 23)

        viewModel.addToPlan(date, MealSlot.DINNER)
        advanceUntilIdle()
        assertTrue(viewModel.addedToShoppingMessage.value!!.contains("bữa tối Thứ Tư, 23/12"))
        viewModel.addToPlan(date, MealSlot.DINNER)
        advanceUntilIdle()
        assertTrue(viewModel.addedToShoppingMessage.value!!.contains("đã có"))

        val meal = plan.observeMeals(date, date).first().single()
        assertEquals("Ức gà", meal.recipe.ingredients.first().name)
    }

    private class FakeTranslations(var fail: Boolean = false) : RecipeTranslationRepository {
        override suspend fun prepare() = Unit
        override suspend fun translate(recipe: Recipe): Result<RecipeTranslation> =
            if (fail) {
                Result.failure(TranslationException("Chưa tải được bộ dịch"))
            } else {
                Result.success(
                    RecipeTranslation(
                        nameMeaning = "Nghĩa",
                        recipe = recipe.copy(
                            ingredients = recipe.ingredients.map { it.copy(name = "VI ${it.name}") }
                        )
                    )
                )
            }
    }

    @Test
    fun detail_addsIngredientsInTheLanguageBeingShown() = runTest {
        val shopping = FakeShoppingRepository(emptyList())
        val viewModel = RecipeDetailViewModel(
            teriyakiId, FakeRecipeRepository(), shopping, FakeTranslations()
        )
        advanceUntilIdle()
        assertTrue(viewModel.translation.value is TranslationState.Ready)

        viewModel.addSelectedIngredientsToShoppingList()
        advanceUntilIdle()
        assertTrue(shopping.observeAllItems().first().all { it.name.startsWith("VI ") })

        viewModel.toggleOriginal()
        assertTrue(viewModel.showOriginal.value)
        viewModel.addSelectedIngredientsToShoppingList()
        advanceUntilIdle()
        assertTrue(shopping.observeAllItems().first().any { !it.name.startsWith("VI ") })
    }

    @Test
    fun detail_translationFailure_keepsOriginalReadable_andCanRetry() = runTest {
        val translations = FakeTranslations(fail = true)
        val viewModel = RecipeDetailViewModel(
            teriyakiId, FakeRecipeRepository(), FakeShoppingRepository(), translations
        )
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is UiState.Success)
        assertEquals(TranslationState.Failed("Chưa tải được bộ dịch"), viewModel.translation.value)

        translations.fail = false
        viewModel.retryTranslation()
        advanceUntilIdle()
        assertTrue(viewModel.translation.value is TranslationState.Ready)
    }

    @Test
    fun detail_favoriteKeepsTheOriginalRecipe() = runTest {
        val repository = FakeRecipeRepository()
        val viewModel = RecipeDetailViewModel(
            teriyakiId, repository, FakeShoppingRepository(), FakeTranslations()
        )
        advanceUntilIdle()
        viewModel.toggleFavorite()
        advanceUntilIdle()
        assertTrue(repository.observeFavorites().first().single().ingredients.none { it.name.startsWith("VI ") })
    }

    @Test
    fun favorites_searchFiltersByNameOrIngredient() = runTest {
        val samples = FakeRecipeRepository.defaultSampleRecipes()
        val viewModel = FavoritesViewModel(FakeRecipeRepository(initialFavorites = samples))
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        advanceUntilIdle()

        viewModel.onSearchQueryChange("yến mạch")
        advanceUntilIdle()
        val byIngredient = (viewModel.uiState.value as UiState.Success).data
        assertEquals(listOf("52893"), byIngredient.map { it.idMeal })

        viewModel.onSearchQueryChange("không có món này")
        advanceUntilIdle()
        assertTrue((viewModel.uiState.value as UiState.Success).data.isEmpty())
        job.cancel()
    }

    @Test
    fun splitInstructions_dropsStepHeadingsAndLeadingNumbers() {
        val steps = splitInstructions("STEP 1\r\nBoil water.\n\n2. Add noodles.\nstep 3: Serve.")
        assertEquals(listOf("Boil water.", "Add noodles.", "Serve."), steps)
    }
}
