package com.se114.recipeandmealplanner.feature.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Màn hình Món yêu thích – ViewModel khung MVVM.
 * PHỤ TRÁCH MỞ RỘNG: Dương Nguyễn Phú Quý (đọc/xóa Room offline, tìm nhanh trong yêu thích).
 */
class FavoritesViewModel(
    private val recipeRepository: RecipeRepository
) : ViewModel() {

    val uiState: StateFlow<UiState<List<Recipe>>> = recipeRepository
        .observeFavorites()
        .map { favorites ->
            if (favorites.isEmpty()) {
                UiState.Empty("Bạn chưa lưu món ăn yêu thích nào.")
            } else {
                UiState.Success(favorites)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    fun removeFavorite(idMeal: String) {
        viewModelScope.launch {
            recipeRepository.removeFavorite(idMeal)
        }
    }
}
