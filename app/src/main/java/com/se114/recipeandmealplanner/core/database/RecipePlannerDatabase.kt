package com.se114.recipeandmealplanner.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.se114.recipeandmealplanner.core.database.dao.FavoriteRecipeDao
import com.se114.recipeandmealplanner.core.database.dao.ShoppingItemDao
import com.se114.recipeandmealplanner.core.database.entity.FavoriteRecipeEntity
import com.se114.recipeandmealplanner.core.database.entity.ShoppingItemEntity

@Database(
    entities = [FavoriteRecipeEntity::class, ShoppingItemEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class RecipePlannerDatabase : RoomDatabase() {

    abstract fun favoriteRecipeDao(): FavoriteRecipeDao
    abstract fun shoppingItemDao(): ShoppingItemDao

    companion object {
        private const val DATABASE_NAME = "recipe_planner.db"

        @Volatile
        private var instance: RecipePlannerDatabase? = null

        fun getInstance(context: Context): RecipePlannerDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RecipePlannerDatabase::class.java,
                    DATABASE_NAME
                )
                    // Đồ án chỉ có schema v1; nếu đổi schema khi phát triển thì tạo lại DB.
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
