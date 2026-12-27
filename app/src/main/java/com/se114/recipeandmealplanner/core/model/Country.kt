package com.se114.recipeandmealplanner.core.model

/**
 * Quốc gia dùng để lọc món ở màn hình Khám phá.
 *
 * @param apiName tên tiếng Anh đúng như TheMealDB dùng (ví dụ "Vietnam"), là tham số lọc của API.
 * @param displayName tên tiếng Việt hiển thị cho người dùng.
 */
data class Country(val apiName: String, val displayName: String)
