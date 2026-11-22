package com.makefit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class FoodUnitsTest {
    @Test fun standardUnitsIncludeServingAndProduceSizes() {
        assertTrue(standardUnits.containsAll(listOf("serving", "g", "kg", "ml", "l", "cup", "tablespoon", "teaspoon", "oz", "lb", "small", "medium", "large")))
    }

    @Test fun fractionalServingAndMeasurementSwitchKeepNutrition() {
        val food = Food(name = "Oats", nutrition = Nutrition(400.0, 12.0, 60.0, 8.0))
        assertEquals(food.nutrition * 0.75, food.portion(0.75, "serving"))
        assertEquals(75.0, food.quantityIn(0.75, "serving", "g"), 0.000001)
        assertEquals(0.075, food.quantityIn(0.75, "serving", "kg"), 0.000001)
        assertEquals(0.75, food.quantityIn(75.0, "g", "serving"), 0.000001)
        val entry = food.log(LocalDate.of(2026, 1, 1), "Lunch", 0.75, "serving")
        Backup(entries = listOf(entry)).validate()
        assertEquals(entry.nutrition, entry.resized(75.0, "g").nutrition)
        assertEquals("0.75", 0.75.pretty())
    }

    @Test fun cupAndSpoonConversionsUseUSCustomaryVolumes() {
        val food = Food(name = "Milk", basisUnit = "cup", basisQuantity = 1.0, nutrition = Nutrition(160.0))
        food.validate()
        assertEquals(236.5882365, food.quantityIn(1.0, "cup", "ml"), 0.000001)
        assertEquals(16.0, food.quantityIn(1.0, "cup", "tablespoon"), 0.000001)
        assertEquals(48.0, food.quantityIn(1.0, "cup", "teaspoon"), 0.000001)
        assertEquals(120.0, food.portion(36.0, "teaspoon").calories, 0.000001)
        assertFalse("g" in food.units())
    }

    @Test fun produceSizesUseOnlyExplicitFoodEquivalents() {
        val food = Food(name = "Apple", basisUnit = "medium", basisQuantity = 1.0,
            nutrition = Nutrition(95.0), servings = listOf(Serving("g", 1.0 / 180.0), Serving("small", 0.75), Serving("large", 1.25)))
        food.validate()
        assertEquals(135.0, food.quantityIn(1.0, "small", "g"), 0.000001)
        assertEquals(1.25, food.quantityIn(1.0, "large", "serving"), 0.000001)
        assertEquals(71.25, food.portion(0.75, "medium").calories, 0.000001)
        assertFalse("ml" in food.units())
        assertFalse("small" in Food(name = "Plain apple").units())
    }

    @Test fun legacyCupEquivalentsAndExplicitServingStillWork() {
        val milk = Food(name = "Milk", basisUnit = "ml", nutrition = Nutrition(60.0), servings = listOf(Serving("cup", 240.0)))
        milk.validate()
        assertEquals(240.0, milk.quantityIn(1.0, "cup", "ml"), 0.000001)
        assertEquals(600.0, milk.portion(1.0, "l").calories, 0.000001)
        assertEquals(16.0, milk.quantityIn(1.0, "cup", "tablespoon"), 0.000001)
        val food = Food(name = "Legacy", servings = listOf(Serving("serving", 30.0)))
        food.validate()
        assertEquals(22.5, food.quantityIn(0.75, "serving", "g"), 0.000001)
    }
}
