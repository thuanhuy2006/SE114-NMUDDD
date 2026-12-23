package com.se114.recipeandmealplanner.core.data.real

import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeShoppingRepository
import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RealMealPlanRepositoryTest {

    private val monday = LocalDate.of(2026, 12, 21)
    private val recipes = FakeRecipeRepository.defaultSampleRecipes()

    @Test
    fun meals_keepTheirRecipe_andOnlyTheAskedDaysAreReturned() = runTest {
        val repository = RealMealPlanRepository(InMemoryPlannedMealDao())
        assertTrue(repository.addMeal(monday.plusDays(6), MealSlot.DINNER, recipes[1]))
        assertTrue(repository.addMeal(monday, MealSlot.LUNCH, recipes[0]))
        assertTrue(repository.addMeal(monday.plusDays(7), MealSlot.LUNCH, recipes[0]))

        val week = repository.observeMeals(monday, monday.plusDays(6)).first()

        assertEquals(listOf(monday, monday.plusDays(6)), week.map { it.date })
        assertEquals(recipes[0], week[0].recipe)
        assertEquals(1.0, week[0].portion, 0.0)
    }

    @Test
    fun sameDishTwiceInOneMeal_isRefused_butAnotherMealIsFine() = runTest {
        val repository = RealMealPlanRepository(InMemoryPlannedMealDao())
        assertTrue(repository.addMeal(monday, MealSlot.LUNCH, recipes[0]))
        assertFalse(repository.addMeal(monday, MealSlot.LUNCH, recipes[0]))
        assertTrue(repository.addMeal(monday, MealSlot.DINNER, recipes[0]))
    }

    @Test
    fun removeThenRestore_bringsBackTheSameMealAndPortion() = runTest {
        val repository = RealMealPlanRepository(InMemoryPlannedMealDao())
        repository.addMeal(monday, MealSlot.LUNCH, recipes[0])
        val id = repository.observeMeals(monday, monday).first().single().id
        repository.setPortion(id, 2.0)
        val meal = repository.observeMeals(monday, monday).first().single()

        repository.removeMeal(id)
        assertTrue(repository.observeMeals(monday, monday).first().isEmpty())
        repository.restoreMeal(meal)

        assertEquals(meal, repository.observeMeals(monday, monday).first().single())
        assertEquals(2.0, meal.portion, 0.0)
    }

    @Test
    fun plannedDish_opensOffline() = runTest {
        val dao = InMemoryPlannedMealDao()
        RealMealPlanRepository(dao).addMeal(monday, MealSlot.LUNCH, recipes[0])
        val repository = RealRecipeRepository(
            api = FakeTheMealDbApi().apply { failWithNetworkError = true },
            favoriteDao = InMemoryFavoriteRecipeDao(),
            plannedMealDao = dao
        )
        assertEquals(recipes[0], repository.getRecipeDetail(recipes[0].idMeal).getOrNull())
        assertTrue(repository.getRecipeDetail("unknown").isFailure)
    }

    @Test
    fun planShopping_replacesOnlyItsOwnUnboughtItems_inBothRepositories() = runTest {
        listOf(
            RealShoppingRepository(InMemoryShoppingItemDao()),
            FakeShoppingRepository(emptyList())
        ).forEach { repository ->
            repository.upsertItem(ShoppingItem(name = "Tự thêm"))
            repository.replacePlanItems("KH", listOf(ShoppingItem(name = "A"), ShoppingItem(name = "B")))
            val boughtId = repository.observeAllItems().first().first { it.name == "A" }.id
            repository.toggleChecked(boughtId, true)

            repository.replacePlanItems("KH", listOf(ShoppingItem(name = "C"), ShoppingItem(name = "D")))

            val items = repository.observeAllItems().first()
            assertEquals(listOf("C", "D", "A", "Tự thêm"), items.map { it.name })
            assertEquals(listOf("KH", "KH", "KH", null), items.map { it.recipeName })
        }
    }
}
