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
 * ViewModel màn hình Chi tiết công thức (Dương Nguyễn Phú Quý).
 * - Tải chi tiết theo idMeal (API, hoặc bản offline nếu món đã lưu Yêu thích).
 * - Lưu / bỏ lưu Yêu thích.
 * - Chọn từng nguyên liệu (mặc định chọn tất cả) để chuyển sang Danh sách đi chợ.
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

    /** Vị trí (index) các nguyên liệu đang được chọn để thêm vào đi chợ. */
    private val _selectedIngredients = MutableStateFlow<Set<Int>>(emptySet())
    val selectedIngredients: StateFlow<Set<Int>> = _selectedIngredients.asStateFlow()

    /** Thông báo một lần hiển thị bằng Snackbar. */
    private val _addedToShoppingMessage = MutableStateFlow<String?>(null)
    val addedToShoppingMessage: StateFlow<String?> = _addedToShoppingMessage.asStateFlow()

    private var isAddingToShopping = false

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            recipeRepository.getRecipeDetail(mealId)
                .onSuccess { recipe ->
                    _selectedIngredients.value = recipe.ingredients.indices.toSet()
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
        val currentRecipe = currentRecipe() ?: return
        val wasFavorite = isFavorite.value
        viewModelScope.launch {
            if (wasFavorite) {
                recipeRepository.removeFavorite(currentRecipe.idMeal)
                _addedToShoppingMessage.value = "Đã bỏ \"${currentRecipe.name}\" khỏi Yêu thích."
            } else {
                recipeRepository.saveFavorite(currentRecipe)
                _addedToShoppingMessage.value =
                    "Đã lưu \"${currentRecipe.name}\" để xem cả khi không có mạng."
            }
        }
    }

    fun toggleIngredient(index: Int) {
        val size = currentRecipe()?.ingredients?.size ?: return
        if (index !in 0 until size) return
        _selectedIngredients.value = _selectedIngredients.value.let { current ->
            if (index in current) current - index else current + index
        }
    }

    /** Chọn tất cả nếu chưa chọn đủ; bỏ chọn tất cả nếu đã chọn đủ. */
    fun toggleSelectAllIngredients() {
        val size = currentRecipe()?.ingredients?.size ?: return
        _selectedIngredients.value =
            if (_selectedIngredients.value.size == size) emptySet() else (0 until size).toSet()
    }

    fun addSelectedIngredientsToShoppingList() {
        val recipe = currentRecipe() ?: return
        val chosen = recipe.ingredients.filterIndexed { index, _ ->
            index in _selectedIngredients.value
        }
        if (chosen.isEmpty()) {
            _addedToShoppingMessage.value = "Hãy chọn ít nhất một nguyên liệu cần mua."
            return
        }
        if (isAddingToShopping) return
        isAddingToShopping = true
        viewModelScope.launch {
            try {
                shoppingRepository.addItemsFromRecipe(
                    recipeName = recipe.name,
                    ingredients = chosen
                )
                _addedToShoppingMessage.value =
                    "Đã thêm ${chosen.size} nguyên liệu vào danh sách đi chợ."
            } finally {
                isAddingToShopping = false
            }
        }
    }

    /** Giữ lại cho mã cũ: chọn tất cả rồi thêm. */
    fun addAllIngredientsToShoppingList() {
        val recipe = currentRecipe() ?: return
        _selectedIngredients.value = recipe.ingredients.indices.toSet()
        addSelectedIngredientsToShoppingList()
    }

    fun onVideoUnavailable() {
        _addedToShoppingMessage.value = "Không tìm thấy ứng dụng để mở video hướng dẫn."
    }

    fun clearMessage() {
        _addedToShoppingMessage.value = null
    }

    private fun currentRecipe(): Recipe? = (_uiState.value as? UiState.Success)?.data
}
