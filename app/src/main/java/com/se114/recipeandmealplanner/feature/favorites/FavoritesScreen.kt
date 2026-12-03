package com.se114.recipeandmealplanner.feature.favorites

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.components.EmptyState
import com.se114.recipeandmealplanner.core.ui.components.ErrorRetryState
import com.se114.recipeandmealplanner.core.ui.components.LoadingState
import com.se114.recipeandmealplanner.core.ui.state.UiState

/**
 * Màn hình Món yêu thích – Giao diện khung.
 * PHỤ TRÁCH MỞ RỘNG: Dương Nguyễn Phú Quý (hiển thị ảnh món ăn offline, tìm kiếm trong yêu thích).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    viewModel: FavoritesViewModel,
    onRecipeClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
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
                subtitle = state.message,
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Error -> ErrorRetryState(
                message = state.message,
                onRetry = {},
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Success -> FavoritesList(
                recipes = state.data,
                onRecipeClick = onRecipeClick,
                onRemoveClick = { viewModel.removeFavorite(it) },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
private fun FavoritesList(
    recipes: List<Recipe>,
    onRecipeClick: (String) -> Unit,
    onRemoveClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("favorites_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items = recipes, key = { it.idMeal }) { recipe ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onRecipeClick(recipe.idMeal) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = recipe.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${recipe.category} • ${recipe.area}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onRemoveClick(recipe.idMeal) }) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Bỏ lưu yêu thích"
                        )
                    }
                }
            }
        }
    }
}
