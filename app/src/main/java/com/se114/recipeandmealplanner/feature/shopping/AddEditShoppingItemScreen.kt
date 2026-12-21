package com.se114.recipeandmealplanner.feature.shopping

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.se114.recipeandmealplanner.core.ui.components.EmptyState
import com.se114.recipeandmealplanner.core.ui.components.LoadingState

/** Đơn vị hay dùng, bấm một chạm để điền vào ô "Đơn vị". */
private val QuickUnits = listOf("g", "kg", "ml", "l", "quả", "củ", "gói", "chai", "muỗng")

/**
 * Màn hình Thêm / Sửa mục đi chợ – biểu mẫu có kiểm tra đầu vào, gợi ý đơn vị, chống lưu trùng.
 * PHỤ TRÁCH: Lê Phi Trường.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditShoppingItemScreen(
    viewModel: AddEditShoppingItemViewModel,
    onBackClick: () -> Unit,
    onSavedSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formState by viewModel.formState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (formState.isEditMode) {
                            "Sửa mục đi chợ"
                        } else {
                            "Thêm mục đi chợ"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("add_edit_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            formState.isLoading -> LoadingState(modifier = Modifier.padding(innerPadding))

            formState.loadError != null -> EmptyState(
                title = "Không mở được mục này",
                subtitle = formState.loadError.orEmpty(),
                actionLabel = "Quay lại",
                onAction = onBackClick,
                modifier = Modifier.padding(innerPadding)
            )

            else -> ShoppingItemForm(
                formState = formState,
                viewModel = viewModel,
                onSavedSuccess = onSavedSuccess,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
private fun ShoppingItemForm(
    formState: AddEditShoppingFormState,
    viewModel: AddEditShoppingItemViewModel,
    onSavedSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!formState.recipeName.isNullOrBlank()) {
            Text(
                text = "Từ công thức: ${formState.recipeName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("add_edit_recipe_label")
            )
        }

        OutlinedTextField(
            value = formState.name,
            onValueChange = viewModel::onNameChange,
            label = { Text(text = "Tên nguyên liệu *") },
            isError = formState.nameError != null,
            supportingText = formState.nameError?.let { error -> { Text(text = error) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_edit_name_field")
        )

        OutlinedTextField(
            value = formState.quantity,
            onValueChange = viewModel::onQuantityChange,
            label = { Text(text = "Số lượng *") },
            isError = formState.quantityError != null,
            supportingText = formState.quantityError?.let { error -> { Text(text = error) } },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            ),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_edit_quantity_field")
        )

        OutlinedTextField(
            value = formState.unit,
            onValueChange = viewModel::onUnitChange,
            label = { Text(text = "Đơn vị (g, kg, quả, chai...)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_edit_unit_field")
        )

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_edit_unit_chips"),
            contentPadding = PaddingValues(horizontal = 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items = QuickUnits, key = { it }) { quickUnit ->
                FilterChip(
                    selected = formState.unit.trim().equals(quickUnit, ignoreCase = true),
                    onClick = { viewModel.onUnitChange(quickUnit) },
                    label = { Text(text = quickUnit) },
                    modifier = Modifier.testTag("add_edit_unit_chip_$quickUnit")
                )
            }
        }

        OutlinedTextField(
            value = formState.note,
            onValueChange = viewModel::onNoteChange,
            label = { Text(text = "Ghi chú") },
            maxLines = 3,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_edit_note_field")
        )

        if (formState.saveError != null) {
            Text(
                text = formState.saveError.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("add_edit_save_error")
            )
        }

        Button(
            onClick = {
                focusManager.clearFocus()
                viewModel.saveItem(onSavedSuccess)
            },
            enabled = !formState.isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_edit_save_button")
        ) {
            Text(
                text = when {
                    formState.isSaving -> "Đang lưu..."
                    formState.isEditMode -> "Cập nhật"
                    else -> "Lưu mục đi chợ"
                }
            )
        }
    }
}
