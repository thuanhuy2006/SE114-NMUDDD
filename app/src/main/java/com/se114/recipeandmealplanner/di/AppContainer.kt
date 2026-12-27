package com.se114.recipeandmealplanner.di

import android.content.Context
import com.se114.recipeandmealplanner.BuildConfig
import com.se114.recipeandmealplanner.core.ai.GeminiApi
import com.se114.recipeandmealplanner.core.ai.GeminiMealSuggestionRepository
import com.se114.recipeandmealplanner.core.ai.MealSuggestionRepository
import com.se114.recipeandmealplanner.core.ai.SharedPreferencesModelStateStore
import com.se114.recipeandmealplanner.core.data.CountryPreferences
import com.se114.recipeandmealplanner.core.data.MealPlanRepository
import com.se114.recipeandmealplanner.core.data.RecipeRepository
import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.data.real.DeviceCountryPreferences
import com.se114.recipeandmealplanner.core.data.real.RealMealPlanRepository
import com.se114.recipeandmealplanner.core.data.real.RealRecipeRepository
import com.se114.recipeandmealplanner.core.data.real.RealShoppingRepository
import com.se114.recipeandmealplanner.core.database.RecipePlannerDatabase
import com.se114.recipeandmealplanner.core.network.NetworkModule
import com.se114.recipeandmealplanner.core.translation.CachedRecipeTranslationRepository
import com.se114.recipeandmealplanner.core.translation.MlKitTextTranslator
import com.se114.recipeandmealplanner.core.translation.RecipeTranslationRepository

/**
 * Hợp đồng Manual DI dùng chung cho toàn ứng dụng và bộ kiểm thử UI.
 */
interface AppContainer {
    val recipeRepository: RecipeRepository
    val shoppingRepository: ShoppingRepository
    val mealPlanRepository: MealPlanRepository
    val mealSuggestionRepository: MealSuggestionRepository
    val countryPreferences: CountryPreferences
    val recipeTranslationRepository: RecipeTranslationRepository
}

/**
 * Container mặc định của ứng dụng: dữ liệu thật từ TheMealDB (Retrofit) + Room Database,
 * cùng gợi ý món bằng Gemini API.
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
            favoriteDao = database.favoriteRecipeDao(),
            plannedMealDao = database.plannedMealDao()
        )
    }

    override val shoppingRepository: ShoppingRepository by lazy {
        RealShoppingRepository(dao = database.shoppingItemDao())
    }

    override val mealPlanRepository: MealPlanRepository by lazy {
        RealMealPlanRepository(dao = database.plannedMealDao())
    }

    /** Dịch công thức ngay trên máy bằng ML Kit, tách khỏi hạn mức Gemini của phần Gợi ý AI. */
    override val recipeTranslationRepository: RecipeTranslationRepository by lazy {
        CachedRecipeTranslationRepository(
            translator = MlKitTextTranslator(context),
            dao = database.recipeTranslationDao()
        )
    }

    override val countryPreferences: CountryPreferences by lazy {
        DeviceCountryPreferences(context)
    }

    /**
     * Gợi ý món bằng Gemini; API key và model đọc từ local.properties qua BuildConfig.
     * GEMINI_MODEL mặc định là "auto": app tự dùng các model miễn phí mới nhất.
     */
    override val mealSuggestionRepository: MealSuggestionRepository by lazy {
        GeminiMealSuggestionRepository(
            api = GeminiApi.create(),
            apiKey = BuildConfig.GEMINI_API_KEY,
            model = BuildConfig.GEMINI_MODEL,
            recipeRepository = recipeRepository,
            modelStateStore = SharedPreferencesModelStateStore(context)
        )
    }
}
