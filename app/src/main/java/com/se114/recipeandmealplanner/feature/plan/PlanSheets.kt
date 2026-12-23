package com.se114.recipeandmealplanner.feature.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.se114.recipeandmealplanner.core.domain.PlanShoppingLine
import com.se114.recipeandmealplanner.core.domain.dayMonth
import com.se114.recipeandmealplanner.core.domain.displayName
import com.se114.recipeandmealplanner.core.domain.formatQuantity
import com.se114.recipeandmealplanner.core.domain.weekdayName
import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.components.EmptyState
import com.se114.recipeandmealplanner.core.ui.components.ErrorRetryState
import com.se114.recipeandmealplanner.core.ui.components.LoadingState
import com.se114.recipeandmealplanner.core.ui.state.UiState
import java.time.LocalDate

/** Số ngày chọn được khi thêm món từ màn hình Chi tiết: hết tuần này và cả tuần sau. */
private const val DAYS_AHEAD = 14

/** Chọn món cho một bữa trong lịch. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DishPickerSheet(
    picker: DishPicker,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onPick: (Recipe) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.fillMaxHeight(0.85f)) {
            Text(
                text = "Bữa ${picker.slot.label.lowercase()} ${picker.date.weekdayName()}, ${picker.date.dayMonth()}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            OutlinedTextField(
                value = picker.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Tìm món...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("plan_picker_search")
            )
            picker.error?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            if (picker.isAdding) LinearProgressIndicator(Modifier.fillMaxWidth())
            when (val state = picker.recipes) {
                is UiState.Loading -> LoadingState(message = "Đang tìm món...")
                is UiState.Empty -> EmptyState(title = "Không có món", subtitle = state.message)
                is UiState.Error -> ErrorRetryState(message = state.message, onRetry = onRetry)
                is UiState.Success -> LazyColumn(modifier = Modifier.testTag("plan_picker_list")) {
                    items(items = state.data, key = { it.idMeal }) { recipe ->
                        ListItem(
                            headlineContent = { Text(recipe.displayName) },
                            leadingContent = { DishImage(recipe, size = 48.dp) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clickable(enabled = !picker.isAdding) { onPick(recipe) }
                                .testTag("plan_pick_${recipe.idMeal}")
                        )
                    }
                }
            }
        }
    }
}

/** Xem trước danh sách đi chợ của tuần: bỏ chọn thứ đã có ở nhà rồi mới thêm. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShoppingDraftSheet(
    draft: ShoppingDraft,
    onToggle: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.fillMaxHeight(0.85f)) {
            Text(
                text = "Cần mua cho cả tuần",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            val lines = draft.lines
            when {
                lines == null -> LoadingState(message = "Đang gom nguyên liệu...")
                lines.isEmpty() -> EmptyState(
                    title = "Không còn gì phải mua",
                    subtitle = "Bạn đã mua đủ nguyên liệu cho các món trong tuần này."
                )
                else -> {
                    Text(
                        text = "Bỏ chọn thứ đã có sẵn ở nhà." + if (draft.replacesOld) {
                            " Danh sách này sẽ thay các mục chưa mua của lần tạo trước."
                        } else {
                            ""
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("plan_shopping_lines")
                    ) {
                        itemsIndexed(lines) { index, line ->
                            ShoppingLineRow(
                                line = line,
                                checked = index !in draft.excluded,
                                onToggle = { onToggle(index) }
                            )
                        }
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = draft.chosenCount > 0 && !draft.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .testTag("plan_shopping_confirm")
                    ) {
                        Text("Thêm ${draft.chosenCount} nguyên liệu vào Đi chợ")
                    }
                }
            }
        }
    }
}

@Composable
private fun ShoppingLineRow(line: PlanShoppingLine, checked: Boolean, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f)) {
            Text(line.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = line.dishes.joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp)
        ) {
            Text(
                text = "${formatQuantity(line.quantity)} ${line.unit}".trim(),
                style = MaterialTheme.typography.bodyLarge
            )
            if (line.note.isNotBlank()) {
                Text(
                    text = line.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Chọn ngày và bữa khi thêm món từ màn hình Chi tiết. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddToPlanSheet(
    today: LocalDate,
    onConfirm: (LocalDate, MealSlot) -> Unit,
    onDismiss: () -> Unit
) {
    var dayOffset by rememberSaveable { mutableIntStateOf(0) }
    var slot by rememberSaveable { mutableStateOf(MealSlot.DINNER) }
    val days = remember(today) { List(DAYS_AHEAD) { today.plusDays(it.toLong()) } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Text(
            text = "Thêm vào kế hoạch",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(days) { index, day ->
                FilterChip(
                    selected = index == dayOffset,
                    onClick = { dayOffset = index },
                    label = {
                        val name = if (index == 0) "Hôm nay" else day.weekdayName()
                        Text("$name, ${day.dayMonth()}")
                    },
                    modifier = Modifier.testTag("add_plan_day_$index")
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            MealSlot.entries.forEach { option ->
                FilterChip(
                    selected = option == slot,
                    onClick = { slot = option },
                    label = { Text("Bữa ${option.label.lowercase()}") },
                    modifier = Modifier.testTag("add_plan_slot_${option.name}")
                )
            }
        }
        Box(Modifier.padding(16.dp)) {
            Button(
                onClick = { onConfirm(days[dayOffset], slot) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_plan_confirm")
            ) {
                Text("Thêm món")
            }
        }
    }
}
