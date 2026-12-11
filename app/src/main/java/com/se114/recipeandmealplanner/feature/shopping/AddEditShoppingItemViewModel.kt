package com.se114.recipeandmealplanner.feature.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.domain.ShoppingItemValidator
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import com.se114.recipeandmealplanner.navigation.NEW_SHOPPING_ITEM_ID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class AddEditShoppingFormState(
    val isEditMode: Boolean = false,
    val name: String = "",
    val quantity: String = "1",
    val unit: String = "",
    val note: String = "",
    val recipeName: String? = null,
    val isChecked: Boolean = false,
    val nameError: String? = null,
    val quantityError: String? = null,
    val isSaving: Boolean = false,
    /** Đang nạp dữ liệu mục cần sửa. */
    val isLoading: Boolean = false,
    /** Không nạp được mục cần sửa (ví dụ mục đã bị xóa). */
    val loadError: String? = null,
    /** Lỗi khi ghi dữ liệu (hiển thị phía trên nút Lưu). */
    val saveError: String? = null
)

/**
 * Màn hình Thêm / Sửa mục đi chợ – ViewModel MVVM (đã gắn ShoppingItemValidator).
 * PHỤ TRÁCH: Lê Phi Trường.
 */
class AddEditShoppingItemViewModel(
    private val itemId: Long,
    private val shoppingRepository: ShoppingRepository
) : ViewModel() {

    private val isExistingItem = itemId != NEW_SHOPPING_ITEM_ID && itemId > 0L

    private val _formState = MutableStateFlow(
        AddEditShoppingFormState(isEditMode = isExistingItem, isLoading = isExistingItem)
    )
    val formState: StateFlow<AddEditShoppingFormState> = _formState.asStateFlow()

    init {
        if (isExistingItem) loadExistingItem(itemId)
    }

    private fun loadExistingItem(id: Long) {
        viewModelScope.launch {
            val existing = try {
                shoppingRepository.getItemById(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }

            if (existing == null) {
                _formState.update {
                    it.copy(
                        isLoading = false,
                        loadError = "Không tìm thấy mục đi chợ này. Có thể nó đã bị xóa."
                    )
                }
                return@launch
            }

            _formState.update {
                it.copy(
                    isEditMode = true,
                    isLoading = false,
                    name = existing.name,
                    quantity = if (existing.quantity % 1.0 == 0.0) {
                        existing.quantity.toInt().toString()
                    } else {
                        existing.quantity.toString()
                    },
                    unit = existing.unit,
                    note = existing.note,
                    recipeName = existing.recipeName,
                    isChecked = existing.isChecked
                )
            }
        }
    }

    fun onNameChange(value: String) {
        _formState.update { it.copy(name = value, nameError = null) }
    }

    fun onQuantityChange(value: String) {
        _formState.update { it.copy(quantity = value, quantityError = null) }
    }

    fun onUnitChange(value: String) {
        _formState.update { it.copy(unit = value) }
    }

    fun onNoteChange(value: String) {
        _formState.update { it.copy(note = value) }
    }

    fun saveItem(onSaved: () -> Unit) {
        val current = _formState.value
        // Chặn bấm Lưu nhiều lần (tránh tạo trùng mục) hoặc lưu khi chưa nạp xong / nạp lỗi.
        if (current.isSaving || current.isLoading || current.loadError != null) return

        val validation = ShoppingItemValidator.validate(current.name, current.quantity)
        if (!validation.isValid) {
            _formState.update {
                it.copy(
                    nameError = validation.nameError,
                    quantityError = validation.quantityError
                )
            }
            return
        }

        val parsedQuantity = validation.parsedQuantity ?: return
        _formState.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            val targetId = if (current.isEditMode && itemId > 0L) itemId else 0L
            try {
                shoppingRepository.upsertItem(
                    ShoppingItem(
                        id = targetId,
                        name = current.name.trim(),
                        quantity = parsedQuantity,
                        unit = current.unit.trim(),
                        note = current.note.trim(),
                        recipeName = current.recipeName,
                        isChecked = current.isChecked
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _formState.update {
                    it.copy(
                        isSaving = false,
                        saveError = "Không thể lưu mục đi chợ. Vui lòng thử lại."
                    )
                }
                return@launch
            }
            _formState.update { it.copy(isSaving = false) }
            onSaved()
        }
    }
}
