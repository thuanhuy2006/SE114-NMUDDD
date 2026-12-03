package com.se114.recipeandmealplanner.core.data.fake

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeRecipeRepositoryTest {

    @Test
    fun searchRecipes_matchesByNameOrIngredient() = runTest {
        val repository = FakeRecipeRepository()

        val byName = repository.searchRecipes("Teriyaki").getOrThrow()
        assertEquals(1, byName.size)
        assertEquals("52772", byName.first().idMeal)

        val byIngredient = repository.searchRecipes("Yến mạch").getOrThrow()
        assertEquals(1, byIngredient.size)
        assertEquals("52893", byIngredient.first().idMeal)
    }

    @Test
    fun filterByIngredientAndCategory_returnsExpectedSubset() = runTest {
        val repository = FakeRecipeRepository()

        val seafood = repository.filterByCategory("Seafood").getOrThrow()
        assertEquals(1, seafood.size)
        assertEquals("52959", seafood.first().idMeal)

        val garlicMeals = repository.filterByIngredient("Tỏi").getOrThrow()
        assertTrue(garlicMeals.any { it.idMeal == "52772" })
    }

    @Test
    fun getRecipeDetail_foundAndNotFound() = runTest {
        val repository = FakeRecipeRepository()

        val found = repository.getRecipeDetail("52772")
        assertTrue(found.isSuccess)
        assertEquals("Gà Teriyaki Sốt Mật Ong", found.getOrThrow().name)

        val missing = repository.getRecipeDetail("99999")
        assertTrue(missing.isFailure)
    }

    @Test
    fun saveAndRemoveFavorite_updatesFlowsCorrectly() = runTest {
        val repository = FakeRecipeRepository()
        val sample = FakeRecipeRepository.defaultSampleRecipes().first()

        assertTrue(repository.observeFavorites().first().isEmpty())
        assertFalse(repository.observeIsFavorite(sample.idMeal).first())

        repository.saveFavorite(sample)
        assertEquals(1, repository.observeFavorites().first().size)
        assertTrue(repository.observeIsFavorite(sample.idMeal).first())

        repository.removeFavorite(sample.idMeal)
        assertTrue(repository.observeFavorites().first().isEmpty())
        assertFalse(repository.observeIsFavorite(sample.idMeal).first())
    }

    @Test
    fun simulatedNetworkError_failsOnceThenRecoversOnRetry() = runTest {
        val repository = FakeRecipeRepository()
        repository.shouldFailNextRequest = true

        val failedAttempt = repository.searchRecipes("")
        assertTrue(failedAttempt.isFailure)

        val retryAttempt = repository.searchRecipes("")
        assertTrue(retryAttempt.isSuccess)
        assertEquals(4, retryAttempt.getOrThrow().size)
    }
}
