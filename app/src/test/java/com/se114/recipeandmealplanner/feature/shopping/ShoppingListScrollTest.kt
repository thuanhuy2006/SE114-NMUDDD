package com.se114.recipeandmealplanner.feature.shopping

import com.se114.recipeandmealplanner.core.model.ShoppingItem
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingListScrollTest {

    private fun items(vararg ids: Long) = ids.map { ShoppingItem(id = it, name = "Mục $it") }

    @Test
    fun addedItem_isNewer() = assertTrue(hasNewerItem(previousNewestId = 2, items = items(3, 2, 1)))

    @Test
    fun firstDisplay_checkedOrDeletedItem_isNotNewer() {
        assertFalse(hasNewerItem(previousNewestId = null, items = items(2, 1)))
        assertFalse(hasNewerItem(previousNewestId = 2, items = items(1, 2)))
        assertFalse(hasNewerItem(previousNewestId = 2, items = items(1)))
        assertFalse(hasNewerItem(previousNewestId = 2, items = emptyList()))
    }
}
