package com.se114.recipeandmealplanner.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.se114.recipeandmealplanner.core.database.dao.FavoriteRecipeDao
import com.se114.recipeandmealplanner.core.database.dao.PlannedMealDao
import com.se114.recipeandmealplanner.core.database.dao.RecipeTranslationDao
import com.se114.recipeandmealplanner.core.database.dao.ShoppingItemDao
import com.se114.recipeandmealplanner.core.database.entity.FavoriteRecipeEntity
import com.se114.recipeandmealplanner.core.database.entity.PlannedMealEntity
import com.se114.recipeandmealplanner.core.database.entity.RecipeTranslationEntity
import com.se114.recipeandmealplanner.core.database.entity.ShoppingItemEntity

@Database(
    entities = [
        FavoriteRecipeEntity::class,
        ShoppingItemEntity::class,
        RecipeTranslationEntity::class,
        PlannedMealEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class RecipePlannerDatabase : RoomDatabase() {

    abstract fun favoriteRecipeDao(): FavoriteRecipeDao
    abstract fun shoppingItemDao(): ShoppingItemDao
    abstract fun recipeTranslationDao(): RecipeTranslationDao
    abstract fun plannedMealDao(): PlannedMealDao

    companion object {
        private const val DATABASE_NAME = "recipe_planner.db"

        /** v2 thêm bảng lưu bản dịch; Yêu thích và Đi chợ giữ nguyên. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recipe_translations` (" +
                        "`idMeal` TEXT NOT NULL, `sourceKey` TEXT NOT NULL, " +
                        "`nameMeaning` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                        "`instructions` TEXT NOT NULL, `ingredients` TEXT NOT NULL, " +
                        "PRIMARY KEY(`idMeal`))"
                )
            }
        }

        /** v3 thêm bảng Kế hoạch bữa ăn; dữ liệu cũ giữ nguyên. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `planned_meals` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`epochDay` INTEGER NOT NULL, `slot` TEXT NOT NULL, " +
                        "`portion` REAL NOT NULL, `idMeal` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, `area` TEXT NOT NULL, " +
                        "`thumbnailUrl` TEXT NOT NULL, `instructions` TEXT NOT NULL, " +
                        "`ingredients` TEXT NOT NULL, `youtubeUrl` TEXT)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_planned_meals_epochDay_slot_idMeal` " +
                        "ON `planned_meals` (`epochDay`, `slot`, `idMeal`)"
                )
            }
        }

        @Volatile
        private var instance: RecipePlannerDatabase? = null

        fun getInstance(context: Context): RecipePlannerDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RecipePlannerDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    // Chỉ dùng khi thiếu migration; đổi schema thì thêm migration để giữ dữ liệu.
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
