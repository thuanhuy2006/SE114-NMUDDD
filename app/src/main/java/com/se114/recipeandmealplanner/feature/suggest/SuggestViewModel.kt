package com.se114.recipeandmealplanner.feature.suggest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.ai.MealSuggestion
import com.se114.recipeandmealplanner.core.ai.MealSuggestionRepository
import com.se114.recipeandmealplanner.core.ai.SuggestionErrorType
import com.se114.recipeandmealplanner.core.ai.SuggestionException
import com.se114.recipeandmealplanner.core.ai.SuggestionRequest
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.domain.displayName
import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

/** Lỗi đang hiển thị trên màn hình Gợi ý AI. */
data class SuggestionError(
    val type: SuggestionErrorType,
    val message: String,
    val retryAfterSeconds: Int? = null
)

/**
 * ViewModel màn hình Gợi ý món bằng AI (Hồ Huy Thuận).
 *
 * - [uiState] = null: chưa hỏi AI lần nào (màn hình giới thiệu).
 * - Loading -> Success (danh sách món) / Empty (AI không gợi ý được) / Error (kèm nút Thử lại).
 * - Có thể dùng thêm Món yêu thích (Room) và Danh sách đi chợ (Room) làm dữ liệu cho AI.
 * - Khi Gemini báo vượt giới hạn lượt gọi, khóa nút gợi ý và đếm ngược [cooldownSeconds].
 */
class SuggestViewModel(
    private val suggestionRepository: MealSuggestionRepository,
    private val recipeRepository: RecipeRepository,
    private val shoppingRepository: ShoppingRepository,
    private val homeCountry: String = ""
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

    /** Số giây còn phải chờ trước khi được gọi Gemini lại (0 = không phải chờ). */
    private val _cooldownSeconds = MutableStateFlow(0)
    val cooldownSeconds: StateFlow<Int> = _cooldownSeconds.asStateFlow()
    private var cooldownJob: Job? = null

    /** Lỗi gần nhất kèm loại lỗi, để UI hiển thị thông báo phù hợp; null khi không có lỗi. */
    private val _error = MutableStateFlow<SuggestionError?>(null)
    val error: StateFlow<SuggestionError?> = _error.asStateFlow()

    /** Chỉ bật nút "Gợi ý món" khi AI có ít nhất một nguồn dữ liệu và không phải chờ. */
    val canSuggest: StateFlow<Boolean> = combine(
        _preference, _useFavorites, _useShoppingList, context, _cooldownSeconds
    ) { preference, useFavorites, useShopping, context, cooldown ->
        cooldown == 0 && (
            preference.isNotBlank() ||
                (useFavorites && context.favoriteCount > 0) ||
                (useShopping && context.shoppingItemCount > 0)
            )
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

    /** Tên model Gemini đã trả lời lần gợi ý gần nhất. */
    private val _modelUsed = MutableStateFlow<String?>(null)
    val modelUsed: StateFlow<String?> = _modelUsed.asStateFlow()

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
        val waitSeconds = _cooldownSeconds.value
        if (waitSeconds > 0) {
            _message.value = "Vui lòng đợi $waitSeconds giây nữa rồi thử lại."
            return
        }
        _error.value = null
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            val request = try {
                buildRequest()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(
                    SuggestionError(
                        SuggestionErrorType.UNKNOWN,
                        "Không đọc được dữ liệu trong máy. Vui lòng thử lại."
                    )
                )
                return@launch
            }

            if (!request.hasInput) {
                _uiState.value = UiState.Empty(
                    "Hãy nhập mong muốn của bạn hoặc bật gợi ý theo Món yêu thích / Danh sách đi chợ."
                )
                return@launch
            }

            suggestionRepository.suggestMeals(request).fold(
                onSuccess = { result ->
                    val suggestions = result.suggestions
                    _addedToShopping.value = emptySet()
                    _modelUsed.value = result.model
                    _uiState.value = if (suggestions.isEmpty()) {
                        UiState.Empty("AI chưa đưa ra được món phù hợp. Hãy thử mô tả mong muốn khác.")
                    } else {
                        UiState.Success(suggestions)
                    }
                },
                onFailure = { error -> showError(error.toSuggestionError()) }
            )
        }
    }

    private fun showError(error: SuggestionError) {
        _modelUsed.value = null
        _error.value = error
        _uiState.value = UiState.Error(error.message)
        if (error.type == SuggestionErrorType.RATE_LIMITED) {
            startCooldown(error.retryAfterSeconds ?: DEFAULT_COOLDOWN_SECONDS)
        }
    }

    /** Khóa nút gợi ý và đếm ngược từng giây cho tới khi được gọi lại. */
    private fun startCooldown(seconds: Int) {
        cooldownJob?.cancel()
        if (seconds <= 0) {
            _cooldownSeconds.value = 0
            return
        }
        cooldownJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                _cooldownSeconds.value = remaining
                delay(1_000)
                remaining--
            }
            _cooldownSeconds.value = 0
        }
    }

    private fun Throwable.toSuggestionError(): SuggestionError = when (this) {
        is SuggestionException -> SuggestionError(type, message ?: UNKNOWN_ERROR, retryAfterSeconds)
        else -> SuggestionError(SuggestionErrorType.UNKNOWN, UNKNOWN_ERROR)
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
            recipeRepository.observeFavorites().first().map { it.displayName }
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
            shoppingItems = shoppingItems,
            homeCountry = homeCountry
        )
    }

    private companion object {
        const val DEFAULT_COOLDOWN_SECONDS = 30
        const val UNKNOWN_ERROR = "Không thể lấy gợi ý từ AI. Vui lòng thử lại."
    }
}
