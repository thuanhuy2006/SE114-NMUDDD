package com.se114.recipeandmealplanner.core.network

import com.se114.recipeandmealplanner.core.network.dto.MealsResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Các endpoint công khai (API key thử nghiệm "1") của TheMealDB.
 * Tài liệu: https://www.themealdb.com/api.php
 *
 * Lưu ý: khi không có kết quả, TheMealDB trả về `{"meals": null}` thay vì danh sách rỗng.
 */
interface TheMealDbApi {

    /** Tìm món theo tên. Từ khóa rỗng trả về một danh sách món mặc định. */
    @GET("search.php")
    suspend fun searchMeals(@Query("s") query: String): MealsResponse

    /** Lọc món theo nguyên liệu chính (ví dụ: chicken_breast). Chỉ trả về id, tên, ảnh. */
    @GET("filter.php")
    suspend fun filterByIngredient(@Query("i") ingredient: String): MealsResponse

    /** Lọc món theo danh mục (ví dụ: Seafood). Chỉ trả về id, tên, ảnh. */
    @GET("filter.php")
    suspend fun filterByCategory(@Query("c") category: String): MealsResponse

    /** Danh sách tên danh mục: mỗi phần tử chỉ có `strCategory`. */
    @GET("list.php?c=list")
    suspend fun listCategories(): MealsResponse

    /**
     * Lọc món theo quốc gia. Phải dùng tên nước (`strCountry`, ví dụ "France"): tên tính từ
     * như "French" trả về rỗng với nhiều nước.
     */
    @GET("filter.php")
    suspend fun filterByCountry(@Query("a") country: String): MealsResponse

    /** Danh sách quốc gia: mỗi phần tử có `strArea` (tính từ) và `strCountry` (tên nước). */
    @GET("list.php?a=list")
    suspend fun listCountries(): MealsResponse

    /** Tra cứu đầy đủ một món theo idMeal. */
    @GET("lookup.php")
    suspend fun lookupMeal(@Query("i") idMeal: String): MealsResponse

    companion object {
        const val BASE_URL = "https://www.themealdb.com/api/json/v1/1/"
    }
}
