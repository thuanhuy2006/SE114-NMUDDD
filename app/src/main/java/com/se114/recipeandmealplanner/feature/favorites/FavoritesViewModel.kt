package com.se114.recipeandmealplanner.feature.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.domain.displayName
import com.se114.recipeandmealplanner.core.domain.withoutAccents
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel màn hình Món yêu thích (Dương Nguyễn Phú Quý).
 * Đọc danh sách từ Room (xem được khi offline), tìm nhanh theo tên / danh mục / nguyên liệu và bỏ lưu.
 *
 * - Chưa lưu món nào -> [UiState.Empty].
 * - Đã có món -> [UiState.Success] với danh sách đã lọc theo [searchQuery] (có thể rỗng nếu không khớp).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FavoritesViewModel(
    private val recipeRepository: RecipeRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /** Tăng giá trị để đăng ký lại luồng Room sau khi gặp lỗi. */
    private val reloadTrigger = MutableStateFlow(0)

    val uiState: StateFlow<UiState<List<Recipe>>> = reloadTrigger
        .flatMapLatest {
            combine(recipeRepository.observeFavorites(), _searchQuery) { favorites, query ->
                favorites to query
            }
                .map<Pair<List<Recipe>, String>, UiState<List<Recipe>>> { (favorites, query) ->
                    if (favorites.isEmpty()) {
                        UiState.Empty("Bạn chưa lưu món ăn yêu thích nào.")
                    } else {
                        UiState.Success(filterFavorites(favorites, query))
                    }
                }
                .onStart { emit(UiState.Loading) }
                .catch { error ->
                    emit(UiState.Error(error.message ?: "Không thể đọc danh sách món yêu thích."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun retry() {
        reloadTrigger.value += 1
    }

    fun removeFavorite(idMeal: String) {
        viewModelScope.launch {
            recipeRepository.removeFavorite(idMeal)
        }
    }

    /** Hoàn tác thao tác bỏ lưu (dùng cho nút "Hoàn tác" trên Snackbar). */
    fun restoreFavorite(recipe: Recipe) {
        viewModelScope.launch {
            recipeRepository.saveFavorite(recipe)
        }
    }
}

internal fun filterFavorites(favorites: List<Recipe>, query: String): List<Recipe> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return favorites
    return favorites.filter { recipe ->
        recipe.name.contains(keyword, ignoreCase = true) ||
            recipe.displayName.withoutAccents().contains(keyword.withoutAccents()) ||
            recipe.category.contains(keyword, ignoreCase = true) ||
            recipe.area.contains(keyword, ignoreCase = true) ||
            recipe.ingredients.any { it.name.contains(keyword, ignoreCase = true) }
    }
}
