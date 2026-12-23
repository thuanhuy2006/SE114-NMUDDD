package com.se114.recipeandmealplanner.core.domain

import com.se114.recipeandmealplanner.core.model.Country
import com.se114.recipeandmealplanner.core.model.Recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CountryCatalogTest {

    @Test
    fun codeOfHomeCountry_givesApiNameAndVietnameseName() {
        assertEquals(Country("Vietnam", "Việt Nam"), CountryCatalog.fromCode("vn"))
        assertEquals(Country("Japan", "Nhật Bản"), CountryCatalog.fromCode("JP"))
        assertEquals("Turkey", CountryCatalog.fromCode("TR")?.apiName)
    }

    @Test
    fun unknownCode_givesNull() {
        listOf(null, "", "ZZ", "419", "VNM").forEach { assertNull(it, CountryCatalog.fromCode(it)) }
    }

    @Test
    fun everyCountryOfTheMealDb_isRecognised() {
        val unknown = API_NAMES.split('|').filter { CountryCatalog.codeOf(it) == null }
        assertEquals(emptyList<String>(), unknown)
    }

    @Test
    fun unrecognisedApiName_isShownAsIs() {
        assertEquals(Country("Atlantis", "Atlantis"), CountryCatalog.fromApiName("Atlantis"))
    }

    @Test
    fun sort_putsHomeFirst_thenVietnameseAlphabet() {
        val list = listOf("Vietnam", "Japan", "India", "Thailand").map(CountryCatalog::fromApiName)
        val sorted = CountryCatalog.sort(list, home = CountryCatalog.fromCode("VN"))
        assertEquals(listOf("Vietnam", "India", "Japan", "Thailand"), sorted.map { it.apiName })
    }

    @Test
    fun search_ignoresAccentsAndAlsoMatchesEnglishName() {
        val list = listOf("Vietnam", "Japan", "India", "Germany").map(CountryCatalog::fromApiName)
        fun find(query: String) = CountryCatalog.search(list, query).map { it.apiName }
        assertEquals(listOf("Japan"), find("nhat"))
        assertEquals(listOf("Japan"), find(" JAPAN "))
        assertEquals(listOf("India"), find("an do"))
        assertEquals(listOf("Germany"), find("duc"))
        assertEquals(4, find("").size)
    }

    @Test
    fun featuredFirst_movesKnownDishesUp_andKeepsEveryOtherDishInOrder() {
        fun meal(id: String) = Recipe(id, "Món $id", "", "", "", "", emptyList())
        val result = FeaturedMeals.featuredFirst("Vietnam", listOf("1", "52828", "2", "53238").map(::meal))
        assertEquals(listOf("53238", "52828", "1", "2"), result.map { it.idMeal })
        val other = listOf("9", "8").map(::meal)
        assertEquals(other, FeaturedMeals.featuredFirst("Uruguay", other))
    }

    private companion object {
        /** Toàn bộ strCountry của list.php?a=list (12/2026). */
        const val API_NAMES =
            "Afghanistan|Albania|Algeria|Andorra|Angola|Antigua and Barbuda|Argentina|Armenia|Aruba|Aus" +
            "tralia|Austria|Azerbaijan|Bahamas|Bahrain|Bangladesh|Barbados|Belarus|Belgium|Belize|Benin" +
            "|Bermuda|Bhutan|Bolivia|Bosnia and Herzegovina|Botswana|Brazil|Brunei|Bulgaria|Burkina Fas" +
            "o|Burundi|Cambodia|Cameroon|Canada|Cape Verde|Cayman Islands|Central African Republic|Chad" +
            "|Chile|China|Colombia|Costa Rica|Croatia|Cuba|Cyprus|Czechia|DR Congo|Denmark|Djibouti|Dom" +
            "inica|Dominican Republic|Ecuador|Egypt|El Salvador|Equatorial Guinea|Eritrea|Estonia|Ethio" +
            "pia|Faroe Islands|Fiji|Finland|France|Gabon|Gambia|Georgia|Germany|Ghana|Gibraltar|Greece|" +
            "Greenland|Grenada|Guadeloupe|Guam|Guatemala|Guernsey|Guinea|Guinea-Bissau|Guyana|Haiti|Hon" +
            "duras|Hong Kong|Hungary|Iceland|India|Indonesia|Iran|Iraq|Ireland|Israel|Italy|Ivory Coast" +
            "|Jamaica|Japan|Jersey|Jordan|Kazakhstan|Kenya|Kosovo|Kuwait|Kyrgyzstan|Laos|Latvia|Lebanon" +
            "|Lesotho|Liberia|Libya|Liechtenstein|Lithuania|Luxembourg|Madagascar|Malawi|Malaysia|Maldi" +
            "ves|Mali|Malta|Mauritius|Mexico|Moldova|Mongolia|Montenegro|Morocco|Mozambique|Myanmar|Nam" +
            "ibia|Nepal|Netherlands|New Zealand|Nicaragua|Niger|Nigeria|North Korea|North Macedonia|Nor" +
            "way|Oman|Pakistan|Palestine|Panama|Papua New Guinea|Paraguay|Peru|Philippines|Poland|Portu" +
            "gal|Puerto Rico|Qatar|Republic of the Congo|Romania|Russia|Rwanda|Saint Lucia|Samoa|San Ma" +
            "rino|Saudi Arabia|Senegal|Serbia|Seychelles|Sierra Leone|Singapore|Slovakia|Slovenia|Solom" +
            "on Islands|Somalia|South Africa|South Korea|South Sudan|Spain|Sri Lanka|Sudan|Suriname|Swe" +
            "den|Switzerland|Syria|Taiwan|Tajikistan|Tanzania|Thailand|Togo|Tonga|Trinidad and Tobago|T" +
            "unisia|Turkey|Turkmenistan|Tuvalu|Uganda|Ukraine|United Arab Emirates|United Kingdom|Unite" +
            "d States|Uruguay|Uzbekistan|Vanuatu|Venezuela|Vietnam|Yemen|Zambia|Zimbabwe"
    }
}
