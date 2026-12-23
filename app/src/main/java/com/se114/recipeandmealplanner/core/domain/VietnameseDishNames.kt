package com.se114.recipeandmealplanner.core.domain

import com.se114.recipeandmealplanner.core.model.Recipe
import java.text.Normalizer
import java.util.Locale

/**
 * Tên tiếng Việt cho các món Việt Nam của TheMealDB, theo idMeal.
 *
 * Nhóm đặt tên theo nguyên liệu và cách nấu thật của công thức, vì dịch máy không ra tên món quen
 * thuộc. Món không có trong bảng (món nước khác, hoặc bị xếp nhầm nước) giữ nguyên tên gốc.
 */
object VietnameseDishNames {

    /** Tên nước theo TheMealDB của các món trong bảng. */
    const val COUNTRY = "Vietnam"

    private const val MIN_QUERY_LENGTH = 2

    private val NAMES = mapOf(
        "52828" to "Bún thịt nướng",
        "52997" to "Cơm bò kiểu bánh mì với cà rốt, dưa chuột ngâm",
        "53227" to "Bánh tráng nhân thịt heo chiên giòn",
        "53228" to "Cá hồi vân kho gừng ớt",
        "53229" to "Gỏi bún bò áp chảo",
        "53230" to "Bông cải tím chiên tempura chấm nước mắm",
        "53231" to "Bắp cừu hầm khoai lang",
        "53232" to "Gỏi gà trộn bún",
        "53233" to "Mực chiên muối tiêu",
        "53234" to "Bún nước cá hồi",
        "53235" to "Thịt heo rim",
        "53236" to "Lẩu chay bí và đậu que",
        "53237" to "Gỏi thịt heo",
        "53238" to "Phở bò",
        "53239" to "Gỏi bún tôm sốt đậu phộng",
        "53240" to "Đậu hũ xào rau xanh, hạt điều",
        "53241" to "Gỏi cuốn gà và rau củ",
        "53242" to "Bánh bao thịt nướng",
        "53243" to "Gỏi cuốn tôm và rau củ",
        "53244" to "Gỏi bún tôm hành phi",
        "53245" to "Bún trộn cá hồi xông khói",
        "53246" to "Gỏi cà rốt, bắp cải, hành tây",
        "53247" to "Cá chẽm áp chảo gừng, ớt, hành lá",
        "53248" to "Bún cá hồi nướng gói giấy",
        "53249" to "Bánh mì gà tây",
        "53250" to "Bánh mì chay"
    )

    fun nameOf(idMeal: String): String? = NAMES[idMeal]

    /**
     * idMeal của các món có tên khớp [query], tính từ đầu một từ. Gõ có dấu thì so đúng dấu
     * ("phở" không khớp "phộng"); gõ không dấu thì bỏ qua dấu.
     */
    fun search(query: String): Set<String> {
        val typed = query.trim().lowercase(Locale.ROOT)
        if (typed.length < MIN_QUERY_LENGTH) return emptySet()
        val ignoreAccents = typed.withoutAccents() == typed
        val key = " " + typed.composed()
        return NAMES.filterValues { name ->
            val text = if (ignoreAccents) name.withoutAccents() else name.lowercase(Locale.ROOT)
            " $text".composed().contains(key)
        }.keys
    }

    /** Bàn phím có thể gõ dấu rời (NFD) hoặc dấu liền (NFC); đưa về cùng một dạng để so sánh. */
    private fun String.composed(): String = Normalizer.normalize(this, Normalizer.Form.NFC)
}

/** Tên để hiển thị: tên tiếng Việt nếu là món Việt Nam có trong bảng, còn lại là tên gốc. */
val Recipe.displayName: String
    get() = VietnameseDishNames.nameOf(idMeal) ?: name
