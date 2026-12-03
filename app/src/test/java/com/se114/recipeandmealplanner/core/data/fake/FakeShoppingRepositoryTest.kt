package com.se114.recipeandmealplanner.core.data.fake

import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeShoppingRepositoryTest {

    @Test
    fun upsertItem_insertsNewAndUpdatesExisting() = runTest {
        val repository = FakeShoppingRepository(initialItems = emptyList())

        val newId = repository.upsertItem(
            ShoppingItem(name = "Hành tím", quantity = 3.0, unit = "củ")
        )
        assertTrue(newId > 0L)
        assertEquals(1, repository.observeAllItems().first().size)

        repository.upsertItem(
            ShoppingItem(id = newId, name = "Hành tím khô", quantity = 5.0, unit = "củ")
        )
        val updated = repository.getItemById(newId)
        assertNotNull(updated)
        assertEquals("Hành tím khô", updated?.name)
        assertEquals(5.0, updated?.quantity ?: 0.0, 0.001)
    }

    @Test
    fun toggleCheckedAndDelete_behavesAsExpected() = runTest {
        val repository = FakeShoppingRepository()
        val firstItem = repository.observeAllItems().first().first { !it.isChecked }

        repository.toggleChecked(firstItem.id, true)
        assertTrue(repository.getItemById(firstItem.id)?.isChecked == true)

        repository.deleteCheckedItems()
        assertTrue(repository.observeAllItems().first().none { it.isChecked })

        val remaining = repository.observeAllItems().first()
        if (remaining.isNotEmpty()) {
            val targetId = remaining.first().id
            repository.deleteItem(targetId)
            assertNull(repository.getItemById(targetId))
        }
    }

    @Test
    fun addItemsFromRecipe_addsAllNonBlankIngredients() = runTest {
        val repository = FakeShoppingRepository(initialItems = emptyList())
        repository.addItemsFromRecipe(
            recipeName = "Phở bò",
            ingredients = listOf(
                IngredientMeasure("Thịt bò", "300g"),
                IngredientMeasure("Bánh phở", "500g"),
                IngredientMeasure("   ", "10g")
            )
        )

        val items = repository.observeAllItems().first()
        assertEquals(2, items.size)
        assertTrue(items.all { it.recipeName == "Phở bò" && !it.isChecked })
        assertFalse(items.any { it.name.isBlank() })
    }
}
