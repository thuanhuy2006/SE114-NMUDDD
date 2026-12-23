package com.se114.recipeandmealplanner.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.se114.recipeandmealplanner.core.database.entity.PlannedMealEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlannedMealDao {

    @Query("SELECT * FROM planned_meals WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, id")
    fun observeBetween(from: Long, to: Long): Flow<List<PlannedMealEntity>>

    /** Bản sao công thức của một món đang có trong kế hoạch. */
    @Query("SELECT * FROM planned_meals WHERE idMeal = :idMeal ORDER BY id DESC LIMIT 1")
    suspend fun getByMealId(idMeal: String): PlannedMealEntity?

    /** Trả về -1 nếu bữa đó đã có món này. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: PlannedMealEntity): Long

    @Query("UPDATE planned_meals SET portion = :portion WHERE id = :id")
    suspend fun updatePortion(id: Long, portion: Double)

    @Query("DELETE FROM planned_meals WHERE id = :id")
    suspend fun deleteById(id: Long)
}
