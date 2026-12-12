package com.se114.recipeandmealplanner.feature.suggest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.ai.MealSuggestion
import com.se114.recipeandmealplanner.core.ai.MealSuggestionRepository
import com.se114.recipeandmealplanner.core.ai.SuggestionRequest
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Số món yêu thích và số mục đi chợ hiện có, để hiển thị trên các nút chọn dữ liệu gợi ý. */
data class SuggestionContext(
    val favoriteCount: Int = 0,
    val shoppingItemCount: Int = 0
)

/**
 * ViewModel màn hình Gợi ý món bằng AI (Hồ Huy Thuận).
 *
 * - [uiState] = null: chưa hỏi AI lần nào (màn hình giới thiệu).
 * - Loading -> Success (danh sách món) / Empty (AI không gợi ý được) / Error (kèm nút Thử lại).
 * - Có thể dùng thêm Món yêu thích (Room) và Danh sách đi chợ (Room) làm dữ liệu cho AI.
 */
class SuggestViewModel(
    private val suggestionRepository: MealSuggestionRepository,
    private val recipeRepository: RecipeRepository,
    private val shoppingRepository: ShoppingRepository
) : ViewModel() {

    private val _preference = MutableStateFlow("")
    val preference: StateFlow<String> = _preference.asStateFlow()

    private val _useFavorites = MutableStateFlow(true)
    val useFavorites: StateFlow<Boolean> = _useFavorites.asStateFlow()

    private val _useShoppingList = MutableStateFlow(true)
    val useShoppingList: StateFlow<Boolean> = _useShoppingList.asStateFlow()

    val context: StateFlow<SuggestionContext> = combine(
        recipeRepository.observeFavorites(),
        shoppingRepository.observeAllItems()
    ) { favorites, items ->
        SuggestionContext(favoriteCount = favorites.size, shoppingItemCount = items.size)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SuggestionContext()
    )

    /** Chỉ bật nút "Gợi ý món" khi AI có ít nhất một nguồn dữ liệu. */
    val canSuggest: StateFlow<Boolean> = combine(
        _preference, _useFavorites, _useShoppingList, context
    ) { preference, useFavorites, useShopping, context ->
        preference.isNotBlank() ||
            (useFavorites && context.favoriteCount > 0) ||
            (useShopping && context.shoppingItemCount > 0)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false
    )

    private val _uiState = MutableStateFlow<UiState<List<MealSuggestion>>?>(null)
    val uiState: StateFlow<UiState<List<MealSuggestion>>?> = _uiState.asStateFlow()

    /** Tên các món đã thêm nguyên liệu thiếu vào đi chợ, để tránh thêm trùng nhiều lần. */
    private val _addedToShopping = MutableStateFlow<Set<String>>(emptySet())
    val addedToShopping: StateFlow<Set<String>> = _addedToShopping.asStateFlow()

    /** Thông báo ngắn cho Snackbar; UI gọi [onMessageShown] sau khi hiển thị. */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun onPreferenceChange(value: String) {
        _preference.value = value
    }

    fun onUseFavoritesChange(enabled: Boolean) {
        _useFavorites.value = enabled
    }

    fun onUseShoppingListChange(enabled: Boolean) {
        _useShoppingList.value = enabled
    }

    fun suggest() {
        if (_uiState.value is UiState.Loading) return
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            val request = try {
                buildRequest()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = UiState.Error("Không đọc được dữ liệu trong máy. Vui lòng thử lại.")
                return@launch
            }

            if (!request.hasInput) {
                _uiState.value = UiState.Empty(
                    "Hãy nhập mong muốn của bạn hoặc bật gợi ý theo Món yêu thích / Danh sách đi chợ."
                )
                return@launch
            }

            _uiState.value = suggestionRepository.suggestMeals(request).fold(
                onSuccess = { suggestions ->
                    _addedToShopping.value = emptySet()
                    if (suggestions.isEmpty()) {
                        UiState.Empty("AI chưa đưa ra được món phù hợp. Hãy thử mô tả mong muốn khác.")
                    } else {
                        UiState.Success(suggestions)
                    }
                },
                onFailure = { error ->
                    UiState.Error(error.message ?: "Không thể lấy gợi ý từ AI. Vui lòng thử lại.")
                }
            )
        }
    }

    fun retry() = suggest()

    /** Thêm các nguyên liệu còn thiếu của món vào Danh sách đi chợ. */
    fun addMissingIngredientsToShoppingList(suggestion: MealSuggestion) {
        if (suggestion.dishName in _addedToShopping.value) return
        if (suggestion.missingIngredients.isEmpty()) {
            _message.value = "Món \"${suggestion.dishName}\" không thiếu nguyên liệu nào."
            return
        }
        // Đánh dấu ngay để bấm liên tiếp hai lần cũng không thêm trùng.
        _addedToShopping.value = _addedToShopping.value + suggestion.dishName
        viewModelScope.launch {
            try {
                shoppingRepository.addItemsFromRecipe(
                    recipeName = suggestion.dishName,
                    ingredients = suggestion.missingIngredients.map { IngredientMeasure(it, "") }
                )
                _message.value = "Đã thêm ${suggestion.missingIngredients.size} nguyên liệu của " +
                    "\"${suggestion.dishName}\" vào danh sách đi chợ."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _addedToShopping.value = _addedToShopping.value - suggestion.dishName
                _message.value = "Không thể thêm vào danh sách đi chợ. Vui lòng thử lại."
            }
        }
    }

    fun onMessageShown() {
        _message.value = null
    }

    private suspend fun buildRequest(): SuggestionRequest {
        val favorites = if (_useFavorites.value) {
            recipeRepository.observeFavorites().first().map { it.name }
        } else {
            emptyList()
        }
        val shoppingItems = if (_useShoppingList.value) {
            shoppingRepository.observeAllItems().first().map { it.name }
        } else {
            emptyList()
        }
        return SuggestionRequest(
            preference = _preference.value.trim(),
            favoriteDishes = favorites,
            shoppingItems = shoppingItems
        )
    }
}
