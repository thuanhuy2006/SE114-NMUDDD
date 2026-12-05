package com.se114.recipeandmealplanner.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.se114.recipeandmealplanner.core.database.entity.ShoppingItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingItemDao {

    /** Mục thêm mới nhất hiển thị đầu tiên (giống FakeShoppingRepository). */
    @Query("SELECT * FROM shopping_items ORDER BY id DESC")
    fun observeAll(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ShoppingItemEntity?

    @Insert
    suspend fun insert(entity: ShoppingItemEntity): Long

    @Insert
    suspend fun insertAll(entities: List<ShoppingItemEntity>)

    /** Trả về số dòng được cập nhật (0 nếu id không tồn tại). */
    @Update
    suspend fun update(entity: ShoppingItemEntity): Int

    @Query("UPDATE shopping_items SET isChecked = :isChecked WHERE id = :id")
    suspend fun updateChecked(id: Long, isChecked: Boolean)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM shopping_items WHERE isChecked = 1")
    suspend fun deleteChecked()
}
