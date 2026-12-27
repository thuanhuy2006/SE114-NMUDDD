package com.se114.recipeandmealplanner.feature.shopping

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.se114.recipeandmealplanner.core.domain.formatQuantity
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import com.se114.recipeandmealplanner.core.ui.components.EmptyState
import com.se114.recipeandmealplanner.core.ui.components.ErrorRetryState
import com.se114.recipeandmealplanner.core.ui.components.LoadingState
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.flow.collectLatest

/**
 * Màn hình Danh sách đi chợ – lọc nhanh, thống kê tiến độ, CRUD có xác nhận và hoàn tác xóa.
 * PHỤ TRÁCH: Lê Phi Trường.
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
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showClearCheckedDialog by rememberSaveable { mutableStateOf(false) }

    // Mỗi lần xóa một mục: hiện Snackbar cho phép Hoàn tác (mục mới nhất thay thế Snackbar cũ).
    LaunchedEffect(viewModel) {
        viewModel.itemDeleted.collectLatest { deleted ->
            val result = snackbarHostState.showSnackbar(
                message = "Đã xóa “${deleted.name}”",
                actionLabel = "Hoàn tác",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreItem(deleted)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = "Danh sách đi chợ") },
                actions = {
                    if (progress.checked > 0) {
                        TextButton(
                            onClick = { showClearCheckedDialog = true },
                            modifier = Modifier.testTag("shopping_clear_checked_button")
                        ) {
                            Text(text = "Xóa đã mua")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (progress.total > 0) {
                ProgressSummary(progress = progress)
                FilterRow(
                    selected = selectedFilter,
                    progress = progress,
                    onSelect = viewModel::onFilterSelected
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (val state = uiState) {
                    is UiState.Loading -> LoadingState()

                    is UiState.Empty -> if (progress.total == 0) {
                        EmptyState(
                            title = "Danh sách đi chợ trống",
                            subtitle = state.message,
                            actionLabel = "Thêm nguyên liệu",
                            onAction = onAddItemClick
                        )
                    } else {
                        // Có mục nhưng bộ lọc hiện tại không khớp mục nào.
                        EmptyState(
                            title = "Không có mục nào",
                            subtitle = state.message
                        )
                    }

                    is UiState.Error -> ErrorRetryState(
                        message = state.message,
                        onRetry = viewModel::retry
                    )

                    is UiState.Success -> ShoppingItemList(
                        items = state.data,
                        onToggleChecked = viewModel::toggleChecked,
                        onEditClick = onEditItemClick,
                        onDeleteClick = viewModel::deleteItem
                    )
                }
            }
        }
    }

    if (showClearCheckedDialog) {
        AlertDialog(
            onDismissRequest = { showClearCheckedDialog = false },
            title = { Text(text = "Xóa các mục đã mua?") },
            text = {
                Text(text = "${progress.checked} mục đã đánh dấu mua sẽ bị xóa khỏi danh sách.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCheckedItems()
                        showClearCheckedDialog = false
                    },
                    modifier = Modifier.testTag("shopping_clear_checked_confirm")
                ) {
                    Text(text = "Xóa")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCheckedDialog = false }) {
                    Text(text = "Hủy")
                }
            }
        )
    }
}

@Composable
private fun ProgressSummary(
    progress: ShoppingProgress,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("shopping_progress")
    ) {
        Text(
            text = if (progress.remaining == 0) {
                "Đã mua đủ ${progress.total}/${progress.total} món"
            } else {
                "Đã mua ${progress.checked}/${progress.total} món • còn ${progress.remaining} món"
            },
            style = MaterialTheme.typography.titleSmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress.fraction },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FilterRow(
    selected: ShoppingFilter,
    progress: ShoppingProgress,
    onSelect: (ShoppingFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("shopping_filter_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ShoppingFilter.entries.forEach { filter ->
            val count = when (filter) {
                ShoppingFilter.ALL -> progress.total
                ShoppingFilter.TO_BUY -> progress.remaining
                ShoppingFilter.BOUGHT -> progress.checked
            }
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(text = "${filter.label} ($count)") },
                modifier = Modifier.testTag("shopping_filter_${filter.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun ShoppingItemList(
    items: List<ShoppingItem>,
    onToggleChecked: (ShoppingItem) -> Unit,
    onEditClick: (Long) -> Unit,
    onDeleteClick: (ShoppingItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    // Lưu qua cả lúc sang màn hình Thêm mục rồi quay lại, để nhận ra mục vừa thêm.
    var newestId by rememberSaveable { mutableStateOf<Long?>(null) }
    var shownItems by remember { mutableStateOf(items) }

    // LazyColumn mặc định bám theo mục đang đứng đầu màn hình: mục mới thêm bị đẩy khuất lên trên,
    // còn đánh dấu mục đầu thì danh sách nhảy theo nó xuống cuối. Vì vậy tự đặt lại vị trí cuộn.
    SideEffect {
        if (hasNewerItem(newestId, items)) {
            listState.requestScrollToItem(0)
        } else if (items != shownItems) {
            listState.requestScrollToItem(
                index = listState.firstVisibleItemIndex,
                scrollOffset = listState.firstVisibleItemScrollOffset
            )
        }
        newestId = items.maxOfOrNull { it.id }
        shownItems = items
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("shopping_list"),
        // Chừa chỗ phía dưới để nút + không che mục cuối.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items = items, key = { it.id }) { item ->
            ShoppingItemCard(
                item = item,
                onToggleChecked = { onToggleChecked(item) },
                onEditClick = { onEditClick(item.id) },
                onDeleteClick = { onDeleteClick(item) }
            )
        }
    }
}

@Composable
private fun ShoppingItemCard(
    item: ShoppingItem,
    onToggleChecked: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (item.isChecked) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("shopping_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isChecked,
                onCheckedChange = { onToggleChecked() },
                modifier = Modifier.testTag("shopping_item_checkbox_${item.id}")
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onToggleChecked)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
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
                if (item.note.isNotBlank()) {
                    Text(
                        text = item.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onEditClick,
                modifier = Modifier.testTag("shopping_edit_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Sửa mục đi chợ"
                )
            }
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("shopping_delete_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Xóa mục đi chợ"
                )
            }
        }
    }
}
