package com.makefit

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class WeightAndPhotosTest {
    @Test fun poundsConvertWithoutChangingStoredKilograms() {
        assertEquals(100.0, WeightUnit.Lb.fromKg(45.359237), 0.000001)
        assertEquals(45.359237, WeightUnit.Lb.toKg(100.0), 0.000001)
        assertEquals(72.5, WeightUnit.Kg.fromKg(72.5), 0.0)
        assertEquals(72.5, WeightUnit.Lb.toKg(WeightUnit.Lb.fromKg(72.5)), 0.000001)
    }
    @Test fun photoLimitEnforced() {
        Food(name = "Oats", photos = List(5) { "photo" }).validate()
        assertThrows(IllegalArgumentException::class.java) { Food(name = "Oats", photos = List(6) { "photo" }).validate() }
    }
    @Test fun photosAndPreferredUnitsSurviveBackup() {
        val backup = Backup(foods = listOf(Food(name = "Oats", photos = listOf("image-data"))), profile = Profile(weightUnit = WeightUnit.Lb))
        assertEquals(backup, decodeBackup(backupJson.encodeToString(backup)))
    }
    @Test fun olderBackupsDefaultToKilogramsAndNoPhotos() {
        val old = """{"version":1,"foods":[{"name":"Oats"}],"entries":[],"exercises":[],"routines":[],"sessions":[],"weights":[],"profile":{}}"""
        val backup = decodeBackup(old)
        assertEquals(WeightUnit.Kg, backup.profile.weightUnit)
        assertTrue(backup.foods.single().photos.isEmpty())
    }
}
