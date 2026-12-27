package com.se114.recipeandmealplanner.feature.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Bộ lọc nhanh trên màn hình Danh sách đi chợ. */
enum class ShoppingFilter(val label: String) {
    ALL("Tất cả"),
    TO_BUY("Cần mua"),
    BOUGHT("Đã mua")
}

/** Thống kê tiến độ đi chợ tính trên toàn bộ danh sách (không phụ thuộc bộ lọc đang chọn). */
data class ShoppingProgress(
    val total: Int = 0,
    val checked: Int = 0
) {
    val remaining: Int get() = total - checked
    val fraction: Float get() = if (total == 0) 0f else checked.toFloat() / total
}

/**
 * Màn hình Danh sách đi chợ – ViewModel MVVM.
 * PHỤ TRÁCH: Lê Phi Trường (lọc nhanh Tất cả / Cần mua / Đã mua, thống kê tiến độ, xóa có hoàn tác).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingListViewModel(
    private val shoppingRepository: ShoppingRepository
) : ViewModel() {

    private sealed interface Source {
        data object Loading : Source
        data class Loaded(val items: List<ShoppingItem>) : Source
        data class Failed(val message: String) : Source
    }

    private val reloadTrigger = MutableStateFlow(0)
    private val _filter = MutableStateFlow(ShoppingFilter.ALL)
    val selectedFilter: StateFlow<ShoppingFilter> = _filter.asStateFlow()

    private val source: StateFlow<Source> = reloadTrigger
        .flatMapLatest {
            shoppingRepository.observeAllItems()
                .map<List<ShoppingItem>, Source> { Source.Loaded(it) }
                .catch { emit(Source.Failed(LOAD_ERROR_MESSAGE)) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = Source.Loading
        )

    /** Danh sách đã lọc theo [selectedFilter]; mục chưa mua luôn nằm trên mục đã mua ở tab "Tất cả". */
    val uiState: StateFlow<UiState<List<ShoppingItem>>> =
        combine<Source, ShoppingFilter, UiState<List<ShoppingItem>>>(source, _filter) { src, filter ->
            when (src) {
                Source.Loading -> UiState.Loading
                is Source.Failed -> UiState.Error(src.message)
                is Source.Loaded -> buildUiState(src.items, filter)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    val progress: StateFlow<ShoppingProgress> = source
        .map { src ->
            if (src is Source.Loaded) {
                ShoppingProgress(total = src.items.size, checked = src.items.count { it.isChecked })
            } else {
                ShoppingProgress()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ShoppingProgress()
        )

    private val _itemDeleted = MutableSharedFlow<ShoppingItem>(extraBufferCapacity = 1)
    /** Phát ra mục vừa bị xóa để màn hình hiện Snackbar "Hoàn tác". */
    val itemDeleted: SharedFlow<ShoppingItem> = _itemDeleted.asSharedFlow()

    fun onFilterSelected(filter: ShoppingFilter) {
        _filter.value = filter
    }

    fun retry() {
        reloadTrigger.update { it + 1 }
    }

    fun toggleChecked(item: ShoppingItem) {
        viewModelScope.launch {
            shoppingRepository.toggleChecked(item.id, !item.isChecked)
        }
    }

    fun deleteItem(item: ShoppingItem) {
        viewModelScope.launch {
            shoppingRepository.deleteItem(item.id)
            _itemDeleted.tryEmit(item)
        }
    }

    /** Hoàn tác xóa: thêm lại mục với đúng id cũ (cả Fake lẫn Room đều hỗ trợ). */
    fun restoreItem(item: ShoppingItem) {
        viewModelScope.launch {
            shoppingRepository.upsertItem(item)
        }
    }

    fun deleteCheckedItems() {
        viewModelScope.launch {
            shoppingRepository.deleteCheckedItems()
        }
    }

    private fun buildUiState(
        items: List<ShoppingItem>,
        filter: ShoppingFilter
    ): UiState<List<ShoppingItem>> {
        if (items.isEmpty()) {
            return UiState.Empty("Danh sách đi chợ đang trống. Bấm nút + để thêm nguyên liệu.")
        }
        val visible = when (filter) {
            ShoppingFilter.ALL -> items.sortedBy { it.isChecked }
            ShoppingFilter.TO_BUY -> items.filter { !it.isChecked }
            ShoppingFilter.BOUGHT -> items.filter { it.isChecked }
        }
        if (visible.isNotEmpty()) return UiState.Success(visible)
        return UiState.Empty(
            when (filter) {
                ShoppingFilter.TO_BUY -> "Bạn đã mua đủ mọi nguyên liệu. Tuyệt vời!"
                ShoppingFilter.BOUGHT -> "Chưa có mục nào được đánh dấu đã mua."
                ShoppingFilter.ALL -> "Danh sách đi chợ đang trống."
            }
        )
    }

    private companion object {
        const val LOAD_ERROR_MESSAGE = "Không thể tải danh sách đi chợ. Vui lòng thử lại."
    }
}
