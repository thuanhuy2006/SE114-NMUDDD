package com.se114.recipeandmealplanner.core.translation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CookingTextTest {

    @Test
    fun prepare_rewritesCookingTermsThatTranslateBadly() {
        val cases = mapOf(
            "Tip the beef stock into a pan." to "Put the beef broth into a pan.",
            "Season with ½ tsp salt for 15 mins" to "Add 1/2 teaspoons salt for 15 minutes",
            "Add 1½ tbsp soy." to "Add 1 1/2 tablespoons soy sauce.",
            "Bring the stock to the boil" to "Boil the broth",
            "Cook the noodles, then drain." to "Cook the noodles, then pour out the water.",
            "Serve with rice." to "Eat with rice.",
            "Remove with a slotted spoon and set aside." to "Remove with a slotted spoon and put it aside.",
            "Heat oven to 200C/fan 180C/gas 6." to
                "Heat the oven to 200 degrees C (180 degrees C with fan).",
            "Cook until tender." to "Cook until soft."
        )
        cases.forEach { (english, expected) -> assertEquals(expected, CookingText.prepare(english)) }
    }

    @Test
    fun polish_fixesWrongWords_onlyWhenTheSourceTalksAboutThem() {
        assertEquals("Vắt chanh", CookingText.polish("Squeeze the lime", "vắt vôi"))
        assertEquals("Ăn với miếng chanh", CookingText.polish("Eat with the lime wedges", "Ăn với nêm chanh"))
        assertEquals(
            "Lấy ra thịt heo",
            CookingText.polish("Remove the pork", "Loại bỏ thịt lợn")
        )
        assertEquals("Thêm nước mắm", CookingText.polish("Add fish sauce", "Thêm nước sốt cá"))
        assertEquals("Thêm nước dùng", CookingText.polish("Add the broth", "Thêm cổ phiếu"))
        assertEquals("Vôi", CookingText.polish("Calcium", "Vôi"))
    }

    @Test
    fun splitSentences_keepsAbbreviationsAndDecimalsTogether() {
        assertEquals(
            listOf("Add 1.5 cups.", "Mix well!", "Serve"),
            CookingText.splitSentences("Add 1.5 cups. Mix well!  Serve")
        )
    }

    @Test
    fun hasSameNumbers_detectsLostOrChangedQuantities() {
        assertTrue(CookingText.hasSameNumbers("3-5 minutes, 1/2 cup", "1/2 cốc trong 3-5 phút"))
        assertTrue(CookingText.hasSameNumbers("1.5 l", "1,5 lít"))
        assertFalse(CookingText.hasSameNumbers("1/2 teaspoon salt", "muỗng cà phê muối"))
        assertFalse(CookingText.hasSameNumbers("350 degrees", "3 350 độ"))
    }

    @Test
    fun glossary_translatesCommonIngredients_ignoringCaseAndPlural() {
        assertEquals("Chanh xanh", CookingGlossary.ingredient("Lime"))
        assertEquals("Hành lá", CookingGlossary.ingredient("spring onions"))
        assertEquals("Cà rốt", CookingGlossary.ingredient("Carrot"))
        assertEquals("Thịt heo xay", CookingGlossary.ingredient("Ground Pork"))
        assertEquals("Dầu đậu phộng", CookingGlossary.ingredient("Ground Nut Oil"))
        assertNull(CookingGlossary.ingredient("Unobtainium"))
    }

    @Test
    fun glossary_translatesMeasures_andNeverTouchesNumbers() {
        val cases = mapOf(
            "1 tbsp" to "1 muỗng canh",
            "2 tsp" to "2 muỗng cà phê",
            "1 ½ tbsp" to "1 ½ muỗng canh",
            "2 cloves minced" to "2 tép băm nhỏ",
            "100g" to "100g",
            "To taste" to "vừa ăn",
            "Handful" to "một nắm",
            "3/4 cup" to "3/4 cốc",
            "1 Large Chopped" to "1 cỡ lớn, cắt nhỏ",
            "2 zorbs" to "2 zorbs",
            "" to ""
        )
        cases.forEach { (english, expected) -> assertEquals(expected, CookingGlossary.measure(english)) }
    }

    @Test
    fun glossary_translatesCategories() {
        assertEquals("Hải sản", CookingGlossary.category("Seafood"))
        assertEquals("Mystery", CookingGlossary.category("Mystery"))
    }
}
