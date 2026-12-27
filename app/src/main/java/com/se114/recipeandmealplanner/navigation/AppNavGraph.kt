package com.se114.recipeandmealplanner.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.se114.recipeandmealplanner.di.AppContainer
import com.se114.recipeandmealplanner.di.AppViewModelProvider
import com.se114.recipeandmealplanner.feature.detail.RecipeDetailScreen
import com.se114.recipeandmealplanner.feature.detail.RecipeDetailViewModel
import com.se114.recipeandmealplanner.feature.explore.ExploreScreen
import com.se114.recipeandmealplanner.feature.explore.ExploreViewModel
import com.se114.recipeandmealplanner.feature.favorites.FavoritesScreen
import com.se114.recipeandmealplanner.feature.favorites.FavoritesViewModel
import com.se114.recipeandmealplanner.feature.plan.MealPlanScreen
import com.se114.recipeandmealplanner.feature.plan.MealPlanViewModel
import com.se114.recipeandmealplanner.feature.shopping.AddEditShoppingItemScreen
import com.se114.recipeandmealplanner.feature.shopping.AddEditShoppingItemViewModel
import com.se114.recipeandmealplanner.feature.shopping.ShoppingListScreen
import com.se114.recipeandmealplanner.feature.shopping.ShoppingListViewModel
import com.se114.recipeandmealplanner.feature.suggest.SuggestScreen
import com.se114.recipeandmealplanner.feature.suggest.SuggestViewModel

/**
 * Biểu đồ điều hướng Type-Safe Compose cho toàn bộ 7 màn hình.
 * Tự động hiển thị Bottom Navigation Bar ở 5 tab chính và ẩn ở 2 màn hình con.
 */
@Composable
fun AppNavGraph(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val showBottomBar = currentDestination?.let { dest ->
        TopLevelDestination.entries.any { topLevel ->
            dest.hasRoute(topLevel.route::class)
        }
    } ?: true

    Scaffold(
        modifier = modifier,
        // Mỗi màn hình có Scaffold + TopAppBar riêng và tự chừa thanh trạng thái; nếu chừa thêm ở
        // đây thì phần đầu màn hình bị đệm hai lần.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                BottomNavBar(
                    currentDestination = currentDestination,
                    onNavigateToDestination = { destination ->
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ExploreRoute,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            composable<ExploreRoute> {
                val viewModel: ExploreViewModel = viewModel(
                    factory = AppViewModelProvider.exploreFactory(appContainer)
                )
                ExploreScreen(
                    viewModel = viewModel,
                    onRecipeClick = { mealId ->
                        navController.navigate(RecipeDetailRoute(mealId = mealId))
                    }
                )
            }

            composable<FavoritesRoute> {
                val viewModel: FavoritesViewModel = viewModel(
                    factory = AppViewModelProvider.favoritesFactory(appContainer)
                )
                FavoritesScreen(
                    viewModel = viewModel,
                    onRecipeClick = { mealId ->
                        navController.navigate(RecipeDetailRoute(mealId = mealId))
                    }
                )
            }

            composable<MealPlanRoute> {
                val viewModel: MealPlanViewModel = viewModel(
                    factory = AppViewModelProvider.mealPlanFactory(appContainer)
                )
                MealPlanScreen(
                    viewModel = viewModel,
                    onRecipeClick = { mealId ->
                        navController.navigate(RecipeDetailRoute(mealId = mealId))
                    }
                )
            }

            composable<ShoppingListRoute> {
                val viewModel: ShoppingListViewModel = viewModel(
                    factory = AppViewModelProvider.shoppingListFactory(appContainer)
                )
                ShoppingListScreen(
                    viewModel = viewModel,
                    onAddItemClick = {
                        navController.navigate(AddEditShoppingItemRoute(itemId = NEW_SHOPPING_ITEM_ID))
                    },
                    onEditItemClick = { itemId ->
                        navController.navigate(AddEditShoppingItemRoute(itemId = itemId))
                    }
                )
            }

            composable<SuggestRoute> {
                val viewModel: SuggestViewModel = viewModel(
                    factory = AppViewModelProvider.suggestFactory(appContainer)
                )
                SuggestScreen(
                    viewModel = viewModel,
                    onRecipeClick = { mealId ->
                        navController.navigate(RecipeDetailRoute(mealId = mealId))
                    }
                )
            }

            composable<RecipeDetailRoute> { backStackEntry ->
                val route: RecipeDetailRoute = backStackEntry.toRoute()
                val viewModel: RecipeDetailViewModel = viewModel(
                    key = "recipe_detail_${route.mealId}",
                    factory = AppViewModelProvider.recipeDetailFactory(
                        container = appContainer,
                        mealId = route.mealId
                    )
                )
                RecipeDetailScreen(
                    viewModel = viewModel,
                    onBackClick = { navController.navigateUp() }
                )
            }

            composable<AddEditShoppingItemRoute> { backStackEntry ->
                val route: AddEditShoppingItemRoute = backStackEntry.toRoute()
                val viewModel: AddEditShoppingItemViewModel = viewModel(
                    key = "add_edit_shopping_${route.itemId}",
                    factory = AppViewModelProvider.addEditShoppingItemFactory(
                        container = appContainer,
                        itemId = route.itemId
                    )
                )
                AddEditShoppingItemScreen(
                    viewModel = viewModel,
                    onBackClick = { navController.navigateUp() },
                    onSavedSuccess = { navController.navigateUp() }
                )
            }
        }
    }
}
