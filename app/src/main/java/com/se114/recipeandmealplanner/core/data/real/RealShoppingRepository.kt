package com.se114.recipeandmealplanner.core.data.real

import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.database.dao.ShoppingItemDao
import com.se114.recipeandmealplanner.core.database.entity.ShoppingItemEntity
import com.se114.recipeandmealplanner.core.database.entity.toEntity
import com.se114.recipeandmealplanner.core.database.entity.toModel
import com.se114.recipeandmealplanner.core.domain.parseMeasure
import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Triển khai thật của [ShoppingRepository] bằng Room: dữ liệu còn nguyên sau khi tắt/mở app.
 */
class RealShoppingRepository(
    private val dao: ShoppingItemDao
) : ShoppingRepository {

    override fun observeAllItems(): Flow<List<ShoppingItem>> =
        dao.observeAll().map { entities -> entities.map { it.toModel() } }

    override suspend fun getItemById(id: Long): ShoppingItem? = dao.getById(id)?.toModel()

    /**
     * id <= 0: thêm mới và trả về id được cấp.
     * id > 0: cập nhật; nếu mục đã bị xóa ở nơi khác thì thêm lại với chính id đó.
     */
    override suspend fun upsertItem(item: ShoppingItem): Long {
        val entity = item.toEntity()
        if (item.id <= 0L) return dao.insert(entity.copy(id = 0L))
        if (dao.update(entity) == 0) dao.insert(entity)
        return item.id
    }

    override suspend fun addItemsFromRecipe(
        recipeName: String,
        ingredients: List<IngredientMeasure>
    ) {
        val entities = ingredients
            .filter { it.name.isNotBlank() }
            .map { ingredient ->
                val measure = parseMeasure(ingredient.measure)
                ShoppingItemEntity(
                    name = ingredient.name.trim(),
                    quantity = measure.quantity,
                    unit = measure.unit,
                    note = measure.note,
                    recipeName = recipeName,
                    isChecked = false
                )
            }
        if (entities.isNotEmpty()) dao.insertAll(entities)
    }

    override suspend fun replacePlanItems(planLabel: String, items: List<ShoppingItem>) {
        // Đi chợ hiện mục thêm sau cùng trước, nên thêm ngược để giữ thứ tự của danh sách.
        dao.replaceUncheckedOf(
            recipeName = planLabel,
            entities = items.asReversed().map {
                it.copy(id = 0L, recipeName = planLabel, isChecked = false).toEntity()
            }
        )
    }

    override suspend fun toggleChecked(id: Long, isChecked: Boolean) {
        dao.updateChecked(id, isChecked)
    }

    override suspend fun deleteItem(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun deleteCheckedItems() {
        dao.deleteChecked()
    }
}
