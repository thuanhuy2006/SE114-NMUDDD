package com.se114.recipeandmealplanner.di

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.se114.recipeandmealplanner.feature.detail.RecipeDetailViewModel
import com.se114.recipeandmealplanner.feature.explore.ExploreViewModel
import com.se114.recipeandmealplanner.feature.favorites.FavoritesViewModel
import com.se114.recipeandmealplanner.feature.plan.MealPlanViewModel
import com.se114.recipeandmealplanner.feature.shopping.AddEditShoppingItemViewModel
import com.se114.recipeandmealplanner.feature.shopping.ShoppingListViewModel
import com.se114.recipeandmealplanner.feature.suggest.SuggestViewModel

/**
 * Factory cung cấp các ViewModel MVVM từ AppContainer dùng chung cho cả app và Compose UI Test.
 */
object AppViewModelProvider {

    fun exploreFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            ExploreViewModel(
                recipeRepository = container.recipeRepository,
                countryPreferences = container.countryPreferences
            )
        }
    }

    fun favoritesFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            FavoritesViewModel(recipeRepository = container.recipeRepository)
        }
    }

    fun mealPlanFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            MealPlanViewModel(
                mealPlanRepository = container.mealPlanRepository,
                recipeRepository = container.recipeRepository,
                shoppingRepository = container.shoppingRepository,
                translationRepository = container.recipeTranslationRepository,
                homeCountry = container.countryPreferences.home
            )
        }
    }

    fun shoppingListFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            ShoppingListViewModel(shoppingRepository = container.shoppingRepository)
        }
    }

    fun suggestFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            SuggestViewModel(
                suggestionRepository = container.mealSuggestionRepository,
                recipeRepository = container.recipeRepository,
                shoppingRepository = container.shoppingRepository,
                homeCountry = container.countryPreferences.home?.displayName.orEmpty()
            )
        }
    }

    fun recipeDetailFactory(
        container: AppContainer,
        mealId: String
    ): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            RecipeDetailViewModel(
                mealId = mealId,
                recipeRepository = container.recipeRepository,
                shoppingRepository = container.shoppingRepository,
                translationRepository = container.recipeTranslationRepository,
                mealPlanRepository = container.mealPlanRepository
            )
        }
    }

    fun addEditShoppingItemFactory(
        container: AppContainer,
        itemId: Long
    ): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            AddEditShoppingItemViewModel(
                itemId = itemId,
                shoppingRepository = container.shoppingRepository
            )
        }
    }
}
