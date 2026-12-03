package com.se114.recipeandmealplanner.di

import android.content.Context
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeShoppingRepository

/**
 * Hợp đồng Manual DI dùng chung cho toàn ứng dụng và bộ kiểm thử UI.
 */
interface AppContainer {
    val recipeRepository: RecipeRepository
    val shoppingRepository: ShoppingRepository
}

/**
 * Container mặc định của ứng dụng.
 *
 * HƯỚNG DẪN BÀN GIAO CHO DƯƠNG NGUYỄN PHÚ QUÝ:
 * - Giai đoạn 1 đang gắn sẵn FakeRecipeRepository & FakeShoppingRepository để Trường code UI song song.
 * - Khi hoàn thiện Retrofit (TheMealDB) và Room Database, Quý chỉ cần thay 2 dòng `by lazy` bên dưới
 *   bằng RealRecipeRepository(apiService, favoriteDao) và RealShoppingRepository(shoppingDao).
 */
class DefaultAppContainer(
    @Suppress("UNUSED_PARAMETER") private val context: Context
) : AppContainer {

    // TODO(Quý): Thay FakeRecipeRepository bằng RealRecipeRepository(TheMealDbApi, FavoriteRecipeDao)
    override val recipeRepository: RecipeRepository by lazy {
        FakeRecipeRepository()
    }

    // TODO(Quý): Thay FakeShoppingRepository bằng RealShoppingRepository(ShoppingItemDao)
    override val shoppingRepository: ShoppingRepository by lazy {
        FakeShoppingRepository()
    }
}
