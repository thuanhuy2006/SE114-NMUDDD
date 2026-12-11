package com.se114.recipeandmealplanner.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Màn hình Khám phá – ViewModel MVVM.
 * PHỤ TRÁCH: Lê Phi Trường (tìm kiếm theo tên món/nguyên liệu có debounce, lọc danh mục, thử lại khi lỗi mạng).
 *
 * - Gõ từ khóa: tự tìm sau [SEARCH_DEBOUNCE_MS] ms ngừng gõ (tránh gọi API mỗi ký tự).
 * - Bấm phím Tìm kiếm trên bàn phím: tìm ngay.
 * - Chọn danh mục: tìm ngay; nếu có cả từ khóa và danh mục thì lấy giao của hai kết quả.
 */
class ExploreViewModel(
    private val recipeRepository: RecipeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<List<Recipe>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<Recipe>>> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _categories = MutableStateFlow<List<String>>(emptyList())
    /** Danh sách danh mục (không gồm "Tất cả"). Rỗng nếu chưa tải được. */
    val categories: StateFlow<List<String>> = _categories.asStateFlow()

    private val _selectedCategory = MutableStateFlow(ALL_CATEGORIES)
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private var loadJob: Job? = null
    private var debounceJob: Job? = null

    init {
        // Thứ tự có chủ đích: tải công thức trước, danh mục sau, để test lỗi mạng giả lập
        // (shouldFailNextRequest) luôn rơi vào yêu cầu tải công thức đầu tiên.
        loadRecipes()
        loadCategories()
    }

    /** Gọi mỗi khi người dùng gõ vào ô tìm kiếm. */
    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            loadRecipes(query)
        }
    }

    /** Người dùng bấm phím Tìm kiếm: bỏ qua thời gian chờ debounce. */
    fun onSearchSubmit() {
        debounceJob?.cancel()
        loadRecipes()
    }

    /** Nút xóa (x) trong ô tìm kiếm. */
    fun onClearSearch() {
        debounceJob?.cancel()
        _searchQuery.value = ""
        loadRecipes()
    }

    fun onCategorySelected(category: String) {
        if (category == _selectedCategory.value) return
        _selectedCategory.value = category
        debounceJob?.cancel()
        loadRecipes()
    }

    /** Dùng cho nút "Xóa bộ lọc" ở trạng thái không có kết quả. */
    fun clearFilters() {
        debounceJob?.cancel()
        _searchQuery.value = ""
        _selectedCategory.value = ALL_CATEGORIES
        loadRecipes()
    }

    /** Nút "Thử lại" ở trạng thái lỗi: tải lại danh sách (và danh mục nếu trước đó chưa tải được). */
    fun retry() {
        loadRecipes()
        if (_categories.value.isEmpty()) loadCategories()
    }

    fun loadRecipes(query: String = _searchQuery.value) {
        val category = _selectedCategory.value
        loadJob?.cancel() // chỉ giữ kết quả của yêu cầu mới nhất
        loadJob = viewModelScope.launch {
            _uiState.value = UiState.Loading
            fetchRecipes(query, category)
                .onSuccess { recipes ->
                    _uiState.value = if (recipes.isEmpty()) {
                        UiState.Empty(emptyMessage(query, category))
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

    fun loadCategories() {
        viewModelScope.launch {
            // Lỗi tải danh mục không chặn màn hình: chỉ ẩn hàng chip lọc.
            recipeRepository.getCategories().onSuccess { list ->
                _categories.value = list.filter { it.isNotBlank() && it != ALL_CATEGORIES }
            }
        }
    }

    private suspend fun fetchRecipes(query: String, category: String): Result<List<Recipe>> {
        val hasQuery = query.isNotBlank()
        val hasCategory = category != ALL_CATEGORIES
        return when {
            hasCategory && hasQuery -> {
                // filter.php của TheMealDB không có category/ingredients đầy đủ, nên giao theo idMeal.
                val byCategory = recipeRepository.filterByCategory(category)
                    .getOrElse { return Result.failure(it) }
                val ids = byCategory.map { it.idMeal }.toSet()
                recipeRepository.searchRecipes(query)
                    .map { found -> found.filter { it.idMeal in ids } }
            }
            hasCategory -> recipeRepository.filterByCategory(category)
            else -> recipeRepository.searchRecipes(query)
        }
    }

    private fun emptyMessage(query: String, category: String): String {
        val keyword = query.trim()
        val hasCategory = category != ALL_CATEGORIES
        return when {
            keyword.isNotEmpty() && hasCategory ->
                "Không tìm thấy món nào khớp “$keyword” trong danh mục $category."
            keyword.isNotEmpty() ->
                "Không tìm thấy món nào khớp “$keyword”. Hãy thử từ khóa hoặc nguyên liệu khác."
            hasCategory -> "Danh mục $category hiện chưa có món nào."
            else -> "Không tìm thấy công thức phù hợp."
        }
    }

    companion object {
        /** Nhãn "tất cả danh mục" – trùng với RealRecipeRepository.ALL_CATEGORIES / FakeRecipeRepository. */
        const val ALL_CATEGORIES = "Tất cả"
        const val SEARCH_DEBOUNCE_MS = 400L
    }
}
