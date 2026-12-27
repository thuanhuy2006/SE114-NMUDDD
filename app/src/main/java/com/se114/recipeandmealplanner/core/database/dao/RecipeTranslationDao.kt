package com.se114.recipeandmealplanner.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.se114.recipeandmealplanner.core.database.entity.RecipeTranslationEntity

@Dao
interface RecipeTranslationDao {

    @Query("SELECT * FROM recipe_translations WHERE idMeal = :idMeal LIMIT 1")
    suspend fun getById(idMeal: String): RecipeTranslationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecipeTranslationEntity)
}
