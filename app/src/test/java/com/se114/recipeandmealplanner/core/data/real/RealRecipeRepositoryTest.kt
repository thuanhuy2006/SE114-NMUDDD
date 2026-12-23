package com.se114.recipeandmealplanner.core.data.real

import com.se114.recipeandmealplanner.core.network.RecipeLoadException
import com.se114.recipeandmealplanner.core.network.dto.MealsResponse
import com.se114.recipeandmealplanner.core.network.dto.toRecipe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RealRecipeRepositoryTest {

    private val api = FakeTheMealDbApi()
    private val dao = InMemoryFavoriteRecipeDao()
    private var now = 1_000L
    private val repository = RealRecipeRepository(api, dao, clock = { now })

    @Test
    fun search_returnsNameMatches_withoutFallingBackToIngredient() = runTest {
        api.searchByName["teriyaki"] = MealsResponse(listOf(meal("1", "Teriyaki Chicken", "Chicken")))

        val result = repository.searchRecipes("  teriyaki ")

        assertEquals(listOf("1"), result.getOrThrow().map { it.idMeal })
        assertEquals(listOf("search:teriyaki"), api.calls)
    }

    @Test
    fun search_withNoNameMatch_fallsBackToIngredientWithUnderscores() = runTest {
        api.byIngredient["chicken_breast"] = MealsResponse(listOf(meal("2", "Grilled Chicken")))

        val result = repository.searchRecipes("chicken breast")

        assertEquals(listOf("2"), result.getOrThrow().map { it.idMeal })
        assertEquals(listOf("search:chicken breast", "ingredient:chicken_breast"), api.calls)
    }

    @Test
    fun networkError_isMappedToVietnameseMessage() = runTest {
        api.failWithNetworkError = true

        val error = repository.searchRecipes("anything").exceptionOrNull()

        assertTrue(error is RecipeLoadException)
        assertTrue(error!!.message!!.contains("Không có kết nối Internet"))
    }

    @Test
    fun filterByCategory_setsCategory_andAllCategoriesUsesDefaultSearch() = runTest {
        api.byCategory["Seafood"] = MealsResponse(listOf(meal("3", "Fish pie")))
        api.searchByName[""] = MealsResponse(listOf(meal("4", "Default")))

        val seafood = repository.filterByCategory("Seafood").getOrThrow()
        val all = repository.filterByCategory(RealRecipeRepository.ALL_CATEGORIES).getOrThrow()

        assertEquals("Seafood", seafood.single().category)
        assertEquals(listOf("4"), all.map { it.idMeal })
    }

    @Test
    fun getCountries_readsCountryNames_withVietnameseDisplayName() = runTest {
        api.countries = MealsResponse(
            listOf(
                mapOf("strArea" to "French", "strCountry" to "France"),
                mapOf("strArea" to "Vietnamese", "strCountry" to "Vietnam"),
                mapOf("strArea" to "Broken", "strCountry" to null)
            )
        )
        assertEquals(
            listOf("France" to "Pháp", "Vietnam" to "Việt Nam"),
            repository.getCountries().getOrThrow().map { it.apiName to it.displayName }
        )
    }

    @Test
    fun filterByCountry_putsFeaturedDishesFirst() = runTest {
        api.byCountry["Vietnam"] = MealsResponse(
            listOf(meal("53251", "Turkish lahmacun"), meal("53238", "Beef pho"))
        )
        assertEquals(
            listOf("53238", "53251"),
            repository.filterByCountry("Vietnam").getOrThrow().map { it.idMeal }
        )
    }

    @Test
    fun search_byVietnameseName_findsVietnameseDishes_withoutDuplicates() = runTest {
        val pho = meal("53238", "Beef pho")
        api.byCountry["Vietnam"] = MealsResponse(listOf(pho, meal("53233", "Salt & pepper squid")))
        assertEquals(listOf("53238"), repository.searchRecipes("phở bò").getOrThrow().map { it.idMeal })

        api.searchByName["pho"] = MealsResponse(listOf(pho, meal("9", "Alphorn")))
        assertEquals(listOf("53238", "9"), repository.searchRecipes("pho").getOrThrow().map { it.idMeal })
    }

    @Test
    fun search_unrelatedToVietnameseNames_doesNotLoadVietnameseDishes() = runTest {
        repository.searchRecipes("Teriyaki")
        assertTrue(api.calls.none { it.startsWith("country:") })
    }

    @Test
    fun getCategories_readsStrCategoryNames() = runTest {
        api.categories = MealsResponse(
            listOf(mapOf("strCategory" to "Beef"), mapOf("strCategory" to "Dessert"))
        )
        assertEquals(listOf("Beef", "Dessert"), repository.getCategories().getOrThrow())
    }

    @Test
    fun getRecipeDetail_unknownId_returnsNotFound() = runTest {
        val error = repository.getRecipeDetail("999").exceptionOrNull()
        assertTrue(error is NoSuchElementException)
    }

    @Test
    fun getRecipeDetail_offline_fallsBackToSavedFavorite() = runTest {
        val recipe = meal("5", "Pho", "Beef", "Beef" to "200g").toRecipe()!!
        repository.saveFavorite(recipe)
        api.failWithNetworkError = true

        val result = repository.getRecipeDetail("5")

        assertEquals(recipe, result.getOrThrow())
    }

    @Test
    fun favorites_saveObserveAndRemove_newestFirst_keepingOriginalSaveTime() = runTest {
        val first = meal("10", "First").toRecipe()!!
        val second = meal("11", "Second").toRecipe()!!

        repository.saveFavorite(first)
        now = 2_000L
        repository.saveFavorite(second)
        now = 3_000L
        repository.saveFavorite(first) // lưu lại không được đẩy món lên đầu

        assertEquals(listOf("11", "10"), repository.observeFavorites().first().map { it.idMeal })
        assertTrue(repository.observeIsFavorite("10").first())

        repository.removeFavorite("10")
        assertFalse(repository.observeIsFavorite("10").first())
        assertEquals(listOf("11"), repository.observeFavorites().first().map { it.idMeal })
    }
}
