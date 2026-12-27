package com.se114.recipeandmealplanner.feature.shopping

import com.se114.recipeandmealplanner.MainDispatcherRule
import com.se114.recipeandmealplanner.core.data.fake.FakeShoppingRepository
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Kiểm thử lọc nhanh, tiến độ và hoàn tác xóa của màn hình Danh sách đi chợ (Lê Phi Trường). */
@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** Mặc định có 2 mục: "Ức gà" (chưa mua, id 1) và "Tỏi" (đã mua, id 2). */
    private fun TestScope.createViewModel(
        repository: FakeShoppingRepository = FakeShoppingRepository()
    ): ShoppingListViewModel {
        val viewModel = ShoppingListViewModel(repository)
        // StateFlow dùng WhileSubscribed nên cần một collector để có dữ liệu.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.progress.collect {}
        }
        return viewModel
    }

    private fun ShoppingListViewModel.visibleItems(): List<ShoppingItem> {
        val state = uiState.value
        assertTrue("Expected Success but was $state", state is UiState.Success)
        return (state as UiState.Success).data
    }

    @Test
    fun progress_countsTotalAndChecked() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(2, viewModel.progress.value.total)
        assertEquals(1, viewModel.progress.value.checked)
        assertEquals(1, viewModel.progress.value.remaining)
        assertEquals(0.5f, viewModel.progress.value.fraction, 0.001f)
    }

    @Test
    fun allFilter_listsUncheckedItemsBeforeCheckedOnes() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        val items = viewModel.visibleItems()
        assertEquals(listOf("Ức gà", "Tỏi"), items.map { it.name })
    }

    @Test
    fun filters_toBuyAndBought_showMatchingItems() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onFilterSelected(ShoppingFilter.TO_BUY)
        advanceUntilIdle()
        assertEquals(listOf("Ức gà"), viewModel.visibleItems().map { it.name })

        viewModel.onFilterSelected(ShoppingFilter.BOUGHT)
        advanceUntilIdle()
        assertEquals(listOf("Tỏi"), viewModel.visibleItems().map { it.name })
    }

    @Test
    fun toBuyFilter_isEmptyWhenEverythingIsBought_butProgressKeepsTotal() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.toggleChecked(viewModel.visibleItems().first { it.id == 1L })
        viewModel.onFilterSelected(ShoppingFilter.TO_BUY)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is UiState.Empty)
        assertEquals(2, viewModel.progress.value.total)
        assertEquals(0, viewModel.progress.value.remaining)
    }

    @Test
    fun emptyRepository_emitsEmptyState() = runTest {
        val viewModel = createViewModel(FakeShoppingRepository(initialItems = emptyList()))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is UiState.Empty)
        assertEquals(0, viewModel.progress.value.total)
    }

    @Test
    fun deleteThenRestore_bringsBackSameItem() = runTest {
        val repository = FakeShoppingRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        val deletedEvents = mutableListOf<ShoppingItem>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.itemDeleted.collect { deletedEvents.add(it) }
        }

        val target = viewModel.visibleItems().first { it.id == 1L }
        viewModel.deleteItem(target)
        advanceUntilIdle()

        assertEquals(listOf(target), deletedEvents)
        assertEquals(listOf(2L), repository.observeAllItems().first().map { it.id })

        viewModel.restoreItem(target)
        advanceUntilIdle()
        assertEquals(setOf(1L, 2L), repository.observeAllItems().first().map { it.id }.toSet())
    }

    @Test
    fun deleteCheckedItems_removesOnlyBoughtItems() = runTest {
        val repository = FakeShoppingRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.deleteCheckedItems()
        advanceUntilIdle()

        assertEquals(listOf("Ức gà"), repository.observeAllItems().first().map { it.name })
        assertEquals(1, viewModel.progress.value.total)
    }
}
