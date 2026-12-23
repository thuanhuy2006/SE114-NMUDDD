package com.se114.recipeandmealplanner.core.domain

import com.se114.recipeandmealplanner.core.model.Country
import java.text.Collator
import java.util.Locale

/** Đối chiếu tên nước của TheMealDB với mã ISO để có tên tiếng Việt và nhận ra quốc gia của người dùng. */
object CountryCatalog {

    private val VIETNAMESE = Locale("vi", "VN")

    /** Các nước mà TheMealDB viết khác tên chuẩn của hệ thống (hoặc tên hệ thống đổi theo phiên bản). */
    private val API_NAME_BY_CODE = mapOf(
        "AG" to "Antigua and Barbuda",
        "BA" to "Bosnia and Herzegovina",
        "CD" to "DR Congo",
        "CG" to "Republic of the Congo",
        "CI" to "Ivory Coast",
        "CV" to "Cape Verde",
        "CZ" to "Czechia",
        "HK" to "Hong Kong",
        "LC" to "Saint Lucia",
        "MK" to "North Macedonia",
        "MM" to "Myanmar",
        "PS" to "Palestine",
        "TR" to "Turkey",
        "TT" to "Trinidad and Tobago"
    )

    private val apiNameByCode: Map<String, String> by lazy {
        // Kosovo (XK) có mã được dùng rộng rãi nhưng không nằm trong danh sách ISO của Java.
        (Locale.getISOCountries().toList() + "XK").associateWith { code ->
            API_NAME_BY_CODE[code] ?: Locale("", code).getDisplayCountry(Locale.ENGLISH)
        }
    }

    private val codeByApiName: Map<String, String> by lazy {
        apiNameByCode.entries.associate { (code, name) -> name.lowercase(Locale.ROOT) to code }
    }

    fun codeOf(apiName: String): String? = codeByApiName[apiName.trim().lowercase(Locale.ROOT)]

    /** Nước không nhận ra thì hiển thị nguyên tên của TheMealDB. */
    fun fromApiName(apiName: String): Country {
        val displayName = codeOf(apiName)?.let { Locale("", it).getDisplayCountry(VIETNAMESE) }
        return Country(apiName, displayName?.takeIf(String::isNotBlank) ?: apiName)
    }

    /** @param code mã ISO 2 chữ cái, ví dụ "VN" (SIM thường trả về chữ thường). */
    fun fromCode(code: String?): Country? =
        apiNameByCode[code?.uppercase(Locale.ROOT)]?.let(::fromApiName)

    /** Quốc gia của người dùng đứng đầu, còn lại theo bảng chữ cái tiếng Việt. */
    fun sort(countries: List<Country>, home: Country?): List<Country> {
        val collator = Collator.getInstance(VIETNAMESE)
        return countries.distinctBy { it.apiName }.sortedWith(
            compareByDescending<Country> { it.apiName == home?.apiName }
                .thenComparing({ it.displayName }, collator)
        )
    }

    /** Tìm không phân biệt dấu và hoa thường: "nhat" hay "japan" đều ra Nhật Bản. */
    fun search(countries: List<Country>, query: String): List<Country> {
        val key = query.trim().withoutAccents()
        if (key.isEmpty()) return countries
        return countries.filter {
            it.displayName.withoutAccents().contains(key) || it.apiName.withoutAccents().contains(key)
        }
    }
}
