package com.se114.recipeandmealplanner.feature

import com.se114.recipeandmealplanner.MainDispatcherRule
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeShoppingRepository
import com.se114.recipeandmealplanner.core.ui.state.UiState
import com.se114.recipeandmealplanner.feature.explore.ExploreViewModel
import com.se114.recipeandmealplanner.feature.favorites.FavoritesViewModel
import com.se114.recipeandmealplanner.feature.shopping.AddEditShoppingItemViewModel
import com.se114.recipeandmealplanner.navigation.NEW_SHOPPING_ITEM_ID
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

@OptIn(ExperimentalCoroutinesApi::class)
class SkeletonViewModelsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun exploreViewModel_loadsSuccessAndHandlesErrorRetry() = runTest {
        val repository = FakeRecipeRepository()
        repository.shouldFailNextRequest = true

        val viewModel = ExploreViewModel(repository)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is UiState.Error)

        viewModel.loadRecipes()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertTrue(state is UiState.Success)
        assertEquals(4, (state as UiState.Success).data.size)
    }

    @Test
    fun favoritesViewModel_emitsEmptyThenSuccessAfterSavingFavorite() = runTest {
        val repository = FakeRecipeRepository()
        val viewModel = FavoritesViewModel(repository)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is UiState.Empty)

        repository.saveFavorite(FakeRecipeRepository.defaultSampleRecipes().first())
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertTrue(state is UiState.Success)
        assertEquals(1, (state as UiState.Success).data.size)

        collectJob.cancel()
    }

    @Test
    fun addEditShoppingItemViewModel_validatesAndSavesValidItem() = runTest {
        val shoppingRepository = FakeShoppingRepository(initialItems = emptyList())
        val viewModel = AddEditShoppingItemViewModel(
            itemId = NEW_SHOPPING_ITEM_ID,
            shoppingRepository = shoppingRepository
        )

        var savedCalled = false
        viewModel.onNameChange("")
        viewModel.onQuantityChange("0")
        viewModel.saveItem { savedCalled = true }

        assertFalse(savedCalled)
        assertNotNull(viewModel.formState.value.nameError)
        assertNotNull(viewModel.formState.value.quantityError)

        viewModel.onNameChange("Cà rốt")
        viewModel.onQuantityChange("2")
        viewModel.onUnitChange("củ")
        viewModel.saveItem { savedCalled = true }
        advanceUntilIdle()

        assertTrue(savedCalled)
        val items = shoppingRepository.observeAllItems().first()
        assertEquals(1, items.size)
        assertEquals("Cà rốt", items.first().name)
        assertEquals(2.0, items.first().quantity, 0.001)
    }
}
