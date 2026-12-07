package com.se114.recipeandmealplanner.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.se114.recipeandmealplanner.core.model.ShoppingItem

/**
 * Một mục trong Danh sách đi chợ, lưu bền vững trên thiết bị.
 */
@Entity(tableName = "shopping_items")
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val quantity: Double,
    val unit: String,
    val note: String,
    val recipeName: String?,
    val isChecked: Boolean
)

fun ShoppingItemEntity.toModel(): ShoppingItem = ShoppingItem(
    id = id,
    name = name,
    quantity = quantity,
    unit = unit,
    note = note,
    recipeName = recipeName,
    isChecked = isChecked
)

fun ShoppingItem.toEntity(): ShoppingItemEntity = ShoppingItemEntity(
    id = id,
    name = name.trim(),
    quantity = quantity,
    unit = unit.trim(),
    note = note.trim(),
    recipeName = recipeName,
    isChecked = isChecked
)
