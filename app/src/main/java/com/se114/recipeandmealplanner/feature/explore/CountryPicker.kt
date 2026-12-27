package com.se114.recipeandmealplanner.feature.explore

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.se114.recipeandmealplanner.core.domain.CountryCatalog
import com.se114.recipeandmealplanner.core.model.Country

internal const val ALL_COUNTRIES_LABEL = "Tất cả quốc gia"

/** Nút cho biết đang xem món nước nào; bấm để đổi sang nước khác. */
@Composable
internal fun CountryChip(
    selected: Country?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.padding(horizontal = 16.dp)) {
        AssistChip(
            onClick = onClick,
            label = { Text(selected?.let { "Món ${it.displayName}" } ?: ALL_COUNTRIES_LABEL) },
            leadingIcon = { Icon(Icons.Outlined.Public, contentDescription = null) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = "Đổi quốc gia") },
            modifier = Modifier.testTag("explore_country_button")
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CountryPickerSheet(
    countries: List<Country>,
    selected: Country?,
    onSelect: (Country?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(countries, query) { CountryCatalog.search(countries, query) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.fillMaxHeight(0.85f)) {
            Text(
                text = "Chọn món theo quốc gia",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Tìm quốc gia...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("country_search_field")
            )
            LazyColumn(modifier = Modifier.testTag("country_list")) {
                if (query.isBlank()) {
                    item(key = "all") {
                        CountryRow(ALL_COUNTRIES_LABEL, selected == null) { onSelect(null) }
                    }
                }
                items(items = matches, key = { it.apiName }) { country ->
                    CountryRow(country.displayName, country.apiName == selected?.apiName) {
                        onSelect(country)
                    }
                }
                if (matches.isEmpty()) {
                    item(key = "none") {
                        Text(
                            text = if (countries.isEmpty()) {
                                "Chưa tải được danh sách quốc gia. Hãy kiểm tra mạng rồi mở lại."
                            } else {
                                "Không tìm thấy quốc gia này."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CountryRow(name: String, isSelected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(name) },
        trailingContent = if (isSelected) {
            { Icon(Icons.Filled.Check, contentDescription = "Đang chọn") }
        } else {
            null
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}
