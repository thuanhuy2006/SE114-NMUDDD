package com.se114.recipeandmealplanner.core.domain

data class ShoppingItemValidationResult(
    val nameError: String? = null,
    val quantityError: String? = null,
    val parsedQuantity: Double? = null
) {
    val isValid: Boolean
        get() = nameError == null && quantityError == null && parsedQuantity != null
}

/**
 * Bộ kiểm tra dữ liệu đầu vào thuần Kotlin cho biểu mẫu Thêm / Sửa mục đi chợ.
 * Đáp ứng yêu cầu MVP: không cho phép tên nguyên liệu rỗng và số lượng không hợp lệ.
 */
object ShoppingItemValidator {

    fun validate(nameInput: String, quantityInput: String): ShoppingItemValidationResult {
        val cleanName = nameInput.trim()
        val nameError = if (cleanName.isEmpty()) {
            "Tên nguyên liệu không được để trống"
        } else {
            null
        }

        val normalizedQuantity = quantityInput.trim().replace(',', '.')
        val parsed = normalizedQuantity.toDoubleOrNull()
        val quantityError = when {
            normalizedQuantity.isEmpty() -> "Số lượng không được để trống"
            parsed == null || parsed.isNaN() || parsed.isInfinite() -> "Số lượng phải là một số hợp lệ"
            parsed <= 0.0 -> "Số lượng phải lớn hơn 0"
            else -> null
        }

        return ShoppingItemValidationResult(
            nameError = nameError,
            quantityError = quantityError,
            parsedQuantity = if (quantityError == null) parsed else null
        )
    }
}
