package com.se114.recipeandmealplanner.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class IngredientQuantityTest {

    private fun assertParsed(measure: String, quantity: Double, unit: String = "", note: String = "") {
        val parsed = parseMeasure(measure)
        assertEquals("Số lượng của \"$measure\"", quantity, parsed.quantity, 0.0001)
        assertEquals("Đơn vị của \"$measure\"", unit, parsed.unit)
        assertEquals("Ghi chú của \"$measure\"", note, parsed.note)
    }

    @Test
    fun wholeAndDecimalNumbers_becomeQuantity() {
        assertParsed("2", 2.0)
        assertParsed(" 100g ", 100.0, "g")
        assertParsed("8 thin slices", 8.0, "thin slices")
        assertParsed("1.5 kg", 1.5, "kg")
        assertParsed("1,5 kg", 1.5, "kg")
        assertParsed("1,000g", 1000.0, "g")
    }

    @Test
    fun fractions_becomeQuantity() {
        assertParsed("3/4 cup", 0.75, "cup")
        assertParsed("1 1/2 cups", 1.5, "cups")
        assertParsed("½ tsp", 0.5, "tsp")
        assertParsed("1½ tsp", 1.5, "tsp")
        assertParsed("1 ½ tsp", 1.5, "tsp")
        assertParsed("1⁄2 tsp", 0.5, "tsp")
    }

    @Test
    fun restOfTheMeasure_isKeptAsUnit() {
        assertParsed("1 (12 oz.)", 1.0, "(12 oz.)")
        assertParsed("25g/1oz", 25.0, "g/1oz")
        assertParsed("2 x 400g tins", 2.0, "x 400g tins")
    }

    @Test
    fun measureWithoutUsableNumber_isKeptAsNote() {
        assertParsed("To taste", 1.0, note = "To taste")
        assertParsed("1-2 tbsp", 1.0, note = "1-2 tbsp")
        assertParsed("1 – 2 tbsp", 1.0, note = "1 – 2 tbsp")
        assertParsed("1/0 cup", 1.0, note = "1/0 cup")
        assertParsed("0", 1.0, note = "0")
    }

    @Test
    fun blankMeasure_defaultsToOne() {
        assertParsed("   ", 1.0)
    }

    @Test
    fun formatQuantity_isShortAndNeverOverflows() {
        assertEquals("2", formatQuantity(2.0))
        assertEquals("100", formatQuantity(100.0))
        assertEquals("2.5", formatQuantity(2.5))
        assertEquals("0.33", formatQuantity(1.0 / 3))
        assertEquals("0.001", formatQuantity(0.001))
        assertEquals("3000000000", formatQuantity(3_000_000_000.0))
    }
}
