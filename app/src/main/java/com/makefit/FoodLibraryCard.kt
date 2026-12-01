package com.makefit

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun LibraryFoodCard(food: Food, archived: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = cardBorder()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FoodSnapshot(food.photos.firstOrNull(), food.name)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(food.name, style = MaterialTheme.typography.titleMedium)
                    if (food.brand.isNotBlank()) Text(food.brand, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (archived) StatusPill("Archived")
                }
            }
            content()
        }
    }
}

// Called only by composed lazy-list cards. Decode a thumbnail off the UI thread,
// not all full-size library photos at once, and cancel delivery when a card leaves composition.
@Composable
private fun FoodSnapshot(photo: String?, name: String) {
    val targetPixels = with(LocalDensity.current) { 88.dp.roundToPx() }
    val bitmap by key(photo, targetPixels) {
        produceState<ImageBitmap?>(initialValue = null, photo, targetPixels) {
            if (photo != null) value = withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = Base64.decode(photo, Base64.DEFAULT)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = 1
                        while (minOf(bounds.outWidth, bounds.outHeight) / (inSampleSize * 2) >= targetPixels) inSampleSize *= 2
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    Surface(
        modifier = Modifier.size(88.dp).clip(RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            bitmap?.let {
                Image(it, contentDescription = "Photo of $name", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } ?: Icon(
                Icons.Outlined.Restaurant,
                contentDescription = "No photo for $name",
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
