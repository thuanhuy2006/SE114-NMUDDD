package com.se114.recipeandmealplanner.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Màn hình Khám phá – ViewModel khung MVVM.
 * PHỤ TRÁCH MỞ RỘNG: Lê Phi Trường (tìm kiếm theo từ khóa/nguyên liệu, lọc danh mục, offline banner).
 */
class ExploreViewModel(
    private val recipeRepository: RecipeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<List<Recipe>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<Recipe>>> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    init {
        loadRecipes()
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun loadRecipes(query: String = _searchQuery.value) {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            recipeRepository.searchRecipes(query)
                .onSuccess { recipes ->
                    _uiState.value = if (recipes.isEmpty()) {
                        UiState.Empty("Không tìm thấy công thức phù hợp.")
                    } else {
                        UiState.Success(recipes)
                    }
                }
                .onFailure { error ->
                    _uiState.value = UiState.Error(
                        error.message ?: "Không thể tải danh sách món ăn. Vui lòng thử lại."
                    )
                }
        }
    }
}
