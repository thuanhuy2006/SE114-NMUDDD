package com.se114.recipeandmealplanner.core.data.real

import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RealShoppingRepositoryTest {

    private val repository = RealShoppingRepository(InMemoryShoppingItemDao())

    @Test
    fun upsert_insertsNewItem_thenUpdatesIt() = runTest {
        val id = repository.upsertItem(ShoppingItem(name = "  Cà rốt ", quantity = 2.0, unit = "củ"))
        assertTrue(id > 0)
        assertEquals("Cà rốt", repository.getItemById(id)!!.name)

        val returned = repository.upsertItem(ShoppingItem(id = id, name = "Cà rốt Đà Lạt", quantity = 3.0))
        assertEquals(id, returned)
        assertEquals(1, repository.observeAllItems().first().size)
        assertEquals(3.0, repository.getItemById(id)!!.quantity, 0.0)
    }

    @Test
    fun addItemsFromRecipe_skipsBlankNames_andLinksRecipe() = runTest {
        repository.addItemsFromRecipe(
            recipeName = "Pho",
            ingredients = listOf(
                IngredientMeasure("Beef", " 200g "),
                IngredientMeasure("  ", "1"),
                IngredientMeasure("Noodles", "")
            )
        )

        val items = repository.observeAllItems().first()
        assertEquals(listOf("Noodles", "Beef"), items.map { it.name })
        assertEquals(200.0, items.last().quantity, 0.0)
        assertEquals("g", items.last().unit)
        assertTrue(items.all { it.recipeName == "Pho" && !it.isChecked })
    }

    @Test
    fun addItemsFromRecipe_usesMeasureAsQuantity() = runTest {
        repository.addItemsFromRecipe(
            recipeName = "Flan",
            ingredients = listOf(
                IngredientMeasure("Egg", "2"),
                IngredientMeasure("Cream", "3/4 cup"),
                IngredientMeasure("Dulce de leche", "To taste")
            )
        )

        val (dulce, cream, egg) = repository.observeAllItems().first()
        assertEquals(2.0 to "", egg.quantity to egg.unit)
        assertEquals(0.75 to "cup", cream.quantity to cream.unit)
        assertEquals("To taste", dulce.note)
        assertEquals("", dulce.unit)
    }

    @Test
    fun toggleChecked_thenDeleteChecked_removesOnlyCheckedItems() = runTest {
        val milk = repository.upsertItem(ShoppingItem(name = "Sữa"))
        val eggs = repository.upsertItem(ShoppingItem(name = "Trứng"))

        repository.toggleChecked(milk, true)
        repository.deleteCheckedItems()

        assertEquals(listOf(eggs), repository.observeAllItems().first().map { it.id })
    }

    @Test
    fun deleteItem_removesIt() = runTest {
        val id = repository.upsertItem(ShoppingItem(name = "Muối"))
        repository.deleteItem(id)
        assertNull(repository.getItemById(id))
    }
}
