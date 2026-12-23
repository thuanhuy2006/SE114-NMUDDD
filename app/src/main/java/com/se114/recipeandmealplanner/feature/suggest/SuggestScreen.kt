package com.se114.recipeandmealplanner.feature.suggest

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.se114.recipeandmealplanner.core.ai.MealSuggestion
import com.se114.recipeandmealplanner.core.ai.SuggestionErrorType
import com.se114.recipeandmealplanner.core.domain.displayName
import com.se114.recipeandmealplanner.core.ui.components.EmptyState
import com.se114.recipeandmealplanner.core.ui.state.UiState

/**
 * Màn hình Gợi ý món bằng AI (Hồ Huy Thuận): nhập mong muốn, chọn dùng thêm Món yêu thích /
 * Danh sách đi chợ, rồi nhận danh sách món từ Gemini kèm công thức tham khảo trên TheMealDB.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuggestScreen(
    viewModel: SuggestViewModel,
    onRecipeClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val preference by viewModel.preference.collectAsStateWithLifecycle()
    val useFavorites by viewModel.useFavorites.collectAsStateWithLifecycle()
    val useShoppingList by viewModel.useShoppingList.collectAsStateWithLifecycle()
    val context by viewModel.context.collectAsStateWithLifecycle()
    val canSuggest by viewModel.canSuggest.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val addedToShopping by viewModel.addedToShopping.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val cooldownSeconds by viewModel.cooldownSeconds.collectAsStateWithLifecycle()
    val modelUsed by viewModel.modelUsed.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(text)
        viewModel.onMessageShown()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(title = { Text(text = "Gợi ý món bằng AI") })
        }
    ) { innerPadding ->
        val isLoading = uiState is UiState.Loading
        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .testTag("suggest_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "input") {
                SuggestionInput(
                    preference = preference,
                    onPreferenceChange = viewModel::onPreferenceChange,
                    useFavorites = useFavorites,
                    onUseFavoritesChange = viewModel::onUseFavoritesChange,
                    useShoppingList = useShoppingList,
                    onUseShoppingListChange = viewModel::onUseShoppingListChange,
                    context = context,
                    canSuggest = canSuggest && !isLoading,
                    cooldownSeconds = cooldownSeconds,
                    onSuggestClick = {
                        focusManager.clearFocus()
                        viewModel.suggest()
                    }
                )
            }

            when (val state = uiState) {
                null -> item(key = "intro") { SuggestionIntro() }
                is UiState.Loading -> item(key = "loading") { SuggestionLoading() }
                is UiState.Empty -> item(key = "empty") {
                    EmptyState(
                        title = "Chưa có gợi ý",
                        subtitle = state.message
                    )
                }
                is UiState.Error -> item(key = "error") {
                    SuggestionErrorCard(
                        error = error ?: SuggestionError(SuggestionErrorType.UNKNOWN, state.message),
                        cooldownSeconds = cooldownSeconds,
                        onRetry = viewModel::retry
                    )
                }
                is UiState.Success -> {
                    items(
                        items = state.data,
                        key = { "suggestion_${it.dishName}" }
                    ) { suggestion ->
                        SuggestionCard(
                            suggestion = suggestion,
                            isAddedToShopping = suggestion.dishName in addedToShopping,
                            onRecipeClick = onRecipeClick,
                            onAddMissingClick = {
                                viewModel.addMissingIngredientsToShoppingList(suggestion)
                            }
                        )
                    }
                    modelUsed?.let { model ->
                        item(key = "model_used") { ModelUsedNote(model) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionInput(
    preference: String,
    onPreferenceChange: (String) -> Unit,
    useFavorites: Boolean,
    onUseFavoritesChange: (Boolean) -> Unit,
    useShoppingList: Boolean,
    onUseShoppingListChange: (Boolean) -> Unit,
    context: SuggestionContext,
    canSuggest: Boolean,
    cooldownSeconds: Int,
    onSuggestClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = preference,
            onValueChange = onPreferenceChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("suggest_preference_field"),
            label = { Text("Bạn muốn ăn gì?") },
            placeholder = { Text("Ví dụ: món nhẹ, nhiều rau, nấu dưới 30 phút") },
            minLines = 2,
            maxLines = 4
        )
        Text(
            text = "Dùng thêm dữ liệu của bạn:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = useFavorites,
                onClick = { onUseFavoritesChange(!useFavorites) },
                label = { Text("Món yêu thích (${context.favoriteCount})") },
                leadingIcon = if (useFavorites) {
                    { Icon(Icons.Outlined.Check, contentDescription = null) }
                } else {
                    null
                },
                modifier = Modifier.testTag("suggest_use_favorites")
            )
            FilterChip(
                selected = useShoppingList,
                onClick = { onUseShoppingListChange(!useShoppingList) },
                label = { Text("Đi chợ (${context.shoppingItemCount})") },
                leadingIcon = if (useShoppingList) {
                    { Icon(Icons.Outlined.Check, contentDescription = null) }
                } else {
                    null
                },
                modifier = Modifier.testTag("suggest_use_shopping")
            )
        }
        Button(
            onClick = onSuggestClick,
            enabled = canSuggest,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("suggest_button")
        ) {
            if (cooldownSeconds > 0) {
                Icon(Icons.Outlined.Timer, contentDescription = null)
                Text(
                    text = "Thử lại sau $cooldownSeconds giây",
                    modifier = Modifier.padding(start = 8.dp)
                )
            } else {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                Text(text = "Gợi ý món", modifier = Modifier.padding(start = 8.dp))
            }
        }
        Text(
            text = "Mong muốn và dữ liệu bạn chọn sẽ được gửi tới Gemini (Google) để tạo gợi ý.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SuggestionIntro() {
    Text(
        text = "Nhập món bạn đang thèm hoặc để AI tự gợi ý dựa trên món yêu thích và " +
            "nguyên liệu trong danh sách đi chợ.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
            .testTag("suggest_intro")
    )
}

@Composable
private fun ModelUsedNote(model: String) {
    Text(
        text = "Gợi ý bởi model $model",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("suggest_model_used")
    )
}

/** Biểu tượng, tiêu đề và gợi ý cách xử lý cho từng loại lỗi. */
private data class ErrorPresentation(
    val icon: ImageVector,
    val title: String,
    val hint: String?,
    val canRetry: Boolean
)

private fun SuggestionErrorType.presentation(): ErrorPresentation = when (this) {
    SuggestionErrorType.RATE_LIMITED -> ErrorPresentation(
        icon = Icons.Outlined.HourglassEmpty,
        title = "Đã vượt giới hạn lượt gọi",
        hint = "Gói miễn phí của Gemini giới hạn số lần gọi mỗi phút. " +
            "Nút gợi ý sẽ mở lại khi hết thời gian chờ.",
        canRetry = true
    )
    SuggestionErrorType.DAILY_QUOTA -> ErrorPresentation(
        icon = Icons.Outlined.EventBusy,
        title = "Đã hết lượt gọi miễn phí hôm nay",
        hint = "Bạn có thể xem hạn mức còn lại trong Google AI Studio.",
        canRetry = true
    )
    SuggestionErrorType.CONFIG -> ErrorPresentation(
        icon = Icons.Outlined.Key,
        title = "Chưa cấu hình đúng Gemini",
        hint = "Sửa file local.properties, bấm Sync Project rồi chạy lại app.",
        canRetry = false
    )
    SuggestionErrorType.OFFLINE -> ErrorPresentation(
        icon = Icons.Outlined.WifiOff,
        title = "Không có kết nối mạng",
        hint = null,
        canRetry = true
    )
    SuggestionErrorType.TIMEOUT -> ErrorPresentation(
        icon = Icons.Outlined.Timer,
        title = "Gemini phản hồi quá lâu",
        hint = null,
        canRetry = true
    )
    SuggestionErrorType.SERVER -> ErrorPresentation(
        icon = Icons.Outlined.CloudOff,
        title = "Máy chủ Gemini đang bận",
        hint = null,
        canRetry = true
    )
    SuggestionErrorType.CONTENT -> ErrorPresentation(
        icon = Icons.Outlined.Info,
        title = "Chưa có gợi ý phù hợp",
        hint = null,
        canRetry = true
    )
    SuggestionErrorType.UNKNOWN -> ErrorPresentation(
        icon = Icons.Outlined.ErrorOutline,
        title = "Không lấy được gợi ý",
        hint = null,
        canRetry = true
    )
}

@Composable
private fun SuggestionErrorCard(
    error: SuggestionError,
    cooldownSeconds: Int,
    onRetry: () -> Unit
) {
    val presentation = error.type.presentation()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("suggest_error_card"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = presentation.icon, contentDescription = null)
                Text(
                    text = presentation.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("suggest_error_title")
                )
            }
            Text(text = error.message, style = MaterialTheme.typography.bodyMedium)
            if (presentation.hint != null) {
                Text(text = presentation.hint, style = MaterialTheme.typography.bodySmall)
            }
            if (presentation.canRetry) {
                OutlinedButton(
                    onClick = onRetry,
                    enabled = cooldownSeconds == 0,
                    modifier = Modifier.testTag("suggest_retry_button")
                ) {
                    Text(
                        text = if (cooldownSeconds > 0) {
                            "Thử lại sau $cooldownSeconds giây"
                        } else {
                            "Thử lại"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionLoading() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
            .testTag("loading_state"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
        Text(
            text = "AI đang chọn món cho bạn...",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun SuggestionCard(
    suggestion: MealSuggestion,
    isAddedToShopping: Boolean,
    onRecipeClick: (String) -> Unit,
    onAddMissingClick: () -> Unit
) {
    val recipe = suggestion.recipe
    val placeholder = rememberVectorPainter(Icons.Outlined.Restaurant)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("suggestion_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (recipe != null) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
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
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = suggestion.dishName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = listOfNotNull(
                        suggestion.englishName.takeIf { it.isNotBlank() },
                        suggestion.cookingMinutes?.let { "khoảng $it phút" }
                    ).joinToString(" • ")
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (suggestion.reason.isNotBlank()) {
                Text(text = suggestion.reason, style = MaterialTheme.typography.bodyMedium)
            }
            if (suggestion.availableIngredients.isNotEmpty()) {
                Text(
                    text = "Đã có: ${suggestion.availableIngredients.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (suggestion.missingIngredients.isNotEmpty()) {
                Text(
                    text = "Cần mua: ${suggestion.missingIngredients.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (recipe != null) {
                Text(
                    text = "Công thức tham khảo trên TheMealDB: ${recipe.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (recipe != null) {
                    OutlinedButton(
                        onClick = { onRecipeClick(recipe.idMeal) },
                        modifier = Modifier.testTag("suggestion_open_recipe_${recipe.idMeal}")
                    ) {
                        Text("Xem công thức")
                    }
                }
                if (suggestion.missingIngredients.isNotEmpty()) {
                    TextButton(
                        onClick = onAddMissingClick,
                        enabled = !isAddedToShopping,
                        modifier = Modifier.testTag("suggestion_add_missing")
                    ) {
                        Icon(
                            imageVector = if (isAddedToShopping) Icons.Outlined.Check else Icons.Outlined.AddShoppingCart,
                            contentDescription = null
                        )
                        Text(
                            text = if (isAddedToShopping) "Đã thêm" else "Thêm vào đi chợ",
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
