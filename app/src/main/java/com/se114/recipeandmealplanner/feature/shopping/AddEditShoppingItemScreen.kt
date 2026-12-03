package com.se114.recipeandmealplanner.feature.shopping

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Màn hình Thêm / Sửa mục đi chợ – Giao diện khung có kiểm tra đầu vào.
 * PHỤ TRÁCH MỞ RỘNG: Lê Phi Trường.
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = formState.name,
                onValueChange = viewModel::onNameChange,
                label = { Text(text = "Tên nguyên liệu *") },
                isError = formState.nameError != null,
                supportingText = formState.nameError?.let { error -> { Text(text = error) } },
                singleLine = true,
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_edit_unit_field")
            )

            OutlinedTextField(
                value = formState.note,
                onValueChange = viewModel::onNoteChange,
                label = { Text(text = "Ghi chú") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_edit_note_field")
            )

            Button(
                onClick = { viewModel.saveItem(onSavedSuccess) },
                enabled = !formState.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_edit_save_button")
            ) {
                Text(text = if (formState.isEditMode) "Cập nhật" else "Lưu mục đi chợ")
            }
        }
    }
}
