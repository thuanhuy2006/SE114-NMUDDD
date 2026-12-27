package com.se114.recipeandmealplanner.core.data

import com.se114.recipeandmealplanner.core.model.Country

/** Quốc gia của người dùng và quốc gia họ chọn ở màn hình Khám phá. */
interface CountryPreferences {

    /** Quốc gia của người dùng (theo mạng/SIM hoặc vùng của điện thoại); null nếu không xác định được. */
    val home: Country?

    /** `apiName` đã chọn, [ALL_COUNTRIES] nếu chọn tất cả, null nếu người dùng chưa từng chọn. */
    fun loadSelected(): String?

    fun saveSelected(apiName: String)

    companion object {
        const val ALL_COUNTRIES = ""
    }
}

/** Bản lưu trong bộ nhớ, dùng cho test và bản xem trước. */
class InMemoryCountryPreferences(
    override val home: Country? = null,
    private var selected: String? = null
) : CountryPreferences {
    override fun loadSelected(): String? = selected
    override fun saveSelected(apiName: String) {
        selected = apiName
    }
}
