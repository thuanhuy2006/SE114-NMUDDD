package com.se114.recipeandmealplanner.di

import android.content.Context
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.data.real.RealRecipeRepository
import com.se114.recipeandmealplanner.core.data.real.RealShoppingRepository
import com.se114.recipeandmealplanner.core.database.RecipePlannerDatabase
import com.se114.recipeandmealplanner.core.network.NetworkModule

/**
 * Hợp đồng Manual DI dùng chung cho toàn ứng dụng và bộ kiểm thử UI.
 */
interface AppContainer {
    val recipeRepository: RecipeRepository
    val shoppingRepository: ShoppingRepository
}

/**
 * Container mặc định của ứng dụng: dữ liệu thật từ TheMealDB (Retrofit) + Room Database.
 *
 * FakeRecipeRepository & FakeShoppingRepository (core/data/fake/) vẫn được giữ lại cho
 * Unit Test và Compose UI Test (AppNavGraphTest tự tạo AppContainer giả).
 */
class DefaultAppContainer(
    private val context: Context
) : AppContainer {

    private val database: RecipePlannerDatabase by lazy {
        RecipePlannerDatabase.getInstance(context)
    }

    override val recipeRepository: RecipeRepository by lazy {
        RealRecipeRepository(
            api = NetworkModule.createTheMealDbApi(),
            favoriteDao = database.favoriteRecipeDao()
        )
    }

    override val shoppingRepository: ShoppingRepository by lazy {
        RealShoppingRepository(dao = database.shoppingItemDao())
    }
}
