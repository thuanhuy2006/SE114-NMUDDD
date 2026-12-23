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
    /**
     * Thay các mục chưa mua của kế hoạch [planLabel] bằng [items], nên tạo lại danh sách không bị trùng.
     * Mục đã mua và mục thêm từ nơi khác được giữ nguyên.
     */
    suspend fun replacePlanItems(planLabel: String, items: List<ShoppingItem>)
    suspend fun toggleChecked(id: Long, isChecked: Boolean)
    suspend fun deleteItem(id: Long)
    suspend fun deleteCheckedItems()
}
