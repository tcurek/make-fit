package com.makefit

import org.junit.Assert.*
import org.junit.Test

class FoodImportTest {
    private fun assertRejected(json: String, expectedSubstring: String? = null) {
        val error = assertThrows(IllegalArgumentException::class.java) { parseFoodImportJson(json) }
        if (expectedSubstring != null) {
            assertTrue(
                "Expected error containing '$expectedSubstring', got '${error.message}'",
                error.message?.contains(expectedSubstring, ignoreCase = true) == true
            )
        }
    }

    @Test fun parsesFullAndMinimalFoodsWithoutPhotos() {
        val json = """
            [
              {
                "name": "  Rolled Oats  ",
                "brand": " Quaker ",
                "description": " Dry old-fashioned oats ",
                "tags": ["breakfast", " grain ", "breakfast"],
                "basisUnit": "g",
                "basisQuantity": 100,
                "nutrition": { "calories": 389, "protein": 16.9, "carbs": 66.3, "fat": 6.9 },
                "servings": [{ "name": "cup", "basisAmount": 80 }]
              },
              {
                "name": "Water",
                "basisUnit": "ml",
                "basisQuantity": 250,
                "nutrition": { "calories": 0, "protein": 0, "carbs": 0, "fat": 0 }
              }
            ]
        """.trimIndent()

        val foods = parseFoodImportJson(json)
        assertEquals(2, foods.size)
        assertNotEquals(foods[0].id, foods[1].id)

        val oats = foods[0]
        assertEquals("Rolled Oats", oats.name)
        assertEquals("Quaker", oats.brand)
        assertEquals("Dry old-fashioned oats", oats.description)
        assertEquals(listOf("breakfast", "grain"), oats.tags)
        assertEquals("g", oats.basisUnit)
        assertEquals(100.0, oats.basisQuantity, 0.0)
        assertEquals(Nutrition(389.0, 16.9, 66.3, 6.9), oats.nutrition)
        assertEquals(listOf(Serving("cup", 80.0)), oats.servings)
        assertFalse(oats.archived)
        assertTrue(oats.photos.isEmpty())
        assertEquals(oats.portion(80.0, "g"), oats.portion(1.0, "cup"))

        val water = foods[1]
        assertEquals("Water", water.name)
        assertEquals("", water.brand)
        assertEquals("", water.description)
        assertTrue(water.tags.isEmpty())
        assertTrue(water.servings.isEmpty())
        assertEquals(Nutrition(0.0, 0.0, 0.0, 0.0), water.nutrition)
        assertTrue(water.photos.isEmpty())
    }

    @Test fun promptInstructionsIncludeValidExampleJson() {
        assertTrue(FOOD_IMPORT_PROMPT_INSTRUCTIONS.contains("Import foods"))
        assertTrue(FOOD_IMPORT_PROMPT_INSTRUCTIONS.contains("additive"))
        val start = FOOD_IMPORT_PROMPT_INSTRUCTIONS.indexOf("[\n")
        val end = FOOD_IMPORT_PROMPT_INSTRUCTIONS.lastIndexOf(']')
        assertTrue("Prompt instructions should include an example JSON array", start >= 0 && end > start)
        val exampleJson = FOOD_IMPORT_PROMPT_INSTRUCTIONS.substring(start, end + 1)

        val foods = parseFoodImportJson(exampleJson)
        assertEquals(2, foods.size)
        assertEquals("Rolled Oats", foods[0].name)
        assertEquals("Large Egg", foods[1].name)
        assertEquals(72.0, foods[1].portion(50.0, "g").calories, 0.000001)
    }

    @Test fun generatesDistinctIdsEvenForIdenticalFoodEntries() {
        val json = """
            [
              {
                "name": "Banana",
                "basisUnit": "g",
                "basisQuantity": 100,
                "nutrition": { "calories": 89, "protein": 1.1, "carbs": 22.8, "fat": 0.3 }
              },
              {
                "name": "Banana",
                "basisUnit": "g",
                "basisQuantity": 100,
                "nutrition": { "calories": 89, "protein": 1.1, "carbs": 22.8, "fat": 0.3 }
              }
            ]
        """.trimIndent()
        val foods = parseFoodImportJson(json)
        assertEquals(2, foods.size)
        assertNotEquals(foods[0].id, foods[1].id)
    }

    @Test fun rejectsEmptyMalformedAndNonArrayInputs() {
        assertRejected("", "Paste a JSON array")
        assertRejected("   ", "Paste a JSON array")
        assertRejected("not json", "Invalid JSON")
        assertRejected("```json\n[]\n```", "Invalid JSON")
        assertRejected("""{"name":"Oats"}""", "JSON array")
        assertRejected("123", "JSON array")
        assertRejected("[]", "empty")
        assertRejected("""["Oats"]""", "JSON object")
        assertRejected("[null]", "JSON object")
    }

    @Test fun rejectsPhotosIdArchivedAndUnknownFields() {
        val base = """"name":"Oats","basisUnit":"g","basisQuantity":100,"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}"""
        assertRejected("""[{$base,"photos":["abc"]}]""", "Photos cannot be imported")
        assertRejected("""[{$base,"picture":"abc"}]""", "Photos cannot be imported")
        assertRejected("""[{$base,"id":"existing-id"}]""", "Remove \"id\"")
        assertRejected("""[{$base,"archived":true}]""", "Remove \"archived\"")
        assertRejected("""[{$base,"extra":1}]""", "Unknown field \"extra\"")
        assertRejected("""[{"name":"Oats","basisUnit":"g","basisQuantity":100,"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2,"sugar":5}}]""", "Unknown nutrition field \"sugar\"")
        assertRejected("""[{$base,"servings":[{"name":"cup","basisAmount":80,"extra":1}]}]""", "Unknown field \"extra\"")
    }

    @Test fun rejectsMissingFieldsWrongTypesAndInvalidNumbers() {
        assertRejected("""[{"basisUnit":"g","basisQuantity":100,"nutrition":{"calories":1,"protein":0,"carbs":0,"fat":0}}]""", "Missing required field \"name\"")
        assertRejected("""[{"name":"Oats","basisQuantity":100,"nutrition":{"calories":1,"protein":0,"carbs":0,"fat":0}}]""", "Missing required field \"basisUnit\"")
        assertRejected("""[{"name":"Oats","basisUnit":"g","nutrition":{"calories":1,"protein":0,"carbs":0,"fat":0}}]""", "Missing required field \"basisQuantity\"")
        assertRejected("""[{"name":"Oats","basisUnit":"g","basisQuantity":100}]""", "Missing required field \"nutrition\"")
        assertRejected("""[{"name":"Oats","basisUnit":"g","basisQuantity":100,"nutrition":{"calories":100,"protein":3,"carbs":20}}]""", "Missing required field \"fat\"")
        assertRejected("""[{"name":"Oats","basisUnit":"g","basisQuantity":"100","nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}}]""", "must be a number")
        assertRejected("""[{"name":"Oats","basisUnit":"g","basisQuantity":true,"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}}]""", "must be a number")
        assertRejected("""[{"name":"Oats","basisUnit":"g","basisQuantity":0,"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}}]""", "positive number")
        assertRejected("""[{"name":"Oats","basisUnit":"g","basisQuantity":-10,"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}}]""", "positive number")
        assertRejected("""[{"name":"Oats","basisUnit":"g","basisQuantity":1e999,"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}}]""", "positive number")
        assertRejected("""[{"name":"Oats","basisUnit":"g","basisQuantity":100,"nutrition":{"calories":-1,"protein":3,"carbs":20,"fat":2}}]""", "nonnegative number")
        assertRejected("""[{"name":"Oats","brand":null,"basisUnit":"g","basisQuantity":100,"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}}]""", "must be a string")
        assertRejected("""[{"name":"Oats","tags":"breakfast","basisUnit":"g","basisQuantity":100,"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}}]""", "array of strings")
        assertRejected("""[{"name":"Oats","tags":[" "],"basisUnit":"g","basisQuantity":100,"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}}]""", "must not be blank")
        assertRejected("""[{"name":" ","basisUnit":"g","basisQuantity":100,"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}}]""", "Enter a name")
    }

    @Test fun rejectsInvalidServingsAndReportsFailingItemNumber() {
        val json = """
            [
              {
                "name": "Valid Oats",
                "basisUnit": "g",
                "basisQuantity": 100,
                "nutrition": { "calories": 389, "protein": 16.9, "carbs": 66.3, "fat": 6.9 }
              },
              {
                "name": "Bad Milk",
                "basisUnit": "ml",
                "basisQuantity": 100,
                "nutrition": { "calories": 60, "protein": 3, "carbs": 5, "fat": 3 },
                "servings": [
                  { "name": "g", "basisAmount": 1.0 },
                  { "name": "oz", "basisAmount": 28.3 }
                ]
              }
            ]
        """.trimIndent()
        assertRejected(json, "Food #2 (\"Bad Milk\")")
    }
}
