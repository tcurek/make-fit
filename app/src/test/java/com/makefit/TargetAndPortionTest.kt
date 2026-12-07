package com.makefit

import org.junit.Assert.*
import org.junit.Test

class TargetAndPortionTest {
    @Test fun targetsTruncateRatherThanRound() {
        assertEquals("1999", 1999.999999.wholeTarget())
        assertEquals("70", 70.999999.wholeTarget())
        assertEquals("125", 125.0.wholeTarget())
        assertEquals("0", 0.5.wholeTarget())
    }

    @Test fun nutritionValuesRoundToOneDecimalPlace() {
        assertEquals("0", 0.0.prettyNutrition())
        assertEquals("0", (-0.0).prettyNutrition())
        assertEquals("0", 0.04.prettyNutrition())
        assertEquals("0.1", 0.05.prettyNutrition())
        assertEquals("12.3", 12.34.prettyNutrition())
        assertEquals("12.4", 12.35.prettyNutrition())
        assertEquals("33.3", (100.0 / 3.0).prettyNutrition())
        assertEquals("16.7", (50.0 / 3.0).prettyNutrition())
        assertEquals("200", 199.96.prettyNutrition())
        assertEquals("1500", 1500.0.prettyNutrition())
    }

    @Test fun portionsAcceptWholeAndUpToTwoDecimalPlaces() {
        listOf("1", "5", ".5", "1.5", "1.25", "0.01").forEach {
            assertTrue(it, isPortionInput(it))
            assertTrue(number(it, "Portion", true) > 0)
        }
        listOf("1.234", ".555", "-1", "abc", "1..2", "1e2").forEach {
            assertFalse(it, isPortionInput(it))
        }
        listOf("", ".", "1.").forEach { assertTrue(it, isPortionInput(it)) }
    }

    @Test fun customPortionsScaleTheLabelServing() {
        val food = Food(name = "Oats", basisQuantity = 100.0, nutrition = Nutrition(calories = 200.0))
        listOf(1.0, 5.0, 0.5, 1.5, 1.25).forEach { portions ->
            val quantity = portions * food.basisQuantity
            assertEquals(portions * 200, food.portion(quantity, food.basisUnit).calories, 0.000001)
            assertEquals(portions, food.quantityIn(quantity, food.basisUnit, "serving"), 0.000001)
        }
    }
}
