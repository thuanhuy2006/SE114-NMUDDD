package com.se114.recipeandmealplanner.core.data

import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import kotlinx.coroutines.flow.Flow

/**
 * Hợp đồng tầng dữ liệu Danh sách đi chợ (CRUD bền vững).
 * - Dương Nguyễn Phú Quý triển khai thật bằng Room Database.
 * - Lê Phi Trường gọi trong màn hình Danh sách đi chợ và Thêm / Sửa mục đi chợ.
 */
interface ShoppingRepository {
    fun observeAllItems(): Flow<List<ShoppingItem>>
    suspend fun getItemById(id: Long): ShoppingItem?
    suspend fun upsertItem(item: ShoppingItem): Long
    suspend fun addItemsFromRecipe(recipeName: String, ingredients: List<IngredientMeasure>)
    suspend fun toggleChecked(id: Long, isChecked: Boolean)
    suspend fun deleteItem(id: Long)
    suspend fun deleteCheckedItems()
}
