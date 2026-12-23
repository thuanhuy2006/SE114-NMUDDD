package com.se114.recipeandmealplanner.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

const val NEW_SHOPPING_ITEM_ID = -1L

@Serializable
data object ExploreRoute

@Serializable
data object FavoritesRoute

@Serializable
data object MealPlanRoute

@Serializable
data object ShoppingListRoute

@Serializable
data object SuggestRoute

@Serializable
data class RecipeDetailRoute(val mealId: String)

@Serializable
data class AddEditShoppingItemRoute(val itemId: Long = NEW_SHOPPING_ITEM_ID)

enum class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    EXPLORE(
        route = ExploreRoute,
        label = "Khám phá",
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_tab_explore"
    ),
    FAVORITES(
        route = FavoritesRoute,
        label = "Yêu thích",
        selectedIcon = Icons.Filled.Favorite,
        unselectedIcon = Icons.Outlined.FavoriteBorder,
        testTag = "nav_tab_favorites"
    ),
    PLAN(
        route = MealPlanRoute,
        label = "Kế hoạch",
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_tab_plan"
    ),
    SHOPPING(
        route = ShoppingListRoute,
        label = "Đi chợ",
        selectedIcon = Icons.Filled.ShoppingCart,
        unselectedIcon = Icons.Outlined.ShoppingCart,
        testTag = "nav_tab_shopping"
    ),
    SUGGEST(
        route = SuggestRoute,
        label = "Gợi ý AI",
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_suggest"
    )
}
