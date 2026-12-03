package com.se114.recipeandmealplanner.feature.shopping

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import com.se114.recipeandmealplanner.core.ui.components.EmptyState
import com.se114.recipeandmealplanner.core.ui.components.ErrorRetryState
import com.se114.recipeandmealplanner.core.ui.components.LoadingState
import com.se114.recipeandmealplanner.core.ui.state.UiState

/**
 * Màn hình Danh sách đi chợ – Giao diện khung.
 * PHỤ TRÁCH MỞ RỘNG: Lê Phi Trường (lọc nhanh, thống kê tiến độ, tối ưu UI CRUD).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingListScreen(
    viewModel: ShoppingListViewModel,
    onAddItemClick: () -> Unit,
    onEditItemClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = "Danh sách đi chợ") },
                actions = {
                    if (uiState is UiState.Success &&
                        (uiState as UiState.Success<List<ShoppingItem>>).data.any { it.isChecked }
                    ) {
                        TextButton(onClick = { viewModel.deleteCheckedItems() }) {
                            Text(text = "Xóa đã mua")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddItemClick,
                modifier = Modifier.testTag("shopping_add_fab")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Thêm mục đi chợ"
                )
            }
        }
    ) { innerPadding ->
        when (val state = uiState) {
            is UiState.Loading -> LoadingState(modifier = Modifier.padding(innerPadding))
            is UiState.Empty -> EmptyState(
                title = "Danh sách đi chợ trống",
                subtitle = state.message,
                actionLabel = "Thêm nguyên liệu",
                onAction = onAddItemClick,
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Error -> ErrorRetryState(
                message = state.message,
                onRetry = {},
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Success -> ShoppingItemList(
                items = state.data,
                onToggleChecked = { viewModel.toggleChecked(it) },
                onEditClick = onEditItemClick,
                onDeleteClick = { viewModel.deleteItem(it) },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
private fun ShoppingItemList(
    items: List<ShoppingItem>,
    onToggleChecked: (ShoppingItem) -> Unit,
    onEditClick: (Long) -> Unit,
    onDeleteClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("shopping_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items = items, key = { it.id }) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.isChecked,
                        onCheckedChange = { onToggleChecked(item) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            textDecoration = if (item.isChecked) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            }
                        )
                        val detailLine = buildString {
                            append(formatQuantity(item.quantity))
                            if (item.unit.isNotBlank()) append(" ${item.unit}")
                            if (!item.recipeName.isNullOrBlank()) append(" • ${item.recipeName}")
                        }
                        Text(
                            text = detailLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onEditClick(item.id) }) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Sửa mục đi chợ"
                        )
                    }
                    IconButton(onClick = { onDeleteClick(item.id) }) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Xóa mục đi chợ"
                        )
                    }
                }
            }
        }
    }
}

private fun formatQuantity(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
