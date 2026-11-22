package com.makefit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

// Keep image bytes out of the Activity saved-state Bundle (five photos may exceed its Binder limit).
fun foodPhotoSaver(context: android.content.Context) = Saver<List<String>, String>(
    save = { photos ->
        File.createTempFile("food-draft-", ".json", context.cacheDir).apply {
            writeText(backupJson.encodeToString(photos))
        }.absolutePath
    },
    restore = { path -> runCatching { backupJson.decodeFromString<List<String>>(File(path).readText()) }.getOrNull() }
)

// Store compact images with the food, so backups remain self-contained and picker access is not needed later.
private fun encodePhoto(context: android.content.Context, uri: Uri): String {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "This photo could not be opened." }
    val options = BitmapFactory.Options().apply {
        inSampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize > 1280) inSampleSize *= 2
    }
    var bitmap = context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
        ?: error("This photo could not be opened.")
    return try {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri).use { ExifInterface(requireNotNull(it)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(270f); postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(270f)
            }
        }
        if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) { bitmap.recycle(); bitmap = rotated }
        }
        val bytes = ByteArrayOutputStream()
        // Bound each image so a five-photo food stays comfortably below SQLite's cursor window limit.
        do {
            bytes.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, bytes)
            if (bytes.size() <= 180_000) break
            val smaller = Bitmap.createScaledBitmap(bitmap, (bitmap.width * 0.75).toInt().coerceAtLeast(1), (bitmap.height * 0.75).toInt().coerceAtLeast(1), true)
            bitmap.recycle(); bitmap = smaller
        } while (true)
        Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
    } finally { bitmap.recycle() }
}

@Composable
fun FoodPhotos(photos: List<String>, onChange: (List<String>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentPhotos by rememberUpdatedState(photos)
    var choose by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    fun importPhotos(uris: List<Uri>, cleanup: Boolean = false) {
        if (uris.isEmpty()) return
        scope.launch {
            loading = true; error = null
            try {
                val encoded = withContext(Dispatchers.IO) { uris.take(5 - currentPhotos.size).map { encodePhoto(context, it) } }
                onChange((currentPhotos + encoded).take(5))
            } catch (e: Exception) { error = e.message ?: "Could not add photo. Please try again." }
            finally {
                if (cleanup) uris.forEach { runCatching { context.contentResolver.delete(it, null, null) } }
                loading = false
            }
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxOf(2, 5 - photos.size))) { importPhotos(it) }
    val singlePhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { importPhotos(listOf(it)) } }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        cameraUri?.let { value ->
            val uri = Uri.parse(value)
            if (success) importPhotos(listOf(uri), cleanup = true)
            else context.contentResolver.delete(uri, null, null)
        }
        cameraUri = null
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Photos (${photos.size}/5)", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            photos.forEachIndexed { index, photo ->
                Box(Modifier.size(112.dp)) {
                    val bitmap = remember(photo) { runCatching {
                        val bytes = Base64.decode(photo, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }.getOrNull() }
                    bitmap?.let { Image(it, "Food photo ${index + 1}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    FilledIconButton(onClick = { onChange(photos.filterIndexed { i, _ -> i != index }) }, enabled = !loading, modifier = Modifier.align(Alignment.TopEnd)) {
                        Icon(Icons.Outlined.Close, "Remove photo ${index + 1}")
                    }
                }
            }
            if (photos.size < 5) OutlinedCard(onClick = { choose = true }, enabled = !loading, modifier = Modifier.size(112.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (loading) CircularProgressIndicator(Modifier.size(28.dp))
                    else Icon(Icons.Outlined.CameraAlt, "Add food photo", Modifier.size(32.dp))
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (choose) AlertDialog(onDismissRequest = { choose = false }, title = { Text("Add photo") }, text = {
        Column {
            TextButton(onClick = {
                choose = false
                try {
                    val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    if (photos.size == 4) singlePhoto.launch(request) else gallery.launch(request)
                }
                catch (_: Exception) { error = "No photo picker is available on this device." }
            }) { Text("Choose from photos") }
            TextButton(onClick = {
                choose = false
                try {
                    val folder = File(context.cacheDir, "food-photos").apply { mkdirs() }
                    val file = File.createTempFile("capture-", ".jpg", folder)
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
                    cameraUri = uri.toString()
                    camera.launch(uri)
                } catch (_: Exception) { error = "No camera is available on this device." }
            }) { Text("Take photo") }
        }
    }, confirmButton = { TextButton(onClick = { choose = false }) { Text("Cancel") } })
}
