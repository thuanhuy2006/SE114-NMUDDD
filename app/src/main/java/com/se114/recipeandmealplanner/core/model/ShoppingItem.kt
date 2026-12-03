package com.se114.recipeandmealplanner.core.model

/**
 * Mô hình mục đi chợ dùng chung giữa Room Database (Quý) và UI CRUD (Trường).
 */
data class ShoppingItem(
    val id: Long = 0L,
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = "",
    val note: String = "",
    val recipeName: String? = null,
    val isChecked: Boolean = false
)
