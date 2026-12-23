package com.se114.recipeandmealplanner.feature.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.se114.recipeandmealplanner.core.domain.dayMonth
import com.se114.recipeandmealplanner.core.domain.displayName
import com.se114.recipeandmealplanner.core.domain.formatQuantity
import com.se114.recipeandmealplanner.core.domain.weekRange
import com.se114.recipeandmealplanner.core.domain.weekdayName
import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.PlannedMeal
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.components.EmptyState
import com.se114.recipeandmealplanner.core.ui.components.ErrorRetryState
import com.se114.recipeandmealplanner.core.ui.components.LoadingState
import com.se114.recipeandmealplanner.core.ui.state.UiState
import java.time.LocalDate

private val PORTIONS = listOf(0.5, 1.0, 1.5, 2.0, 3.0, 4.0)

/** Màn hình Kế hoạch bữa ăn: lịch 7 ngày, mỗi ngày ba bữa, và nút gom nguyên liệu cả tuần. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealPlanScreen(
    viewModel: MealPlanViewModel,
    onRecipeClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val picker by viewModel.picker.collectAsStateWithLifecycle()
    val draft by viewModel.shoppingDraft.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val week = (uiState as? UiState.Success)?.data

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        viewModel.onMessageShown()
    }
    LaunchedEffect(viewModel) {
        viewModel.mealRemoved.collect { meal ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Đã bỏ \"${meal.recipe.displayName}\" khỏi kế hoạch.",
                actionLabel = "Hoàn tác",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.restoreMeal(meal)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = "Kế hoạch bữa ăn") },
                actions = {
                    if (week?.isCurrent == false) {
                        TextButton(onClick = viewModel::goToCurrentWeek) { Text("Tuần này") }
                    }
                }
            )
        },
        bottomBar = {
            if (week != null && week.mealCount > 0) {
                Button(
                    onClick = viewModel::prepareShopping,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("plan_shopping_button")
                ) {
                    Icon(Icons.Outlined.ShoppingCart, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Tạo danh sách đi chợ (${week.mealCount} món)")
                }
            }
        }
    ) { innerPadding ->
        when (val state = uiState) {
            is UiState.Loading -> LoadingState(modifier = Modifier.padding(innerPadding))
            is UiState.Empty -> EmptyState(
                title = "Chưa có kế hoạch",
                subtitle = state.message,
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Error -> ErrorRetryState(
                message = state.message,
                onRetry = viewModel::retry,
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Success -> Column(Modifier.padding(innerPadding)) {
                WeekBar(
                    week = state.data,
                    onPrevious = viewModel::previousWeek,
                    onNext = viewModel::nextWeek
                )
                WeekList(
                    week = state.data,
                    onAdd = viewModel::openPicker,
                    onOpen = { onRecipeClick(it.recipe.idMeal) },
                    onPortion = viewModel::setPortion,
                    onRemove = viewModel::removeMeal
                )
            }
        }
    }

    picker?.let { current ->
        DishPickerSheet(
            picker = current,
            onQueryChange = viewModel::onPickerQueryChange,
            onRetry = viewModel::retryPicker,
            onPick = viewModel::pickDish,
            onDismiss = viewModel::closePicker
        )
    }
    draft?.let { current ->
        ShoppingDraftSheet(
            draft = current,
            onToggle = viewModel::toggleShoppingLine,
            onConfirm = viewModel::confirmShopping,
            onDismiss = viewModel::closeShoppingDraft
        )
    }
}

@Composable
private fun WeekBar(week: PlanWeek, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.testTag("plan_previous_week")) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Tuần trước")
        }
        Text(
            text = (if (week.isCurrent) "Tuần này · " else "Tuần ") + weekRange(week.start),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .testTag("plan_week_label")
        )
        IconButton(onClick = onNext, modifier = Modifier.testTag("plan_next_week")) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Tuần sau")
        }
    }
}

@Composable
private fun WeekList(
    week: PlanWeek,
    onAdd: (LocalDate, MealSlot) -> Unit,
    onOpen: (PlannedMeal) -> Unit,
    onPortion: (PlannedMeal, Double) -> Unit,
    onRemove: (PlannedMeal) -> Unit
) {
    val listState = rememberLazyListState()
    // Mở tuần nào thì cuộn tới hôm nay (hoặc đầu tuần); thêm bớt món thì giữ nguyên chỗ đang xem.
    var scrolledWeek by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(week.start) {
        if (scrolledWeek != week.start.toEpochDay()) {
            listState.scrollToItem(week.days.indexOfFirst { it.isToday }.coerceAtLeast(0))
            scrolledWeek = week.start.toEpochDay()
        }
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("plan_week_list")
    ) {
        items(items = week.days, key = { it.date.toEpochDay() }) { day ->
            DayCard(day, onAdd, onOpen, onPortion, onRemove)
        }
    }
}

@Composable
private fun DayCard(
    day: PlanDay,
    onAdd: (LocalDate, MealSlot) -> Unit,
    onOpen: (PlannedMeal) -> Unit,
    onPortion: (PlannedMeal, Double) -> Unit,
    onRemove: (PlannedMeal) -> Unit
) {
    Card(
        colors = if (day.isToday) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        } else {
            CardDefaults.cardColors()
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plan_day_${day.date}")
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 8.dp)) {
            Text(
                text = "${day.date.weekdayName()}, ${day.date.dayMonth()}" +
                    if (day.isToday) " · Hôm nay" else "",
                style = MaterialTheme.typography.titleMedium
            )
            MealSlot.entries.forEach { slot ->
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = slot.label,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .width(48.dp)
                            .padding(top = 14.dp)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 4.dp)
                    ) {
                        day.mealsAt(slot).forEach { meal ->
                            MealRow(
                                meal = meal,
                                onOpen = { onOpen(meal) },
                                onPortion = { onPortion(meal, it) },
                                onRemove = { onRemove(meal) }
                            )
                        }
                    }
                    IconButton(
                        onClick = { onAdd(day.date, slot) },
                        modifier = Modifier.testTag("plan_add_${day.date}_${slot.name}")
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = "Thêm món bữa ${slot.label.lowercase()} ${day.date.weekdayName()}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MealRow(
    meal: PlannedMeal,
    onOpen: () -> Unit,
    onPortion: (Double) -> Unit,
    onRemove: () -> Unit
) {
    var showPortions by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("plan_meal_${meal.id}")
    ) {
        DishImage(meal.recipe, size = 40.dp)
        Text(
            text = meal.recipe.displayName,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp)
        )
        Box {
            TextButton(
                onClick = { showPortions = true },
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.testTag("plan_portion_${meal.id}")
            ) {
                Text("×${formatQuantity(meal.portion)}")
            }
            DropdownMenu(expanded = showPortions, onDismissRequest = { showPortions = false }) {
                Text(
                    text = "Nấu gấp mấy lần công thức?",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
                PORTIONS.forEach { portion ->
                    DropdownMenuItem(
                        text = { Text("×${formatQuantity(portion)}") },
                        onClick = {
                            showPortions = false
                            onPortion(portion)
                        }
                    )
                }
            }
        }
        IconButton(onClick = onRemove, modifier = Modifier.testTag("plan_remove_${meal.id}")) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Bỏ ${meal.recipe.displayName}",
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun DishImage(recipe: Recipe, size: Dp) {
    val placeholder = rememberVectorPainter(Icons.Outlined.Restaurant)
    AsyncImage(
        model = recipe.thumbnailUrl.ifBlank { null },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        placeholder = placeholder,
        error = placeholder,
        fallback = placeholder,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
}
