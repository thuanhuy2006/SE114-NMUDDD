package com.se114.recipeandmealplanner.feature.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Cho biết đang dịch, ghi nguồn dịch (yêu cầu của Google) và nút đổi giữa bản dịch và bản gốc. */
@Composable
internal fun TranslationBar(
    state: TranslationState,
    showOriginal: Boolean,
    onToggleOriginal: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state is TranslationState.None) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("detail_translation_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state is TranslationState.Loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = Icons.Outlined.Translate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = when (state) {
                is TranslationState.Failed -> state.message
                is TranslationState.Ready ->
                    if (showOriginal) "Đang xem bản gốc" else "Dịch tự động bởi Google Translate"
                else -> "Đang dịch sang tiếng Việt..."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        when (state) {
            is TranslationState.Ready -> TextButton(
                onClick = onToggleOriginal,
                modifier = Modifier.testTag("detail_toggle_original")
            ) {
                Text(if (showOriginal) "Xem bản dịch" else "Xem bản gốc")
            }
            is TranslationState.Failed -> TextButton(onClick = onRetry) { Text("Dịch lại") }
            else -> Unit
        }
    }
}
