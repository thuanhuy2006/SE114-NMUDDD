package com.se114.recipeandmealplanner.core.network

import com.google.gson.Gson
import com.se114.recipeandmealplanner.core.network.dto.MealsResponse
import com.se114.recipeandmealplanner.core.network.dto.toRecipe
import com.se114.recipeandmealplanner.core.network.dto.toRecipes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MealDtoMapperTest {

    private val gson = Gson()

    @Test
    fun lookupJson_mapsAllFieldsAndSkipsBlankIngredients() {
        val json = """
            {"meals":[{
              "idMeal":"52772","strMeal":"Teriyaki Chicken Casserole","strCategory":"Chicken",
              "strArea":"Japanese","strInstructions":"Preheat oven.\r\nMix sauce.",
              "strMealThumb":"https://img/teriyaki.jpg","strYoutube":"https://www.youtube.com/watch?v=4aZr5hZXP_s",
              "strIngredient1":"soy sauce","strMeasure1":"3/4 cup",
              "strIngredient2":" water ","strMeasure2":"1/2 cup ",
              "strIngredient3":"","strMeasure3":"",
              "strIngredient4":null,"strMeasure4":null,
              "strIngredient5":"brown sugar","strMeasure5":" "
            }]}
        """.trimIndent()

        val response = gson.fromJson(json, MealsResponse::class.java)
        val recipe = response.meals!!.first().toRecipe()!!

        assertEquals("52772", recipe.idMeal)
        assertEquals("Teriyaki Chicken Casserole", recipe.name)
        assertEquals("Chicken", recipe.category)
        assertEquals("Japanese", recipe.area)
        assertEquals("Preheat oven.\nMix sauce.", recipe.instructions)
        assertEquals("https://www.youtube.com/watch?v=4aZr5hZXP_s", recipe.youtubeUrl)
        assertEquals(listOf("soy sauce", "water", "brown sugar"), recipe.ingredients.map { it.name })
        assertEquals(listOf("3/4 cup", "1/2 cup", ""), recipe.ingredients.map { it.measure })
    }

    @Test
    fun area_prefersCountryName_overAdjective() {
        val meal = mapOf(
            "idMeal" to "1", "strMeal" to "Phở", "strArea" to "Vietnamese", "strCountry" to "Vietnam"
        )
        assertEquals("Vietnam", meal.toRecipe()?.area)
        assertEquals("Vietnamese", (meal - "strCountry").toRecipe()?.area)
    }

    @Test
    fun nullMeals_mapsToEmptyList() {
        val response = gson.fromJson("""{"meals":null}""", MealsResponse::class.java)
        assertTrue(response.toRecipes().isEmpty())
    }

    @Test
    fun filterResult_usesFallbackCategory_andBlankYoutubeBecomesNull() {
        val meal = mapOf(
            "idMeal" to "1",
            "strMeal" to "Fish pie",
            "strMealThumb" to "https://img/fish.jpg",
            "strYoutube" to ""
        )
        val recipe = meal.toRecipe(fallbackCategory = "Seafood")!!
        assertEquals("Seafood", recipe.category)
        assertEquals("", recipe.area)
        assertTrue(recipe.ingredients.isEmpty())
        assertNull(recipe.youtubeUrl)
    }

    @Test
    fun mealWithoutIdOrName_isDropped() {
        val response = MealsResponse(
            meals = listOf(
                mapOf("strMeal" to "No id"),
                mapOf("idMeal" to "2", "strMeal" to "  "),
                mapOf("idMeal" to "3", "strMeal" to "Valid")
            )
        )
        assertEquals(listOf("3"), response.toRecipes().map { it.idMeal })
    }
}
