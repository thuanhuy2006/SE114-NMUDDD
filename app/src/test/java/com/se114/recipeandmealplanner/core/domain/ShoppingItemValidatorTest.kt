package com.se114.recipeandmealplanner.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingItemValidatorTest {

    @Test
    fun validate_blankName_returnsNameError() {
        val result = ShoppingItemValidator.validate("", "2")
        assertFalse(result.isValid)
        assertNotNull(result.nameError)
        assertNull(result.quantityError)
    }

    @Test
    fun validate_whitespaceName_returnsNameError() {
        val result = ShoppingItemValidator.validate("   ", "1")
        assertFalse(result.isValid)
        assertNotNull(result.nameError)
    }

    @Test
    fun validate_zeroOrNegativeQuantity_returnsQuantityError() {
        val zeroResult = ShoppingItemValidator.validate("Trứng gà", "0")
        assertFalse(zeroResult.isValid)
        assertNotNull(zeroResult.quantityError)

        val negativeResult = ShoppingItemValidator.validate("Trứng gà", "-3")
        assertFalse(negativeResult.isValid)
        assertNotNull(negativeResult.quantityError)
    }

    @Test
    fun validate_nonNumericQuantity_returnsQuantityError() {
        val result = ShoppingItemValidator.validate("Cà chua", "hai quả")
        assertFalse(result.isValid)
        assertNotNull(result.quantityError)
    }

    @Test
    fun validate_validIntegerAndDecimalWithDotOrComma_returnsValidResult() {
        val intResult = ShoppingItemValidator.validate(" Ức gà ", "500")
        assertTrue(intResult.isValid)
        assertNull(intResult.nameError)
        assertNull(intResult.quantityError)
        assertEquals(500.0, intResult.parsedQuantity!!, 0.001)

        val dotResult = ShoppingItemValidator.validate("Thịt bò", "1.5")
        assertTrue(dotResult.isValid)
        assertEquals(1.5, dotResult.parsedQuantity!!, 0.001)

        val commaResult = ShoppingItemValidator.validate("Đường", "2,5")
        assertTrue(commaResult.isValid)
        assertEquals(2.5, commaResult.parsedQuantity!!, 0.001)
    }
}
