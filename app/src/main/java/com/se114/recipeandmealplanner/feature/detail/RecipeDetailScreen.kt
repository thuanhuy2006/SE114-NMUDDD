package com.se114.recipeandmealplanner.feature.detail

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.se114.recipeandmealplanner.core.domain.CountryCatalog
import com.se114.recipeandmealplanner.core.domain.displayName
import com.se114.recipeandmealplanner.core.domain.instructionSteps
import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.ui.components.EmptyState
import com.se114.recipeandmealplanner.core.ui.components.ErrorRetryState
import com.se114.recipeandmealplanner.core.ui.components.LoadingState
import com.se114.recipeandmealplanner.core.ui.state.UiState
import com.se114.recipeandmealplanner.feature.plan.AddToPlanSheet
import java.time.LocalDate

/**
 * Màn hình Chi tiết công thức (Dương Nguyễn Phú Quý):
 * ảnh món (Coil), nguyên liệu có thể chọn để đi chợ, các bước nấu và nút mở video YouTube.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeDetailScreen(
    viewModel: RecipeDetailViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val selected by viewModel.selectedIngredients.collectAsStateWithLifecycle()
    val message by viewModel.addedToShoppingMessage.collectAsStateWithLifecycle()
    val translation by viewModel.translation.collectAsStateWithLifecycle()
    val showOriginal by viewModel.showOriginal.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPlanSheet by rememberSaveable { mutableStateOf(false) }

    if (showPlanSheet) {
        AddToPlanSheet(
            today = LocalDate.now(),
            onConfirm = { date, slot ->
                showPlanSheet = false
                viewModel.addToPlan(date, slot)
            },
            onDismiss = { showPlanSheet = false }
        )
    }

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        viewModel.clearMessage()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = (uiState as? UiState.Success)?.data?.displayName ?: "Chi tiết công thức",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showPlanSheet = true },
                        enabled = uiState is UiState.Success,
                        modifier = Modifier.testTag("detail_plan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = "Thêm vào kế hoạch"
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleFavorite() },
                        enabled = uiState is UiState.Success,
                        modifier = Modifier.testTag("detail_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Outlined.FavoriteBorder
                            },
                            contentDescription = if (isFavorite) "Bỏ yêu thích" else "Lưu yêu thích",
                            tint = if (isFavorite) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        when (val state = uiState) {
            is UiState.Loading -> LoadingState(
                message = "Đang tải công thức...",
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Empty -> EmptyState(
                title = "Không có dữ liệu",
                subtitle = state.message,
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Error -> ErrorRetryState(
                message = state.message,
                onRetry = { viewModel.loadDetail() },
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Success -> RecipeDetailContent(
                original = state.data,
                translation = translation,
                showOriginal = showOriginal,
                onToggleOriginal = viewModel::toggleOriginal,
                onRetryTranslation = viewModel::retryTranslation,
                selectedIngredients = selected,
                onToggleIngredient = viewModel::toggleIngredient,
                onToggleSelectAll = viewModel::toggleSelectAllIngredients,
                onAddIngredients = viewModel::addSelectedIngredientsToShoppingList,
                onVideoUnavailable = viewModel::onVideoUnavailable,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
private fun RecipeDetailContent(
    original: Recipe,
    translation: TranslationState,
    showOriginal: Boolean,
    onToggleOriginal: () -> Unit,
    onRetryTranslation: () -> Unit,
    selectedIngredients: Set<Int>,
    onToggleIngredient: (Int) -> Unit,
    onToggleSelectAll: () -> Unit,
    onAddIngredients: () -> Unit,
    onVideoUnavailable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vietnamese = (translation as? TranslationState.Ready)?.translation?.takeUnless { showOriginal }
    val recipe = vietnamese?.recipe ?: original
    // Món Việt Nam: tên Việt làm tiêu đề, tên gốc bên dưới. Món nước khác thì ngược lại.
    val title = if (showOriginal) original.name else original.displayName
    val subtitle = if (title != original.name) original.name else vietnamese?.nameMeaning.orEmpty()
    val steps = remember(recipe.instructions) { splitInstructions(recipe.instructions) }
    val allSelected = recipe.ingredients.isNotEmpty() &&
        selectedIngredients.size == recipe.ingredients.size

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("recipe_detail_content"),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "header") {
            RecipeHeaderImage(recipe = recipe)
        }

        item(key = "title") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.headlineSmall)
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("detail_name_meaning")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (recipe.category.isNotBlank()) {
                        AssistChip(onClick = {}, label = { Text(recipe.category) })
                    }
                    if (recipe.area.isNotBlank()) {
                        AssistChip(onClick = {}, label = {
                            Text(CountryCatalog.fromApiName(recipe.area).displayName)
                        })
                    }
                }
                TranslationBar(
                    state = translation,
                    showOriginal = showOriginal,
                    onToggleOriginal = onToggleOriginal,
                    onRetry = onRetryTranslation
                )
                if (!recipe.youtubeUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(recipe.youtubeUrl))
                            try {
                                context.startActivity(intent)
                            } catch (e: ActivityNotFoundException) {
                                onVideoUnavailable()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_video_button")
                    ) {
                        Icon(Icons.Filled.PlayCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(text = "Xem video hướng dẫn")
                    }
                }
            }
        }

        item(key = "ingredients_header") {
            SectionHeader(
                title = "Nguyên liệu (${recipe.ingredients.size})",
                action = if (recipe.ingredients.isEmpty()) null else {
                    {
                        TextButton(
                            onClick = onToggleSelectAll,
                            modifier = Modifier.testTag("detail_select_all_button")
                        ) {
                            Text(if (allSelected) "Bỏ chọn tất cả" else "Chọn tất cả")
                        }
                    }
                }
            )
        }

        if (recipe.ingredients.isEmpty()) {
            item(key = "ingredients_empty") {
                Text(
                    text = "Công thức chưa có thông tin nguyên liệu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            itemsIndexed(
                items = recipe.ingredients,
                key = { index, _ -> "ingredient_$index" }
            ) { index, ingredient ->
                IngredientRow(
                    ingredient = ingredient,
                    checked = index in selectedIngredients,
                    onToggle = { onToggleIngredient(index) },
                    modifier = Modifier.testTag("detail_ingredient_$index")
                )
            }

            item(key = "add_to_shopping") {
                Button(
                    onClick = onAddIngredients,
                    enabled = selectedIngredients.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("detail_add_to_shopping_button")
                ) {
                    Icon(Icons.Outlined.AddShoppingCart, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(text = "Thêm ${selectedIngredients.size} nguyên liệu vào đi chợ")
                }
            }
        }

        item(key = "steps_header") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader(title = "Cách chế biến")
        }

        if (steps.isEmpty()) {
            item(key = "steps_empty") {
                Text(
                    text = "Công thức chưa có hướng dẫn chế biến.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            itemsIndexed(items = steps, key = { index, _ -> "step_$index" }) { index, step ->
                StepRow(number = index + 1, text = step)
            }
        }
    }
}

@Composable
private fun RecipeHeaderImage(recipe: Recipe) {
    val placeholder = rememberVectorPainter(Icons.Outlined.Restaurant)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (recipe.thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = recipe.thumbnailUrl,
                contentDescription = "Ảnh món ${recipe.displayName}",
                contentScale = ContentScale.Crop,
                placeholder = placeholder,
                error = placeholder,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("detail_image")
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Restaurant,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(64.dp)
                    .align(Alignment.Center)
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        action?.invoke()
    }
}

@Composable
private fun IngredientRow(
    ingredient: IngredientMeasure,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(8.dp))
        Text(
            text = ingredient.name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        if (ingredient.measure.isNotBlank()) {
            Text(
                text = ingredient.measure,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp)
            )
        }
    }
}

@Composable
private fun StepRow(number: Int, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
    }
    Spacer(Modifier.height(2.dp))
}

internal fun splitInstructions(instructions: String): List<String> = instructionSteps(instructions)
