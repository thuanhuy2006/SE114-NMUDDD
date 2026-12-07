package com.se114.recipeandmealplanner.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.se114.recipeandmealplanner.core.database.entity.FavoriteRecipeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteRecipeDao {

    /** Món lưu gần nhất hiển thị đầu tiên. */
    @Query("SELECT * FROM favorite_recipes ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<FavoriteRecipeEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_recipes WHERE idMeal = :idMeal)")
    fun observeIsFavorite(idMeal: String): Flow<Boolean>

    @Query("SELECT * FROM favorite_recipes WHERE idMeal = :idMeal LIMIT 1")
    suspend fun getById(idMeal: String): FavoriteRecipeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FavoriteRecipeEntity)

    @Query("DELETE FROM favorite_recipes WHERE idMeal = :idMeal")
    suspend fun deleteById(idMeal: String)
}
