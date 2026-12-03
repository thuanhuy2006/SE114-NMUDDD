package com.se114.recipeandmealplanner.feature.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Màn hình Danh sách đi chợ – ViewModel khung MVVM.
 * PHỤ TRÁCH MỞ RỘNG: Lê Phi Trường (lọc nhanh Tất cả / Cần mua / Đã mua, thống kê tiến độ đi chợ).
 */
class ShoppingListViewModel(
    private val shoppingRepository: ShoppingRepository
) : ViewModel() {

    val uiState: StateFlow<UiState<List<ShoppingItem>>> = shoppingRepository
        .observeAllItems()
        .map { items ->
            if (items.isEmpty()) {
                UiState.Empty("Danh sách đi chợ đang trống. Bấm nút + để thêm nguyên liệu.")
            } else {
                UiState.Success(items)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    fun toggleChecked(item: ShoppingItem) {
        viewModelScope.launch {
            shoppingRepository.toggleChecked(item.id, !item.isChecked)
        }
    }

    fun deleteItem(id: Long) {
        viewModelScope.launch {
            shoppingRepository.deleteItem(id)
        }
    }

    fun deleteCheckedItems() {
        viewModelScope.launch {
            shoppingRepository.deleteCheckedItems()
        }
    }
}
