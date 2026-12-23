package com.se114.recipeandmealplanner.core.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Định lượng của công thức đã tách thành số lượng + đơn vị để đưa vào Danh sách đi chợ. */
data class ParsedMeasure(
    val quantity: Double,
    val unit: String = "",
    val note: String = ""
)

private val UNICODE_FRACTIONS = mapOf(
    '½' to "1/2", '⅓' to "1/3", '⅔' to "2/3", '¼' to "1/4", '¾' to "3/4",
    '⅕' to "1/5", '⅖' to "2/5", '⅗' to "3/5", '⅘' to "4/5", '⅙' to "1/6",
    '⅚' to "5/6", '⅛' to "1/8", '⅜' to "3/8", '⅝' to "5/8", '⅞' to "7/8"
)

/** "1 1/2" hoặc "1/2". */
private val FRACTION = Regex("""^(?:(\d+)\s+)?(\d+)\s*/\s*(\d+)""")

/** "1,000": dấu phẩy theo sau bởi đúng 3 chữ số là dấu ngăn hàng nghìn. */
private val THOUSANDS = Regex("""^\d{1,3}(?:,\d{3})+(?!\d)""")

/** "2", "1.5" hoặc "1,5". */
private val NUMBER = Regex("""^\d+(?:[.,]\d+)?""")

/**
 * Tách chuỗi định lượng của TheMealDB: "3/4 cup" -> 0.75 + "cup", "100g" -> 100 + "g", "2" -> 2.
 *
 * Định lượng không quy ra được một con số ("To taste", "1-2 tbsp") được giữ nguyên trong ghi chú
 * với số lượng mặc định là 1, để người dùng vẫn đọc được và không bị hiểu sai.
 */
fun parseMeasure(measure: String): ParsedMeasure {
    val original = measure.trim()
    if (original.isEmpty()) return ParsedMeasure(quantity = 1.0)

    val normalized = buildString {
        original.forEach { char ->
            val fraction = UNICODE_FRACTIONS[char]
            if (fraction != null) append(' ').append(fraction) else append(if (char == '⁄') '/' else char)
        }
    }.trim()

    val (quantity, length) = leadingNumber(normalized) ?: return ParsedMeasure(1.0, note = original)
    val unit = normalized.substring(length).trim()
    // "1-2 tbsp" (khoảng) hay "1-inch piece": tách ra sẽ sai nghĩa nên giữ nguyên cả cụm.
    val isRangeOrCompound = unit.firstOrNull() in setOf('-', '–', '—')
    if (quantity <= 0.0 || isRangeOrCompound) return ParsedMeasure(1.0, note = original)
    return ParsedMeasure(quantity = quantity, unit = unit)
}

/** Số đứng đầu chuỗi và độ dài phần đã đọc; null nếu không có số hợp lệ. */
private fun leadingNumber(text: String): Pair<Double, Int>? {
    FRACTION.find(text)?.let { match ->
        val (whole, numerator, denominator) = match.destructured
        val divisor = denominator.toDouble()
        if (divisor == 0.0) return null
        val value = (whole.toDoubleOrNull() ?: 0.0) + numerator.toDouble() / divisor
        return value to match.value.length
    }
    THOUSANDS.find(text)?.let { return it.value.replace(",", "").toDouble() to it.value.length }
    return NUMBER.find(text)?.let { it.value.replace(',', '.').toDouble() to it.value.length }
}

/** Hiển thị số lượng gọn: 2.0 -> "2", 0.3333 -> "0.33"; số quá nhỏ thì giữ nguyên thay vì về 0. */
fun formatQuantity(value: Double): String {
    val exact = BigDecimal.valueOf(value)
    val rounded = exact.setScale(2, RoundingMode.HALF_UP)
    val shown = if (rounded.signum() == 0) exact else rounded
    return shown.stripTrailingZeros().toPlainString()
}
