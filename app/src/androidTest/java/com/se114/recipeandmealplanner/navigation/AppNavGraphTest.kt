package com.se114.recipeandmealplanner.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.se114.recipeandmealplanner.core.ai.MealSuggestionRepository
import com.se114.recipeandmealplanner.core.ai.fake.FakeMealSuggestionRepository
import com.se114.recipeandmealplanner.core.data.CountryPreferences
import com.se114.recipeandmealplanner.core.data.InMemoryCountryPreferences
import com.se114.recipeandmealplanner.core.data.MealPlanRepository
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeMealPlanRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeShoppingRepository
import com.se114.recipeandmealplanner.core.model.Recipe
import com.se114.recipeandmealplanner.core.translation.RecipeTranslation
import com.se114.recipeandmealplanner.core.translation.RecipeTranslationRepository
import com.se114.recipeandmealplanner.core.ui.theme.RecipePlannerTheme
import com.se114.recipeandmealplanner.di.AppContainer
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavGraphTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: TestNavHostController
    private lateinit var fakeContainer: AppContainer

    @Before
    fun setup() {
        navController = TestNavHostController(ApplicationProvider.getApplicationContext()).apply {
            navigatorProvider.addNavigator(ComposeNavigator())
        }
        fakeContainer = object : AppContainer {
            override val recipeRepository: RecipeRepository = FakeRecipeRepository()
            override val shoppingRepository: ShoppingRepository = FakeShoppingRepository()
            override val mealPlanRepository: MealPlanRepository = FakeMealPlanRepository()
            override val mealSuggestionRepository: MealSuggestionRepository =
                FakeMealSuggestionRepository()
            override val countryPreferences: CountryPreferences = InMemoryCountryPreferences()
            override val recipeTranslationRepository = object : RecipeTranslationRepository {
                override suspend fun prepare() = Unit
                override suspend fun translate(recipe: Recipe) =
                    Result.success(RecipeTranslation(nameMeaning = "", recipe = recipe))
            }
        }

        composeRule.setContent {
            RecipePlannerTheme {
                AppNavGraph(
                    appContainer = fakeContainer,
                    navController = navController
                )
            }
        }
    }

    @Test
    fun appStartsAtExplore_andDisplaysBottomNavigationTabs() {
        composeRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_explore").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_favorites").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_plan").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_shopping").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_suggest").assertIsDisplayed()
        assertTrue(navController.currentDestination?.hasRoute<ExploreRoute>() == true)
    }

    @Test
    fun clickingBottomNavTabs_switchesBetweenThreeMainScreens() {
        composeRule.onNodeWithTag("nav_tab_favorites").performClick()
        assertTrue(navController.currentDestination?.hasRoute<FavoritesRoute>() == true)
        composeRule.onNodeWithText("Chưa có món yêu thích").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_shopping").performClick()
        assertTrue(navController.currentDestination?.hasRoute<ShoppingListRoute>() == true)
        composeRule.onNodeWithTag("shopping_add_fab").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_explore").performClick()
        assertTrue(navController.currentDestination?.hasRoute<ExploreRoute>() == true)
    }

    @Test
    fun clickingRecipeCard_opensDetailHidesBottomBar_andBackRestoresIt() {
        composeRule.onNodeWithTag("explore_recipe_card_52772").performClick()

        assertTrue(navController.currentDestination?.hasRoute<RecipeDetailRoute>() == true)
        composeRule.onNodeWithTag("bottom_nav_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("detail_back_button").assertIsDisplayed()

        composeRule.onNodeWithTag("detail_back_button").performClick()
        assertTrue(navController.currentDestination?.hasRoute<ExploreRoute>() == true)
        composeRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()
    }

    @Test
    fun clickingAddShoppingFab_opensAddEditHidesBottomBar_andBackRestoresIt() {
        composeRule.onNodeWithTag("nav_tab_shopping").performClick()
        composeRule.onNodeWithTag("shopping_add_fab").performClick()

        assertTrue(navController.currentDestination?.hasRoute<AddEditShoppingItemRoute>() == true)
        composeRule.onNodeWithTag("bottom_nav_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("add_edit_back_button").assertIsDisplayed()

        composeRule.onNodeWithTag("add_edit_back_button").performClick()
        assertTrue(navController.currentDestination?.hasRoute<ShoppingListRoute>() == true)
        composeRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()
    }

    @Test
    fun addingADishFromDetail_showsItInThePlan() {
        composeRule.onNodeWithTag("explore_recipe_card_52772").performClick()
        composeRule.onNodeWithTag("detail_plan_button").performClick()
        composeRule.onNodeWithTag("add_plan_confirm").performClick()
        composeRule.onNodeWithTag("detail_back_button").performClick()

        composeRule.onNodeWithTag("nav_tab_plan").performClick()
        assertTrue(navController.currentDestination?.hasRoute<MealPlanRoute>() == true)
        composeRule.onNodeWithText("Gà Teriyaki Sốt Mật Ong").assertIsDisplayed()
        composeRule.onNodeWithTag("plan_shopping_button").assertIsDisplayed()
    }

    @Test
    fun suggestTab_showsAiSuggestions_andOpensRecipeDetail() {
        composeRule.onNodeWithTag("nav_tab_suggest").performClick()
        assertTrue(navController.currentDestination?.hasRoute<SuggestRoute>() == true)
        composeRule.onNodeWithTag("suggest_intro").assertIsDisplayed()

        composeRule.onNodeWithTag("suggest_preference_field").performTextInput("món gà")
        composeRule.onNodeWithTag("suggest_button").performClick()
        composeRule.onNodeWithText("Gà sốt teriyaki").assertIsDisplayed()

        composeRule.onNodeWithTag("suggestion_open_recipe_52772").performClick()
        assertTrue(navController.currentDestination?.hasRoute<RecipeDetailRoute>() == true)
        composeRule.onNodeWithTag("bottom_nav_bar").assertDoesNotExist()
    }
}
