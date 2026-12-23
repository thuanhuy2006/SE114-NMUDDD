package com.se114.recipeandmealplanner.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.data.MealPlanRepository
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.domain.dayMonth
import com.se114.recipeandmealplanner.core.domain.displayName
import com.se114.recipeandmealplanner.core.domain.weekdayName
import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.translation.RecipeTranslation
import com.se114.recipeandmealplanner.core.translation.RecipeTranslationRepository
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

/** Trạng thái bản tiếng Việt của món đang xem. */
sealed interface TranslationState {
    /** Không có bộ dịch hoặc chưa tải xong công thức gốc. */
    data object None : TranslationState
    data object Loading : TranslationState
    data class Ready(val translation: RecipeTranslation) : TranslationState
    data class Failed(val message: String) : TranslationState
}

/**
 * ViewModel màn hình Chi tiết công thức (Dương Nguyễn Phú Quý).
 * - Tải chi tiết theo idMeal (API, hoặc bản offline nếu món đã lưu Yêu thích).
 * - Hiện bản gốc trước, dịch xong thì đổi sang tiếng Việt; xem lại được bản gốc.
 * - Lưu / bỏ lưu Yêu thích.
 * - Chọn từng nguyên liệu (mặc định chọn tất cả) để chuyển sang Danh sách đi chợ.
 */
class RecipeDetailViewModel(
    private val mealId: String,
    private val recipeRepository: RecipeRepository,
    private val shoppingRepository: ShoppingRepository,
    private val translationRepository: RecipeTranslationRepository? = null,
    private val mealPlanRepository: MealPlanRepository? = null
) : ViewModel() {

    private val _translation = MutableStateFlow<TranslationState>(TranslationState.None)
    val translation: StateFlow<TranslationState> = _translation.asStateFlow()

    private val _showOriginal = MutableStateFlow(false)
    val showOriginal: StateFlow<Boolean> = _showOriginal.asStateFlow()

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
    private var translationJob: Job? = null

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
                    translate(recipe)
                }
                .onFailure { error ->
                    _uiState.value = UiState.Error(
                        error.message ?: "Không thể tải chi tiết công thức."
                    )
                }
        }
    }

    private fun translate(recipe: Recipe) {
        val repository = translationRepository ?: return
        translationJob?.cancel()
        translationJob = viewModelScope.launch {
            _translation.value = TranslationState.Loading
            _translation.value = repository.translate(recipe).fold(
                onSuccess = { TranslationState.Ready(it) },
                onFailure = {
                    TranslationState.Failed(it.message ?: "Chưa dịch được công thức này.")
                }
            )
        }
    }

    fun retryTranslation() {
        currentRecipe()?.let(::translate)
    }

    fun toggleOriginal() {
        _showOriginal.value = !_showOriginal.value
    }

    fun toggleFavorite() {
        val currentRecipe = currentRecipe() ?: return
        val wasFavorite = isFavorite.value
        viewModelScope.launch {
            if (wasFavorite) {
                recipeRepository.removeFavorite(currentRecipe.idMeal)
                _addedToShoppingMessage.value = "Đã bỏ \"${currentRecipe.displayName}\" khỏi Yêu thích."
            } else {
                recipeRepository.saveFavorite(currentRecipe)
                _addedToShoppingMessage.value =
                    "Đã lưu \"${currentRecipe.displayName}\" để xem cả khi không có mạng."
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
        val chosen = shownRecipe(recipe).ingredients.filterIndexed { index, _ ->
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
                    recipeName = recipe.displayName,
                    ingredients = chosen
                )
                _addedToShoppingMessage.value =
                    "Đã thêm ${chosen.size} nguyên liệu vào danh sách đi chợ."
            } finally {
                isAddingToShopping = false
            }
        }
    }

    /** Xếp món vào lịch. Lưu công thức gốc; tên và nguyên liệu tiếng Việt lấy theo bản dịch khi cần. */
    fun addToPlan(date: LocalDate, slot: MealSlot) {
        val recipe = currentRecipe() ?: return
        val repository = mealPlanRepository ?: return
        viewModelScope.launch {
            val meal = "bữa ${slot.label.lowercase()} ${date.weekdayName()}, ${date.dayMonth()}"
            _addedToShoppingMessage.value = try {
                if (repository.addMeal(date, slot, recipe)) {
                    "Đã thêm \"${recipe.displayName}\" vào $meal."
                } else {
                    "Món này đã có trong $meal."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Không thể thêm vào kế hoạch. Vui lòng thử lại."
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

    /** Công thức theo ngôn ngữ đang hiển thị, để Đi chợ khớp với những gì người dùng nhìn thấy. */
    private fun shownRecipe(original: Recipe): Recipe {
        val ready = _translation.value as? TranslationState.Ready
        return if (ready == null || _showOriginal.value) original else ready.translation.recipe
    }

    private fun currentRecipe(): Recipe? = (_uiState.value as? UiState.Success)?.data
}
