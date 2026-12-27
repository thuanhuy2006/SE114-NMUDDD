package com.se114.recipeandmealplanner.feature.explore

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.se114.recipeandmealplanner.core.domain.CountryCatalog
import com.se114.recipeandmealplanner.core.domain.displayName
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.components.EmptyState
import com.se114.recipeandmealplanner.core.ui.components.ErrorRetryState
import com.se114.recipeandmealplanner.core.ui.components.LoadingState
import com.se114.recipeandmealplanner.core.ui.state.UiState
import com.se114.recipeandmealplanner.feature.explore.ExploreViewModel.Companion.ALL_CATEGORIES

/**
 * Màn hình Khám phá – tìm kiếm theo tên món/nguyên liệu, lọc theo danh mục, ảnh Coil, thử lại khi lỗi.
 * PHỤ TRÁCH: Lê Phi Trường.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    viewModel: ExploreViewModel,
    onRecipeClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()

    val countries by viewModel.countries.collectAsStateWithLifecycle()
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()
    var showCountryPicker by rememberSaveable { mutableStateOf(false) }

    val hasActiveFilter = searchQuery.isNotBlank() || selectedCategory != ALL_CATEGORIES

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = "Khám phá công thức") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ExploreSearchField(
                query = searchQuery,
                onQueryChange = viewModel::onSearchQueryChange,
                onSearch = viewModel::onSearchSubmit,
                onClear = viewModel::onClearSearch
            )

            CountryChip(
                selected = selectedCountry,
                onClick = {
                    if (countries.isEmpty()) viewModel.loadCountries()
                    showCountryPicker = true
                }
            )

            if (categories.isNotEmpty()) {
                CategoryChips(
                    categories = categories,
                    selected = selectedCategory,
                    onSelect = viewModel::onCategorySelected
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (val state = uiState) {
                    is UiState.Loading -> LoadingState()

                    is UiState.Empty -> EmptyState(
                        title = if (hasActiveFilter) "Không tìm thấy công thức" else "Chưa có công thức",
                        subtitle = state.message,
                        actionLabel = when {
                            hasActiveFilter -> "Xóa bộ lọc"
                            selectedCountry != null -> "Xem tất cả quốc gia"
                            else -> null
                        },
                        onAction = when {
                            hasActiveFilter -> viewModel::clearFilters
                            selectedCountry != null -> {
                                { viewModel.onCountrySelected(null) }
                            }
                            else -> null
                        }
                    )

                    is UiState.Error -> ErrorRetryState(
                        message = state.message,
                        onRetry = viewModel::retry
                    )

                    is UiState.Success -> ExploreRecipeList(
                        recipes = state.data,
                        onRecipeClick = onRecipeClick
                    )
                }
            }
        }
    }

    if (showCountryPicker) {
        CountryPickerSheet(
            countries = countries,
            selected = selectedCountry,
            onSelect = { country ->
                showCountryPicker = false
                viewModel.onCountrySelected(country)
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

@Composable
private fun ExploreSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(text = "Tìm theo tên món hoặc nguyên liệu...") },
        leadingIcon = {
            Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("explore_search_clear")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Xóa từ khóa tìm kiếm"
                    )
                }
            }
        } else {
            null
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                onSearch()
                focusManager.clearFocus()
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("explore_search_field")
    )
}

@Composable
private fun CategoryChips(
    categories: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .testTag("explore_category_chips"),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items = listOf(ALL_CATEGORIES) + categories, key = { it }) { category ->
            FilterChip(
                selected = category == selected,
                onClick = { onSelect(category) },
                label = { Text(text = category) },
                modifier = Modifier.testTag("explore_category_chip_$category")
            )
        }
    }
}

@Composable
private fun ExploreRecipeList(
    recipes: List<Recipe>,
    onRecipeClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("explore_recipe_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items = recipes, key = { it.idMeal }) { recipe ->
            RecipeCard(
                recipe = recipe,
                onClick = { onRecipeClick(recipe.idMeal) }
            )
        }
    }
}

@Composable
private fun RecipeCard(
    recipe: Recipe,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Kết quả lọc của TheMealDB (filter.php) không có khu vực / nguyên liệu nên chỉ hiện phần có dữ liệu.
    val meta = buildList {
        if (recipe.category.isNotBlank()) add(recipe.category)
        if (recipe.area.isNotBlank()) add(CountryCatalog.fromApiName(recipe.area).displayName)
        if (recipe.ingredients.isNotEmpty()) add("${recipe.ingredients.size} nguyên liệu")
    }.joinToString(" • ")

    val placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("explore_recipe_card_${recipe.idMeal}")
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = recipe.thumbnailUrl.ifBlank { null },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = placeholder,
                error = placeholder,
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                Text(
                    text = recipe.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (meta.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
