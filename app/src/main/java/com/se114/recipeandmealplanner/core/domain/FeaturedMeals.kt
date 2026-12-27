package com.se114.recipeandmealplanner.core.domain

import com.se114.recipeandmealplanner.core.model.Recipe

/**
 * Món tiêu biểu do nhóm chọn sẵn cho một số nước, theo idMeal của TheMealDB.
 * TheMealDB không có số liệu món phổ biến, nên đây là lựa chọn của nhóm chứ không phải xếp hạng.
 */
object FeaturedMeals {

    private val IDS_BY_COUNTRY = mapOf(
        // Phở bò, bún thịt nướng, thịt kho, bánh mì bò, cá kho, gỏi gà, mực rang muối, bánh tráng cuốn, lẩu chay
        "Vietnam" to listOf(
            "53238", "52828", "53235", "52997", "53228", "53232", "53233", "53227", "53236"
        ),
        // Pad Thai, tom yum, tom kha gai, cà ri xanh, massaman, pad see ew
        "Thailand" to listOf("53191", "53196", "53207", "52814", "52827", "52774"),
        // Sushi, tonkatsu, katsudon, karaage, yaki udon
        "Japan" to listOf("53065", "53032", "53034", "52831", "52871"),
        // Đậu hũ Ma Po, gà Kung Pao, hoành thánh, sườn chua ngọt, cháo gà, trứng xào cà chua
        "China" to listOf("52947", "52945", "52948", "52949", "52956", "53372"),
        // Amok, bò lúc lắc, nom banh chok
        "Cambodia" to listOf("53495", "53421", "53497"),
        // Tandoori, biryani, rogan josh, matar paneer, dal
        "India" to listOf("52806", "52805", "52808", "52865", "52785"),
        // Carbonara, lasagne, pizza Margherita, osso buco, ribollita
        "Italy" to listOf("52982", "52844", "53014", "52810", "52811"),
        // Bò hầm rượu vang, ratatouille, súp hành, coq au vin, tarte tatin
        "France" to listOf("52904", "52908", "52903", "52832", "52909")
    )

    /** Đưa món tiêu biểu lên đầu; các món còn lại giữ nguyên thứ tự. */
    fun featuredFirst(countryApiName: String, recipes: List<Recipe>): List<Recipe> {
        val ids = IDS_BY_COUNTRY[countryApiName] ?: return recipes
        return recipes.sortedBy { recipe ->
            ids.indexOf(recipe.idMeal).takeIf { it >= 0 } ?: ids.size
        }
    }
}
