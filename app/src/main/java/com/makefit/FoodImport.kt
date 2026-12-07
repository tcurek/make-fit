package com.makefit

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

private val foodImportJson = Json {
    ignoreUnknownKeys = false
    isLenient = false
    allowSpecialFloatingPointValues = false
}

private const val MAX_FOOD_IMPORT_BYTES = 2 * 1024 * 1024

private val allowedFoodKeys = setOf(
    "name",
    "brand",
    "description",
    "tags",
    "basisUnit",
    "basisQuantity",
    "nutrition",
    "servings"
)

private val photoKeys = setOf("photos", "photo", "picture", "pictures", "image", "images")
private val nutritionKeys = setOf("calories", "protein", "carbs", "fat")
private val servingKeys = setOf("name", "basisAmount")

val FOOD_IMPORT_PROMPT_INSTRUCTIONS = """
You are generating a JSON array of foods that will be pasted directly into the Make Fit Android app's "Import foods" setting.

How this JSON will be used:
- Make Fit validates the entire JSON array before saving anything.
- Each item is added as a new food in the user's local food library.
- Importing is additive only: it never edits or deletes existing foods, and it does not include photos.

Output rules:
- Return ONLY a valid JSON array ([...]) with no markdown code fences, no comments, and no text before or after the JSON.
- Do NOT use null values. Omit optional fields or use "" for empty text and [] for empty arrays.
- Do NOT include "id", "photos", or "archived" fields.
- All numeric fields must be plain JSON numbers (not strings).

Schema for each object in the array:
- "name" (required string, 1–200 chars): Food title.
- "brand" (optional string, default ""): Brand name, if applicable.
- "description" (optional string, default ""): Short note (e.g., raw vs. cooked, flavor, label details).
- "tags" (optional array of non-empty strings, default []): Searchable tags.
- "basisUnit" (required non-empty string): Nutrition label serving unit. Prefer lowercase standard units: "g", "kg", "ml", "l", "cup", "tablespoon", "teaspoon", "oz", "lb", "serving", "small", "medium", "large", or a clear custom unit such as "egg", "slice", or "scoop".
- "basisQuantity" (required positive number): Amount of "basisUnit" that the nutrition values apply to (for example, 100 for per 100 g, or 1 for 1 slice).
- "nutrition" (required object): Nutrition for "basisQuantity" of "basisUnit". All four fields are required nonnegative numbers:
  - "calories" (kcal)
  - "protein" (grams)
  - "carbs" (grams)
  - "fat" (grams)
- "servings" (optional array, default []): Extra food-specific unit equivalents. Each object must have:
  - "name" (required unique string, 1–200 chars): Alternate unit name.
  - "basisAmount" (required positive number): How many "basisUnit"s equal 1 of this unit (for example, if basisUnit is "g" and 1 cup = 80 g, use {"name": "cup", "basisAmount": 80}).
  - Do not repeat "basisUnit" or duplicate serving names.
  - Weight units ("g", "kg", "oz", "lb") already convert between each other, and volume units ("ml", "l", "cup", "tablespoon", "teaspoon") already convert between each other. Do not add redundant equivalents in the same family, and define at most one weight equivalent and at most one volume equivalent per food.
  - "serving" is already built in as 1 × basisQuantity basisUnit, so you do not need to list "serving".

Example output:
[
  {
    "name": "Rolled Oats",
    "brand": "Quaker",
    "description": "Dry old-fashioned rolled oats",
    "tags": ["breakfast", "grain"],
    "basisUnit": "g",
    "basisQuantity": 100,
    "nutrition": {
      "calories": 389,
      "protein": 16.9,
      "carbs": 66.3,
      "fat": 6.9
    },
    "servings": [
      { "name": "cup", "basisAmount": 80 }
    ]
  },
  {
    "name": "Large Egg",
    "brand": "",
    "description": "One whole raw large egg",
    "tags": ["protein", "breakfast"],
    "basisUnit": "egg",
    "basisQuantity": 1,
    "nutrition": {
      "calories": 72,
      "protein": 6.3,
      "carbs": 0.4,
      "fat": 4.8
    },
    "servings": [
      { "name": "g", "basisAmount": 0.02 }
    ]
  }
]

Generate the JSON array for the following foods:
""".trimIndent()

fun parseFoodImportJson(text: String): List<Food> {
    val trimmed = text.trim()
    require(trimmed.isNotEmpty()) { "Paste a JSON array of foods to import." }
    require(trimmed.toByteArray(Charsets.UTF_8).size <= MAX_FOOD_IMPORT_BYTES) {
        "Food import exceeds the 2 MB safety limit."
    }
    val root = try {
        foodImportJson.parseToJsonElement(trimmed)
    } catch (e: SerializationException) {
        val reason = e.message?.substringBefore("\nJSON input:")?.trim()
        throw IllegalArgumentException(
            if (reason.isNullOrBlank()) "Invalid JSON format." else "Invalid JSON: $reason",
            e
        )
    }
    require(root is JsonArray) { "Expected a JSON array of foods (wrapped in [ and ])." }
    require(root.isNotEmpty()) { "JSON array is empty. Include at least one food." }
    return root.mapIndexed { index, element -> parseFoodItem(index, element) }
}

private fun parseFoodItem(index: Int, element: JsonElement): Food {
    val itemPrefix = "Food #${index + 1}"
    require(element is JsonObject) { "$itemPrefix must be a JSON object." }
    val rawName = (element["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotBlank() }
    val label = if (rawName != null) "$itemPrefix (\"$rawName\")" else itemPrefix

    element.keys.forEach { key ->
        when {
            key in photoKeys -> throw IllegalArgumentException("$label: Photos cannot be imported via JSON. Remove \"$key\".")
            key == "id" -> throw IllegalArgumentException("$label: Remove \"id\". Importing only adds new foods and cannot edit existing records.")
            key == "archived" -> throw IllegalArgumentException("$label: Remove \"archived\". Imported foods are always added as active library foods.")
            key !in allowedFoodKeys -> throw IllegalArgumentException("$label: Unknown field \"$key\".")
        }
    }

    val name = requireStringField(element, "name", label).trim()
    val brand = optionalStringField(element, "brand", label).trim()
    val description = optionalStringField(element, "description", label).trim()
    val tags = optionalTagsField(element, label)
    val basisUnit = requireStringField(element, "basisUnit", label).trim()
    require(basisUnit.isNotBlank() && basisUnit.length <= 200) {
        "$label: \"basisUnit\" must be 1–200 characters."
    }
    val basisQuantity = requireNumberField(element, "basisQuantity", label, positive = true)
    val nutrition = requireNutritionField(element, label)
    val servings = optionalServingsField(element, label)

    val food = Food(
        id = newId(),
        name = name,
        brand = brand,
        basisUnit = basisUnit,
        basisQuantity = basisQuantity,
        nutrition = nutrition,
        servings = servings,
        archived = false,
        description = description,
        tags = tags,
        photos = emptyList()
    )
    try {
        food.validate()
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("$label: ${e.message ?: "Invalid food."}", e)
    }
    return food
}

private fun requireStringField(obj: JsonObject, key: String, label: String): String {
    val value = obj[key] ?: throw IllegalArgumentException("$label: Missing required field \"$key\".")
    require(value is JsonPrimitive && value.isString) { "$label: \"$key\" must be a string." }
    return value.content
}

private fun optionalStringField(obj: JsonObject, key: String, label: String): String {
    val value = obj[key] ?: return ""
    require(value is JsonPrimitive && value.isString) { "$label: \"$key\" must be a string." }
    return value.content
}

private fun requireNumberField(obj: JsonObject, key: String, label: String, positive: Boolean): Double {
    val value = obj[key] ?: throw IllegalArgumentException("$label: Missing required field \"$key\".")
    require(value is JsonPrimitive && !value.isString && value !is JsonNull && value.booleanOrNull == null) {
        "$label: \"$key\" must be a number."
    }
    val parsed = value.doubleOrNull
    require(parsed != null && parsed.isFinite() && if (positive) parsed > 0 else parsed >= 0) {
        "$label: \"$key\" must be a finite ${if (positive) "positive" else "nonnegative"} number."
    }
    return parsed
}

private fun optionalTagsField(obj: JsonObject, label: String): List<String> {
    val value = obj["tags"] ?: return emptyList()
    require(value is JsonArray) { "$label: \"tags\" must be an array of strings." }
    return value.mapIndexed { i, item ->
        require(item is JsonPrimitive && item.isString) { "$label: Tag #${i + 1} must be a string." }
        val trimmed = item.content.trim()
        require(trimmed.isNotBlank()) { "$label: Tag #${i + 1} must not be blank." }
        trimmed
    }.distinct()
}

private fun requireNutritionField(obj: JsonObject, label: String): Nutrition {
    val value = obj["nutrition"] ?: throw IllegalArgumentException("$label: Missing required field \"nutrition\".")
    require(value is JsonObject) { "$label: \"nutrition\" must be a JSON object." }
    value.keys.forEach { key ->
        require(key in nutritionKeys) { "$label: Unknown nutrition field \"$key\"." }
    }
    return Nutrition(
        calories = requireNumberField(value, "calories", "$label nutrition", positive = false),
        protein = requireNumberField(value, "protein", "$label nutrition", positive = false),
        carbs = requireNumberField(value, "carbs", "$label nutrition", positive = false),
        fat = requireNumberField(value, "fat", "$label nutrition", positive = false)
    )
}

private fun optionalServingsField(obj: JsonObject, label: String): List<Serving> {
    val value = obj["servings"] ?: return emptyList()
    require(value is JsonArray) { "$label: \"servings\" must be an array." }
    return value.mapIndexed { i, item ->
        val servingLabel = "$label serving #${i + 1}"
        require(item is JsonObject) { "$servingLabel must be a JSON object." }
        item.keys.forEach { key ->
            require(key in servingKeys) { "$servingLabel: Unknown field \"$key\"." }
        }
        val name = requireStringField(item, "name", servingLabel).trim()
        val basisAmount = requireNumberField(item, "basisAmount", servingLabel, positive = true)
        Serving(name = name, basisAmount = basisAmount)
    }
}
