package com.se114.recipeandmealplanner.core.domain

import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.feature.favorites.filterFavorites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VietnameseDishNamesTest {

    private fun dish(id: String, name: String) = Recipe(id, name, "", "Vietnam", "", "", emptyList())

    @Test
    fun displayName_usesVietnameseName_forVietnameseDishes() {
        assertEquals("Phở bò", dish("53238", "Beef pho").displayName)
        assertEquals(
            "Bún thịt nướng",
            dish("52828", "Vietnamese Grilled Pork (bun-thit-nuong)").displayName
        )
    }

    @Test
    fun displayName_keepsOriginal_forOtherDishes() {
        assertEquals("Sushi", dish("53065", "Sushi").displayName)
        // Món Thổ Nhĩ Kỳ bị TheMealDB xếp nhầm vào Việt Nam.
        assertEquals("Turkish lahmacun", dish("53251", "Turkish lahmacun").displayName)
    }

    @Test
    fun search_ignoresAccentsAndCase_andMatchesFromTheStartOfWords() {
        assertEquals(setOf("53238"), VietnameseDishNames.search("PHO BO"))
        assertEquals(setOf("53238"), VietnameseDishNames.search("phở"))
        assertTrue("53249" in VietnameseDishNames.search("bánh mì"))
        assertEquals(emptySet<String>(), VietnameseDishNames.search("ở"))
        assertEquals(emptySet<String>(), VietnameseDishNames.search("chicken"))
        assertEquals(emptySet<String>(), VietnameseDishNames.search("  "))
    }

    @Test
    fun favorites_canBeFoundByVietnameseName() {
        val favorites = listOf(dish("53238", "Beef pho"), dish("53065", "Sushi"))
        assertEquals(listOf("53238"), filterFavorites(favorites, "pho bo").map { it.idMeal })
        assertEquals(listOf("53238"), filterFavorites(favorites, "beef").map { it.idMeal })
    }
}
