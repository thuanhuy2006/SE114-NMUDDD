package com.se114.recipeandmealplanner.feature.explore

import com.se114.recipeandmealplanner.MainDispatcherRule
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Kiểm thử tìm kiếm, lọc danh mục và thử lại của màn hình Khám phá (Lê Phi Trường). */
@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun ExploreViewModel.successData(): List<Recipe> {
        val state = uiState.value
        assertTrue("Expected Success but was $state", state is UiState.Success)
        return (state as UiState.Success).data
    }

    @Test
    fun init_loadsAllRecipesAndCategories() = runTest {
        val viewModel = ExploreViewModel(FakeRecipeRepository())
        advanceUntilIdle()

        assertEquals(4, viewModel.successData().size)
        assertEquals(
            setOf("Chicken", "Seafood", "Vegetarian", "Dessert"),
            viewModel.categories.value.toSet()
        )
        assertEquals(ExploreViewModel.ALL_CATEGORIES, viewModel.selectedCategory.value)
    }

    @Test
    fun typingQuery_searchesOnlyAfterDebounce() = runTest {
        val viewModel = ExploreViewModel(FakeRecipeRepository())
        advanceUntilIdle()

        viewModel.onSearchQueryChange("Teriyaki")
        advanceTimeBy(ExploreViewModel.SEARCH_DEBOUNCE_MS - 1)
        runCurrent()
        assertEquals("Teriyaki", viewModel.searchQuery.value)
        assertEquals(4, viewModel.successData().size) // chưa tìm

        advanceUntilIdle()
        val result = viewModel.successData()
        assertEquals(1, result.size)
        assertEquals("52772", result.first().idMeal)
    }

    @Test
    fun searchSubmit_searchesImmediately_andNoMatchShowsEmpty() = runTest {
        val viewModel = ExploreViewModel(FakeRecipeRepository())
        advanceUntilIdle()

        viewModel.onSearchQueryChange("zzzznotfound")
        viewModel.onSearchSubmit()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is UiState.Empty)
    }

    @Test
    fun selectingCategory_filtersRecipes() = runTest {
        val viewModel = ExploreViewModel(FakeRecipeRepository())
        advanceUntilIdle()

        viewModel.onCategorySelected("Seafood")
        advanceUntilIdle()

        val result = viewModel.successData()
        assertEquals(1, result.size)
        assertTrue(result.all { it.category == "Seafood" })
    }

    @Test
    fun queryAndCategory_areIntersected_andClearFiltersRestoresAll() = runTest {
        val viewModel = ExploreViewModel(FakeRecipeRepository())
        advanceUntilIdle()

        // "Teriyaki" là món Chicken, không nằm trong Seafood -> không có kết quả.
        viewModel.onCategorySelected("Seafood")
        viewModel.onSearchQueryChange("Teriyaki")
        viewModel.onSearchSubmit()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is UiState.Empty)

        viewModel.clearFilters()
        advanceUntilIdle()
        assertEquals("", viewModel.searchQuery.value)
        assertEquals(ExploreViewModel.ALL_CATEGORIES, viewModel.selectedCategory.value)
        assertEquals(4, viewModel.successData().size)
    }

    @Test
    fun networkError_showsErrorThenRetryRecovers() = runTest {
        val repository = FakeRecipeRepository()
        repository.shouldFailNextRequest = true
        val viewModel = ExploreViewModel(repository)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is UiState.Error)

        viewModel.retry()
        advanceUntilIdle()
        assertEquals(4, viewModel.successData().size)
    }
}
