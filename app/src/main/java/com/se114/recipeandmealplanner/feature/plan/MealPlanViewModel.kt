package com.se114.recipeandmealplanner.feature.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.data.MealPlanRepository
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.domain.DAYS_IN_WEEK
import com.se114.recipeandmealplanner.core.domain.PlanShoppingLine
import com.se114.recipeandmealplanner.core.domain.PlannedDish
import com.se114.recipeandmealplanner.core.domain.displayName
import com.se114.recipeandmealplanner.core.domain.mergeIngredients
import com.se114.recipeandmealplanner.core.domain.planLabel
import com.se114.recipeandmealplanner.core.domain.startOfWeek
import com.se114.recipeandmealplanner.core.domain.subtractBought
import com.se114.recipeandmealplanner.core.model.Country
import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.PlannedMeal
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import com.se114.recipeandmealplanner.core.translation.CookingGlossary
import com.se114.recipeandmealplanner.core.translation.RecipeTranslationRepository
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

data class PlanDay(val date: LocalDate, val isToday: Boolean, val meals: List<PlannedMeal>) {
    fun mealsAt(slot: MealSlot): List<PlannedMeal> = meals.filter { it.slot == slot }
}

data class PlanWeek(val start: LocalDate, val isCurrent: Boolean, val days: List<PlanDay>) {
    val mealCount: Int get() = days.sumOf { it.meals.size }
}

/** Bảng chọn món cho một bữa. Chưa gõ gì thì gợi ý món yêu thích và món bản địa. */
data class DishPicker(
    val date: LocalDate,
    val slot: MealSlot,
    val query: String = "",
    val recipes: UiState<List<Recipe>> = UiState.Loading,
    val isAdding: Boolean = false,
    val error: String? = null
)

/** Danh sách đi chợ của tuần để xem trước; [lines] = null khi đang gom. */
data class ShoppingDraft(
    val planLabel: String,
    val lines: List<PlanShoppingLine>? = null,
    val excluded: Set<Int> = emptySet(),
    val replacesOld: Boolean = false,
    val isSaving: Boolean = false
) {
    val chosenCount: Int get() = (lines?.size ?: 0) - excluded.size
}

/**
 * ViewModel màn hình Kế hoạch bữa ăn: lịch theo tuần, chọn món cho từng bữa, và gộp nguyên liệu
 * của cả tuần vào Đi chợ.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MealPlanViewModel(
    private val mealPlanRepository: MealPlanRepository,
    private val recipeRepository: RecipeRepository,
    private val shoppingRepository: ShoppingRepository,
    private val translationRepository: RecipeTranslationRepository? = null,
    private val homeCountry: Country? = null,
    private val today: () -> LocalDate = LocalDate::now
) : ViewModel() {

    private val weekStart = MutableStateFlow(today().startOfWeek())
    private val reloadTrigger = MutableStateFlow(0)

    val uiState: StateFlow<UiState<PlanWeek>> = reloadTrigger
        .flatMapLatest { weekStart }
        .flatMapLatest { start ->
            mealPlanRepository.observeMeals(start, start.plusDays(DAYS_IN_WEEK - 1L))
                .map<List<PlannedMeal>, UiState<PlanWeek>> { UiState.Success(weekOf(start, it)) }
                .catch { emit(UiState.Error("Không thể tải kế hoạch bữa ăn. Vui lòng thử lại.")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    private val _picker = MutableStateFlow<DishPicker?>(null)
    val picker: StateFlow<DishPicker?> = _picker.asStateFlow()

    private val _shoppingDraft = MutableStateFlow<ShoppingDraft?>(null)
    val shoppingDraft: StateFlow<ShoppingDraft?> = _shoppingDraft.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _mealRemoved = MutableSharedFlow<PlannedMeal>(extraBufferCapacity = 1)
    /** Phát ra món vừa bỏ khỏi lịch để màn hình hiện "Hoàn tác". */
    val mealRemoved: SharedFlow<PlannedMeal> = _mealRemoved.asSharedFlow()

    private var searchJob: Job? = null
    private var draftJob: Job? = null

    private fun weekOf(start: LocalDate, meals: List<PlannedMeal>): PlanWeek {
        val now = today()
        return PlanWeek(
            start = start,
            isCurrent = start == now.startOfWeek(),
            days = List(DAYS_IN_WEEK) { offset ->
                val date = start.plusDays(offset.toLong())
                PlanDay(date, date == now, meals.filter { it.date == date })
            }
        )
    }

    fun previousWeek() = weekStart.update { it.minusWeeks(1) }

    fun nextWeek() = weekStart.update { it.plusWeeks(1) }

    fun goToCurrentWeek() {
        weekStart.value = today().startOfWeek()
    }

    fun retry() = reloadTrigger.update { it + 1 }

    // --- Lịch ---

    fun setPortion(meal: PlannedMeal, portion: Double) {
        viewModelScope.launch { mealPlanRepository.setPortion(meal.id, portion) }
    }

    fun removeMeal(meal: PlannedMeal) {
        viewModelScope.launch {
            mealPlanRepository.removeMeal(meal.id)
            _mealRemoved.tryEmit(meal)
        }
    }

    fun restoreMeal(meal: PlannedMeal) {
        viewModelScope.launch { mealPlanRepository.restoreMeal(meal) }
    }

    // --- Chọn món ---

    fun openPicker(date: LocalDate, slot: MealSlot) {
        _picker.value = DishPicker(date, slot)
        loadDishes("", debounceMs = 0)
    }

    fun closePicker() {
        searchJob?.cancel()
        _picker.value = null
    }

    fun onPickerQueryChange(query: String) {
        _picker.update { it?.copy(query = query, error = null) }
        loadDishes(query, debounceMs = SEARCH_DEBOUNCE_MS)
    }

    fun retryPicker() = loadDishes(_picker.value?.query.orEmpty(), debounceMs = 0)

    private fun loadDishes(query: String, debounceMs: Long) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(debounceMs)
            _picker.update { it?.copy(recipes = UiState.Loading) }
            val result = if (query.isBlank()) starterDishes() else recipeRepository.searchRecipes(query)
            val state = result.fold(
                onSuccess = { recipes ->
                    if (recipes.isEmpty()) {
                        UiState.Empty("Không tìm thấy món nào khớp với \"${query.trim()}\".")
                    } else {
                        UiState.Success(recipes)
                    }
                },
                onFailure = { UiState.Error(it.message ?: "Không tải được danh sách món.") }
            )
            _picker.update { it?.copy(recipes = state) }
        }
    }

    /** Món yêu thích trước rồi tới món bản địa; mất mạng thì vẫn chọn được món yêu thích. */
    private suspend fun starterDishes(): Result<List<Recipe>> {
        val favorites = recipeRepository.observeFavorites().first()
        val local = homeCountry?.let { recipeRepository.filterByCountry(it.apiName) }
            ?: recipeRepository.searchRecipes("")
        if (local.isFailure && favorites.isNotEmpty()) return Result.success(favorites)
        return local.map { (favorites + it).distinctBy(Recipe::idMeal) }
    }

    fun pickDish(recipe: Recipe) {
        val target = _picker.value ?: return
        if (target.isAdding) return
        _picker.value = target.copy(isAdding = true, error = null)
        viewModelScope.launch {
            // Danh sách lọc của TheMealDB chỉ có tên và ảnh nên phải lấy công thức đầy đủ.
            val full = if (recipe.ingredients.isNotEmpty()) {
                Result.success(recipe)
            } else {
                recipeRepository.getRecipeDetail(recipe.idMeal)
            }
            val added = full.mapCatching { mealPlanRepository.addMeal(target.date, target.slot, it) }
            _picker.update { current ->
                // Đã đóng bảng trong lúc chờ thì không mở lại.
                current?.copy(
                    isAdding = false,
                    error = when {
                        added.isFailure -> "Chưa thêm được món này. Hãy kiểm tra mạng rồi thử lại."
                        added.getOrNull() == false -> "Bữa này đã có \"${recipe.displayName}\"."
                        else -> null
                    }
                )
            }
            if (added.getOrNull() == true) closePicker()
        }
    }

    // --- Đi chợ ---

    /** Gom nguyên liệu cả tuần, trừ phần đã mua, rồi cho xem trước khi thêm vào Đi chợ. */
    fun prepareShopping() {
        val week = (uiState.value as? UiState.Success)?.data ?: return
        val meals = week.days.flatMap { it.meals }
        if (meals.isEmpty()) return
        val label = planLabel(week.start)
        _shoppingDraft.value = ShoppingDraft(label)
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            try {
                val names = shownIngredientNames(meals.map { it.recipe }.distinctBy { it.idMeal })
                val dishes = meals.map { meal ->
                    PlannedDish(
                        name = meal.recipe.displayName,
                        ingredients = meal.recipe.ingredients,
                        shownNames = names.getValue(meal.recipe.idMeal),
                        portion = meal.portion
                    )
                }
                val existing = shoppingRepository.observeAllItems().first()
                    .filter { it.recipeName == label }
                _shoppingDraft.value = ShoppingDraft(
                    planLabel = label,
                    lines = subtractBought(mergeIngredients(dishes), existing.filter { it.isChecked }),
                    replacesOld = existing.any { !it.isChecked }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _shoppingDraft.value = null
                _message.value = "Không gom được nguyên liệu. Vui lòng thử lại."
            }
        }
    }

    /**
     * Tên tiếng Việt của nguyên liệu từng món. Món chưa dịch được (mất mạng, chưa tải gói dịch) thì
     * tra bảng từ có sẵn, nên phần lớn nguyên liệu vẫn gộp được với món đã dịch.
     */
    private suspend fun shownIngredientNames(recipes: List<Recipe>): Map<String, List<String>> {
        var timeout = TRANSLATE_TIMEOUT_MS
        return recipes.associate { recipe ->
            val translated = translationRepository?.let { repository ->
                withTimeoutOrNull(timeout) { repository.translate(recipe).getOrNull() }
            }
            // Đã hỏng một lần thì các món sau chỉ kịp lấy bản dịch lưu sẵn, khỏi chờ lâu.
            if (translated == null) timeout = CACHED_ONLY_TIMEOUT_MS
            recipe.idMeal to (
                translated?.recipe?.ingredients?.map { it.name }
                    ?: recipe.ingredients.map { CookingGlossary.ingredient(it.name) ?: it.name }
                )
        }
    }

    fun toggleShoppingLine(index: Int) {
        _shoppingDraft.update { draft ->
            draft?.copy(
                excluded = if (index in draft.excluded) draft.excluded - index else draft.excluded + index
            )
        }
    }

    fun closeShoppingDraft() {
        if (_shoppingDraft.value?.isSaving == true) return
        draftJob?.cancel()
        _shoppingDraft.value = null
    }

    fun confirmShopping() {
        val draft = _shoppingDraft.value ?: return
        val lines = draft.lines?.filterIndexed { index, _ -> index !in draft.excluded }.orEmpty()
        if (draft.isSaving || lines.isEmpty()) return
        _shoppingDraft.value = draft.copy(isSaving = true)
        viewModelScope.launch {
            _message.value = try {
                shoppingRepository.replacePlanItems(draft.planLabel, lines.map { it.toShoppingItem() })
                "Đã thêm ${lines.size} nguyên liệu vào Đi chợ."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Không thể thêm vào Đi chợ. Vui lòng thử lại."
            }
            _shoppingDraft.value = null
        }
    }

    private fun PlanShoppingLine.toShoppingItem() = ShoppingItem(
        name = name,
        quantity = quantity,
        unit = unit,
        note = listOf(note, "Món: ${dishes.joinToString(", ")}")
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    )

    fun onMessageShown() {
        _message.value = null
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 400L
        const val TRANSLATE_TIMEOUT_MS = 30_000L
        const val CACHED_ONLY_TIMEOUT_MS = 1_000L
    }
}
