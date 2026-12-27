package com.se114.recipeandmealplanner.feature.explore

import com.se114.recipeandmealplanner.MainDispatcherRule
import com.se114.recipeandmealplanner.core.data.InMemoryCountryPreferences
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.domain.CountryCatalog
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

    private val vietnam = CountryCatalog.fromApiName("Vietnam")
    private val japan = CountryCatalog.fromApiName("Japan")

    @Test
    fun startsWithDishesOfHomeCountry() = runTest {
        val viewModel = ExploreViewModel(FakeRecipeRepository(), InMemoryCountryPreferences(home = vietnam))
        advanceUntilIdle()

        assertEquals(vietnam, viewModel.selectedCountry.value)
        assertEquals(listOf("Vietnamese"), viewModel.successData().map { it.area })
        assertEquals(vietnam, viewModel.countries.value.first())
    }

    @Test
    fun choosingAnotherCountry_loadsItsDishes_andIsRemembered() = runTest {
        val preferences = InMemoryCountryPreferences(home = vietnam)
        val viewModel = ExploreViewModel(FakeRecipeRepository(), preferences)
        advanceUntilIdle()

        viewModel.onCountrySelected(japan)
        advanceUntilIdle()
        assertEquals(listOf("Japanese"), viewModel.successData().map { it.area })

        val reopened = ExploreViewModel(FakeRecipeRepository(), preferences)
        advanceUntilIdle()
        assertEquals(japan.apiName, reopened.selectedCountry.value?.apiName)
        assertEquals(listOf("Japanese"), reopened.successData().map { it.area })
    }

    @Test
    fun choosingAllCountries_isRemembered_insteadOfGoingBackHome() = runTest {
        val preferences = InMemoryCountryPreferences(home = vietnam)
        val viewModel = ExploreViewModel(FakeRecipeRepository(), preferences)
        viewModel.onCountrySelected(null)
        advanceUntilIdle()
        assertEquals(4, viewModel.successData().size)

        val reopened = ExploreViewModel(FakeRecipeRepository(), preferences)
        advanceUntilIdle()
        assertEquals(null, reopened.selectedCountry.value)
    }

    @Test
    fun category_filtersInsideSelectedCountry_andClearFiltersKeepsCountry() = runTest {
        val viewModel = ExploreViewModel(FakeRecipeRepository(), InMemoryCountryPreferences(home = vietnam))
        viewModel.onCategorySelected("Vegetarian")
        advanceUntilIdle()
        assertEquals(1, viewModel.successData().size)

        viewModel.onCategorySelected("Seafood")
        advanceUntilIdle()
        assertTrue((viewModel.uiState.value as UiState.Empty).message.contains("Việt Nam"))

        viewModel.clearFilters()
        advanceUntilIdle()
        assertEquals(vietnam, viewModel.selectedCountry.value)
        assertEquals(1, viewModel.successData().size)
    }

    @Test
    fun search_looksInEveryCountry() = runTest {
        val viewModel = ExploreViewModel(FakeRecipeRepository(), InMemoryCountryPreferences(home = vietnam))
        viewModel.onSearchQueryChange("Teriyaki")
        advanceUntilIdle()
        assertEquals(listOf("52772"), viewModel.successData().map { it.idMeal })
    }

    @Test
    fun countryWithoutDishes_showsEmptyWithItsName() = runTest {
        val viewModel = ExploreViewModel(FakeRecipeRepository())
        viewModel.onCountrySelected(CountryCatalog.fromApiName("France"))
        advanceUntilIdle()
        assertTrue((viewModel.uiState.value as UiState.Empty).message.contains("Pháp"))
    }
}
