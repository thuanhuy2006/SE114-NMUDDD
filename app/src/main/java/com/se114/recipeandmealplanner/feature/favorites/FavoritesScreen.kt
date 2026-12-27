package com.se114.recipeandmealplanner.feature.favorites

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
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
import kotlinx.coroutines.launch

/**
 * Màn hình Món yêu thích (Dương Nguyễn Phú Quý):
 * danh sách lưu trong Room kèm ảnh, tìm nhanh, bỏ lưu có Hoàn tác; dùng được khi không có mạng.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    viewModel: FavoritesViewModel,
    onRecipeClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = "Món yêu thích") }
            )
        }
    ) { innerPadding ->
        when (val state = uiState) {
            is UiState.Loading -> LoadingState(modifier = Modifier.padding(innerPadding))
            is UiState.Empty -> EmptyState(
                title = "Chưa có món yêu thích",
                subtitle = "${state.message}\nNhấn biểu tượng trái tim ở màn hình chi tiết để lưu món và xem lại cả khi không có mạng.",
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Error -> ErrorRetryState(
                message = state.message,
                onRetry = viewModel::retry,
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Success -> FavoritesList(
                recipes = state.data,
                searchQuery = searchQuery,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                onRecipeClick = onRecipeClick,
                onRemoveClick = { recipe ->
                    viewModel.removeFavorite(recipe.idMeal)
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = "Đã bỏ lưu \"${recipe.displayName}\".",
                            actionLabel = "Hoàn tác"
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreFavorite(recipe)
                        }
                    }
                },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
private fun FavoritesList(
    recipes: List<Recipe>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onRecipeClick: (String) -> Unit,
    onRemoveClick: (Recipe) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("favorites_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("favorites_search_field"),
                singleLine = true,
                placeholder = { Text("Tìm trong món yêu thích") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Xóa từ khóa")
                        }
                    }
                }
            )
        }

        if (recipes.isEmpty()) {
            item(key = "no_match") {
                Text(
                    text = "Không có món yêu thích nào khớp với \"${searchQuery.trim()}\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp)
                        .testTag("favorites_no_match")
                )
            }
        }

        items(items = recipes, key = { it.idMeal }) { recipe ->
            FavoriteRecipeCard(
                recipe = recipe,
                onClick = { onRecipeClick(recipe.idMeal) },
                onRemoveClick = { onRemoveClick(recipe) }
            )
        }
    }
}

@Composable
private fun FavoriteRecipeCard(
    recipe: Recipe,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val placeholder = rememberVectorPainter(Icons.Outlined.Restaurant)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("favorite_card_${recipe.idMeal}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = recipe.thumbnailUrl.ifBlank { null },
                    contentDescription = "Ảnh món ${recipe.displayName}",
                    contentScale = ContentScale.Crop,
                    placeholder = placeholder,
                    error = placeholder,
                    fallback = placeholder,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recipe.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = listOf(
                    recipe.category,
                    CountryCatalog.fromApiName(recipe.area).displayName
                )
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${recipe.ingredients.size} nguyên liệu",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRemoveClick,
                modifier = Modifier.testTag("favorite_remove_${recipe.idMeal}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Bỏ lưu yêu thích"
                )
            }
        }
    }
}
