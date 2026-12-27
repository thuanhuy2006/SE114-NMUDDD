package com.se114.recipeandmealplanner.core.data.fake

import com.se114.recipeandmealplanner.core.data.ShoppingRepository
import com.se114.recipeandmealplanner.core.domain.parseMeasure
import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repository đi chợ giả lập trong bộ nhớ để:
 * 1) Lê Phi Trường code ngay luồng CRUD + Biểu mẫu Thêm/Sửa mà chưa cần Room.
 * 2) Chạy Unit Test & Compose UI Test độc lập.
 */
class FakeShoppingRepository(
    initialItems: List<ShoppingItem> = defaultSampleItems()
) : ShoppingRepository {

    private val itemsFlow = MutableStateFlow(initialItems)
    private var nextId: Long = (initialItems.maxOfOrNull { it.id } ?: 0L) + 1L

    override fun observeAllItems(): Flow<List<ShoppingItem>> = itemsFlow.asStateFlow()

    override suspend fun getItemById(id: Long): ShoppingItem? =
        itemsFlow.value.firstOrNull { it.id == id }

    override suspend fun upsertItem(item: ShoppingItem): Long {
        val current = itemsFlow.value.toMutableList()
        return if (item.id > 0L) {
            val idx = current.indexOfFirst { it.id == item.id }
            if (idx >= 0) {
                current[idx] = item
            } else {
                current.add(0, item)
            }
            itemsFlow.value = current
            item.id
        } else {
            val assignedId = nextId++
            val newItem = item.copy(id = assignedId)
            current.add(0, newItem)
            itemsFlow.value = current
            assignedId
        }
    }

    override suspend fun addItemsFromRecipe(
        recipeName: String,
        ingredients: List<IngredientMeasure>
    ) {
        val current = itemsFlow.value.toMutableList()
        ingredients.forEach { ingredient ->
            val cleanName = ingredient.name.trim()
            if (cleanName.isNotEmpty()) {
                val assignedId = nextId++
                val measure = parseMeasure(ingredient.measure)
                current.add(
                    0,
                    ShoppingItem(
                        id = assignedId,
                        name = cleanName,
                        quantity = measure.quantity,
                        unit = measure.unit,
                        note = measure.note,
                        recipeName = recipeName,
                        isChecked = false
                    )
                )
            }
        }
        itemsFlow.value = current
    }

    override suspend fun replacePlanItems(planLabel: String, items: List<ShoppingItem>) {
        val kept = itemsFlow.value.filterNot { it.recipeName == planLabel && !it.isChecked }
        val added = items.asReversed()
            .map { it.copy(id = nextId++, recipeName = planLabel, isChecked = false) }
            .asReversed()
        itemsFlow.value = added + kept
    }

    override suspend fun toggleChecked(id: Long, isChecked: Boolean) {
        itemsFlow.value = itemsFlow.value.map { item ->
            if (item.id == id) item.copy(isChecked = isChecked) else item
        }
    }

    override suspend fun deleteItem(id: Long) {
        itemsFlow.value = itemsFlow.value.filterNot { it.id == id }
    }

    override suspend fun deleteCheckedItems() {
        itemsFlow.value = itemsFlow.value.filterNot { it.isChecked }
    }

    companion object {
        fun defaultSampleItems(): List<ShoppingItem> = listOf(
            ShoppingItem(
                id = 1L,
                name = "Ức gà",
                quantity = 500.0,
                unit = "g",
                note = "Chọn thịt tươi",
                recipeName = "Gà Teriyaki Sốt Mật Ong",
                isChecked = false
            ),
            ShoppingItem(
                id = 2L,
                name = "Tỏi",
                quantity = 2.0,
                unit = "củ",
                note = "",
                recipeName = "Gà Teriyaki Sốt Mật Ong",
                isChecked = true
            )
        )
    }
}
