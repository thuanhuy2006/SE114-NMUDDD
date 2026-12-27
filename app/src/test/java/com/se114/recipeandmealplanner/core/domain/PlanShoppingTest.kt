package com.se114.recipeandmealplanner.core.domain

import com.se114.recipeandmealplanner.core.model.IngredientMeasure
import com.se114.recipeandmealplanner.core.model.ShoppingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanShoppingTest {

    private fun dish(name: String, vararg items: Pair<String, String>, portion: Double = 1.0) =
        PlannedDish(
            name = name,
            ingredients = items.map { IngredientMeasure(it.first, it.second) },
            shownNames = items.map { it.first },
            portion = portion
        )

    private fun merge(vararg measures: String): List<String> =
        mergeIngredients(measures.mapIndexed { i, m -> dish("Món $i", "X" to m) }).map { it.amount() }

    private fun PlanShoppingLine.amount() =
        listOf(formatQuantity(quantity), unit, note).filter { it.isNotBlank() }.joinToString(" ")

    @Test
    fun sameIngredientInTwoDishes_isAddedUp_andRemembersBothDishes() {
        val lines = mergeIngredients(
            listOf(dish("Phở bò", "Hành tây" to "1"), dish("Bún chả", "hành tây " to "2 large"))
        )
        assertEquals(1, lines.size)
        assertEquals("Hành tây", lines[0].name)
        assertEquals("3", lines[0].amount())
        assertEquals(listOf("Phở bò", "Bún chả"), lines[0].dishes)
    }

    @Test
    fun weights_areConvertedToGrams_andKilograms() {
        assertEquals(listOf("654 g"), merge("200g", "1 lb"))
        assertEquals(listOf("1.2 kg"), merge("1 kg", "200 g/7oz"))
    }

    @Test
    fun volumes_keepTheSpoonWhenTheSame_andUseMillilitresWhenMixed() {
        assertEquals(listOf("3 muỗng canh"), merge("1 tbsp", "2 tablespoons chopped"))
        assertEquals(listOf("35 ml"), merge("2 tbs", "1 tsp"))
        assertEquals(listOf("1.5 lít"), merge("1 litre", "500ml"))
    }

    @Test
    fun cloves_addUpWhateverThePreparation() {
        assertEquals(listOf("6 tép"), merge("3 cloves minced", "1 clove peeled crushed", "2 chopped cloves"))
    }

    @Test
    fun differentKindsOfAmount_stayOnSeparateLines() {
        assertEquals(setOf("200 g", "1 cốc"), merge("200g", "1 cup").toSet())
    }

    @Test
    fun portion_scalesQuantities() {
        val lines = mergeIngredients(listOf(dish("A", "Trứng" to "3", "Bột" to "1/2 cup", portion = 2.0)))
        assertEquals(setOf("6", "1 cốc"), lines.map { it.amount() }.toSet())
    }

    @Test
    fun amountsWithoutANumber_becomeNotes_andDoNotAddABogusOne() {
        assertEquals(listOf("1 vừa ăn"), merge("To taste", "To taste"))
        // Có dòng đo được thì ghi chú nằm chung dòng đó, không tính thành 1 đơn vị.
        assertEquals(listOf("2 muỗng cà phê vừa ăn"), merge("2 tsp", "To taste"))
    }

    @Test
    fun rangesAndCompoundAmounts_areKeptAsWritten() {
        assertEquals(listOf("1 1-2 muỗng canh"), merge("1-2 tbsp"))
        val doubled = mergeIngredients(listOf(dish("A", "X" to "1 cup + 2 tbsp", portion = 2.0)))
        assertEquals(1.0, doubled.single().quantity, 0.0)
        assertTrue(doubled.single().note, doubled.single().note.endsWith("(×2)"))
    }

    @Test
    fun juiceOrZestOfAFruit_countsWholeFruit() {
        assertEquals(listOf("5.5"), merge("Juice of 2", "Zest and juice of 2", "1", "juice of 1/2"))
        assertEquals(listOf("2"), merge("Juice of 1", "Zest of one"))
    }

    @Test
    fun containerWithoutANumber_meansOne() {
        assertEquals(listOf("3 bó"), merge("Small bunch", "2 bunches"))
        assertEquals(listOf("1 một nhúm"), merge("Pinch", "Pinch"))
    }

    @Test
    fun sameRangeInTwoDishes_isShownTwice_soNothingIsMissed() {
        assertEquals(listOf("1 1-2 muỗng canh, 1-2 muỗng canh"), merge("1-2 tbsp", "1-2 tbsp"))
    }

    @Test
    fun repeatedThirds_doNotLeaveRoundingNoise() {
        assertEquals(1.0, mergeIngredients(List(3) { dish("A", "X" to "1/3") }).single().quantity, 0.0)
    }

    @Test
    fun blankIngredients_areSkipped_andNamesAreSortedInVietnameseOrder() {
        val lines = mergeIngredients(
            listOf(dish("A", "Ớt" to "1", " " to "2", "Đường" to "1", "Cà rốt" to "1", "Dầu" to "1"))
        )
        assertEquals(listOf("Cà rốt", "Dầu", "Đường", "Ớt"), lines.map { it.name })
    }

    private fun bought(name: String, quantity: Double, unit: String) =
        ShoppingItem(id = 1, name = name, quantity = quantity, unit = unit, isChecked = true)

    @Test
    fun bought_isSubtracted_evenAcrossUnits() {
        val lines = listOf(
            PlanShoppingLine("Bột", 1.2, "kg"),
            PlanShoppingLine("Trứng", 6.0),
            PlanShoppingLine("Sữa", 2.0, "cốc")
        )
        val left = subtractBought(
            lines,
            listOf(bought("bột", 200.0, "g"), bought("Trứng", 6.0, ""), bought("Sữa", 1.0, "lon"))
        )
        assertEquals(listOf("Bột 1 kg", "Sữa 2 cốc"), left.map { "${it.name} ${it.amount()}" })
    }

    @Test
    fun week_startsOnMonday_andHasAReadableLabel() {
        val monday = LocalDate.of(2026, 12, 21)
        assertEquals(monday, LocalDate.of(2026, 12, 27).startOfWeek())
        assertEquals(monday, monday.startOfWeek())
        assertEquals("Kế hoạch 21/12 – 27/12", planLabel(monday))
        assertEquals("Chủ Nhật", LocalDate.of(2026, 12, 27).weekdayName())
    }
}
