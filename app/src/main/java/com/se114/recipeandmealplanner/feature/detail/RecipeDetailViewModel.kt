package com.se114.recipeandmealplanner.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Màn hình Chi tiết công thức – ViewModel khung MVVM.
 * PHỤ TRÁCH MỞ RỘNG: Dương Nguyễn Phú Quý (tích hợp lookupMealById từ API, mở YouTube Intent, chọn nguyên liệu).
 */
class RecipeDetailViewModel(
    private val mealId: String,
    private val recipeRepository: RecipeRepository,
    private val shoppingRepository: ShoppingRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<Recipe>>(UiState.Loading)
    val uiState: StateFlow<UiState<Recipe>> = _uiState.asStateFlow()

    val isFavorite: StateFlow<Boolean> = recipeRepository
        .observeIsFavorite(mealId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    private val _addedToShoppingMessage = MutableStateFlow<String?>(null)
    val addedToShoppingMessage: StateFlow<String?> = _addedToShoppingMessage.asStateFlow()

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            recipeRepository.getRecipeDetail(mealId)
                .onSuccess { recipe ->
                    _uiState.value = UiState.Success(recipe)
                }
                .onFailure { error ->
                    _uiState.value = UiState.Error(
                        error.message ?: "Không thể tải chi tiết công thức."
                    )
                }
        }
    }

    fun toggleFavorite() {
        val currentRecipe = (_uiState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            if (isFavorite.value) {
                recipeRepository.removeFavorite(currentRecipe.idMeal)
            } else {
                recipeRepository.saveFavorite(currentRecipe)
            }
        }
    }

    fun addAllIngredientsToShoppingList() {
        val currentRecipe = (_uiState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            shoppingRepository.addItemsFromRecipe(
                recipeName = currentRecipe.name,
                ingredients = currentRecipe.ingredients
            )
            _addedToShoppingMessage.value =
                "Đã thêm ${currentRecipe.ingredients.size} nguyên liệu vào danh sách đi chợ."
        }
    }

    fun clearMessage() {
        _addedToShoppingMessage.value = null
    }
}
