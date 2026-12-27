package com.se114.recipeandmealplanner.feature.plan

import com.se114.recipeandmealplanner.MainDispatcherRule
import com.se114.recipeandmealplanner.core.data.fake.FakeMealPlanRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeShoppingRepository
import com.se114.recipeandmealplanner.core.model.Country
import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.MealSlot
import com.se114.recipeandmealplanner.core.model.PlannedMeal
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.translation.RecipeTranslation
import com.se114.recipeandmealplanner.core.translation.RecipeTranslationRepository
import com.se114.recipeandmealplanner.core.ui.state.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class MealPlanViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val wednesday = LocalDate.of(2026, 12, 23)
    private val monday = LocalDate.of(2026, 12, 21)

    private fun recipe(id: String, vararg ingredients: Pair<String, String>) = Recipe(
        idMeal = id, name = "Dish $id", category = "", area = "Vietnamese", thumbnailUrl = "",
        instructions = "", ingredients = ingredients.map { IngredientMeasure(it.first, it.second) }
    )

    private val soup = recipe("1", "Onion" to "1", "Beef" to "200g")
    private val salad = recipe("2", "Onions" to "2", "Lime" to "1")

    private val plan = FakeMealPlanRepository()
    private val shopping = FakeShoppingRepository(emptyList())
    private val recipes = FakeRecipeRepository(listOf(soup, salad))

    private fun TestScope.viewModel(
        translations: RecipeTranslationRepository? = null,
        home: Country? = Country("Vietnam", "Việt Nam")
    ): MealPlanViewModel {
        val viewModel = MealPlanViewModel(plan, recipes, shopping, translations, home) { wednesday }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()
        return viewModel
    }

    private fun MealPlanViewModel.week() = (uiState.value as UiState.Success).data

    @Test
    fun opensOnTheCurrentWeek_withTodayMarked() = runTest {
        val week = viewModel().week()
        assertEquals(monday, week.start)
        assertTrue(week.isCurrent)
        assertEquals(7, week.days.size)
        assertEquals(listOf(wednesday), week.days.filter { it.isToday }.map { it.date })
    }

    @Test
    fun weeksCanBeBrowsed_andShowOnlyTheirOwnMeals() = runTest {
        plan.addMeal(monday, MealSlot.LUNCH, soup)
        val viewModel = viewModel()
        assertEquals(1, viewModel.week().mealCount)

        viewModel.nextWeek()
        advanceUntilIdle()
        assertEquals(monday.plusWeeks(1), viewModel.week().start)
        assertFalse(viewModel.week().isCurrent)
        assertEquals(0, viewModel.week().mealCount)

        viewModel.goToCurrentWeek()
        advanceUntilIdle()
        assertEquals(1, viewModel.week().mealCount)
    }

    @Test
    fun picker_startsWithFavoritesThenLocalDishes_andAddsTheChosenOne() = runTest {
        recipes.saveFavorite(salad)
        val viewModel = viewModel()
        viewModel.openPicker(wednesday, MealSlot.DINNER)
        advanceUntilIdle()
        val offered = (viewModel.picker.value!!.recipes as UiState.Success).data
        assertEquals(listOf("2", "1"), offered.map { it.idMeal })

        // Kết quả lọc của TheMealDB không có nguyên liệu: phải lấy công thức đầy đủ trước khi lưu.
        viewModel.pickDish(soup.copy(ingredients = emptyList()))
        advanceUntilIdle()
        assertNull(viewModel.picker.value)
        val meal = viewModel.week().days[2].mealsAt(MealSlot.DINNER).single()
        assertEquals(soup, meal.recipe)
    }

    @Test
    fun picker_staysOpenWithTheReason_whenTheDishCannotBeAdded() = runTest {
        plan.addMeal(wednesday, MealSlot.DINNER, soup)
        val viewModel = viewModel()
        viewModel.openPicker(wednesday, MealSlot.DINNER)
        advanceUntilIdle()

        viewModel.pickDish(soup)
        advanceUntilIdle()
        assertTrue(viewModel.picker.value!!.error!!.contains("đã có"))

        recipes.shouldFailNextRequest = true
        viewModel.pickDish(salad.copy(ingredients = emptyList()))
        advanceUntilIdle()
        assertNotNull(viewModel.picker.value!!.error)
        assertFalse(viewModel.picker.value!!.isAdding)
        assertEquals(1, viewModel.week().mealCount)
    }

    @Test
    fun picker_offlineStillOffersFavorites() = runTest {
        recipes.saveFavorite(salad)
        val viewModel = viewModel()
        recipes.shouldFailNextRequest = true
        viewModel.openPicker(wednesday, MealSlot.LUNCH)
        advanceUntilIdle()
        assertEquals(listOf(salad), (viewModel.picker.value!!.recipes as UiState.Success).data)
    }

    @Test
    fun removedMeal_canBeRestored() = runTest {
        plan.addMeal(monday, MealSlot.LUNCH, soup)
        val viewModel = viewModel()
        val removed = mutableListOf<PlannedMeal>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.mealRemoved.collect { removed += it }
        }
        viewModel.removeMeal(viewModel.week().days[0].meals.single())
        advanceUntilIdle()
        assertEquals(0, viewModel.week().mealCount)

        viewModel.restoreMeal(removed.single())
        advanceUntilIdle()
        assertEquals(removed, viewModel.week().days[0].meals)
    }

    @Test
    fun shopping_mergesTheWeekByVietnameseName_andScalesByPortion() = runTest {
        plan.addMeal(monday, MealSlot.LUNCH, soup)
        plan.addMeal(wednesday, MealSlot.DINNER, salad)
        plan.addMeal(monday.plusWeeks(1), MealSlot.LUNCH, soup) // tuần khác, không tính
        val viewModel = viewModel()
        viewModel.setPortion(viewModel.week().days[2].meals.single(), 2.0)
        advanceUntilIdle()

        viewModel.prepareShopping()
        advanceUntilIdle()
        val lines = viewModel.shoppingDraft.value!!.lines!!
        val onion = lines.single { it.name == "Hành tây" }
        assertEquals(5.0, onion.quantity, 0.0)
        assertEquals(listOf("Dish 1", "Dish 2"), onion.dishes)

        viewModel.toggleShoppingLine(lines.indexOf(onion))
        viewModel.confirmShopping()
        advanceUntilIdle()
        assertNull(viewModel.shoppingDraft.value)
        val items = shopping.observeAllItems().first()
        assertEquals(lines.size - 1, items.size)
        assertTrue(items.none { it.name == "Hành tây" })
        assertTrue(items.all { it.recipeName == "Kế hoạch 21/12 – 27/12" })
    }

    @Test
    fun shoppingAgain_replacesTheOldList_andLeavesOutWhatWasBought() = runTest {
        plan.addMeal(monday, MealSlot.LUNCH, soup)
        val viewModel = viewModel()
        viewModel.prepareShopping(); advanceUntilIdle()
        assertFalse(viewModel.shoppingDraft.value!!.replacesOld)
        viewModel.confirmShopping(); advanceUntilIdle()
        val onion = shopping.observeAllItems().first().single { it.name == "Hành tây" }
        shopping.toggleChecked(onion.id, true)

        plan.addMeal(wednesday, MealSlot.LUNCH, salad)
        advanceUntilIdle()
        viewModel.prepareShopping(); advanceUntilIdle()
        assertTrue(viewModel.shoppingDraft.value!!.replacesOld)
        viewModel.confirmShopping(); advanceUntilIdle()

        val items = shopping.observeAllItems().first()
        // Cần 3 củ, đã mua 1: còn 2. Thịt bò không bị thêm lần hai.
        assertEquals(listOf(2.0), items.filter { it.name == "Hành tây" && !it.isChecked }.map { it.quantity })
        assertEquals(1, items.count { it.quantity == 200.0 })
    }

    @Test
    fun shopping_doesNotHang_whenTheTranslatorNeverAnswers() = runTest {
        plan.addMeal(monday, MealSlot.LUNCH, soup)
        val viewModel = viewModel(translations = object : RecipeTranslationRepository {
            override suspend fun prepare() = Unit
            override suspend fun translate(recipe: Recipe): Result<RecipeTranslation> = awaitCancellation()
        })
        viewModel.prepareShopping()
        advanceUntilIdle()
        assertTrue(viewModel.shoppingDraft.value!!.lines!!.any { it.name == "Hành tây" })
    }
}
