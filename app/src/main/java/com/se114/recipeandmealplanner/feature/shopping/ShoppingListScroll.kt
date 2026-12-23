package com.se114.recipeandmealplanner.feature.shopping

import com.se114.recipeandmealplanner.core.model.ShoppingItem

/** true khi danh sách có mục mới hơn lần hiển thị trước (id tăng dần theo thứ tự thêm). */
internal fun hasNewerItem(previousNewestId: Long?, items: List<ShoppingItem>): Boolean {
    if (previousNewestId == null) return false
    return items.any { it.id > previousNewestId }
}
