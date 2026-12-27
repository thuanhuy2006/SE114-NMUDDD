package com.se114.recipeandmealplanner.core.ui.state

/**
 * Chuẩn trạng thái giao diện MVVM dùng chung cho cả 3 thành viên.
 */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Empty(val message: String) : UiState<Nothing>
    data class Error(val message: String) : UiState<Nothing>
}
