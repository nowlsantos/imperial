package com.nowlsantos.imperial.utils

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.nowlsantos.imperial.platform.PlatformLock
import com.nowlsantos.imperial.platform.decodeSampledImageBitmap
import com.nowlsantos.imperial.platform.ioDispatcher
import com.nowlsantos.imperial.platform.platformSynchronized
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.allDrawableResources
import com.nowlsantos.imperial.resources.services_icon
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.rememberResourceEnvironment

private const val MAX_CACHED_PHOTO_COUNT = 24
private const val MAX_CACHED_PHOTO_BYTES = 16L * 1024L * 1024L // 16 MB pixel budget
private val photoBitmapCacheLock = PlatformLock()
private val photoBitmapCache = LinkedHashMap<String, CachedPhotoEntry>()
private var cachedPhotoBytes = 0L

private data class CachedPhotoEntry(
    val bitmap: ImageBitmap,
    val sizeBytes: Long
)

private fun estimateBitmapBytes(bitmap: ImageBitmap): Long =
    (bitmap.width.toLong() * bitmap.height.toLong() * 4L).coerceAtLeast(1L)

private fun getCachedPhotoBitmap(key: String): ImageBitmap? =
    platformSynchronized(photoBitmapCacheLock) {
        photoBitmapCache.remove(key)?.also { photoBitmapCache[key] = it }?.bitmap
    }

private fun putCachedPhotoBitmap(key: String, bitmap: ImageBitmap) {
    val entryBytes = estimateBitmapBytes(bitmap)
    platformSynchronized(photoBitmapCacheLock) {
        photoBitmapCache.remove(key)?.let { removed ->
            cachedPhotoBytes = (cachedPhotoBytes - removed.sizeBytes).coerceAtLeast(0L)
        }
        photoBitmapCache[key] = CachedPhotoEntry(bitmap, entryBytes)
        cachedPhotoBytes += entryBytes
        while (photoBitmapCache.size > MAX_CACHED_PHOTO_COUNT ||
            (cachedPhotoBytes > MAX_CACHED_PHOTO_BYTES && photoBitmapCache.size > 1)
        ) {
            val eldestKey = photoBitmapCache.keys.firstOrNull() ?: break
            val removed = photoBitmapCache.remove(eldestKey) ?: break
            cachedPhotoBytes = (cachedPhotoBytes - removed.sizeBytes).coerceAtLeast(0L)
        }
    }
}

/**
 * Releases cached decoded photo bitmaps (e.g. from Android's onTrimMemory / onLowMemory callbacks).
 */
fun clearPhotoBitmapCache() {
    platformSynchronized(photoBitmapCacheLock) {
        photoBitmapCache.clear()
        cachedPhotoBytes = 0L
    }
}

/**
 * Decodes full-bleed photo drawables asynchronously on [ioDispatcher] with downsampling
 * and a byte-budgeted in-memory LRU cache so screen slide transitions never stall on main-thread JPG decoding.
 */
@Composable
fun rememberAsyncPhotoBitmap(
    resource: DrawableResource,
    maxDimensionPx: Int = 720
): ImageBitmap? {
    val environment = rememberResourceEnvironment()
    val cacheKey = remember(resource, maxDimensionPx) { "$resource@$maxDimensionPx" }
    var bitmap by remember(cacheKey) { mutableStateOf(getCachedPhotoBitmap(cacheKey)) }

    LaunchedEffect(cacheKey) {
        if (bitmap != null) return@LaunchedEffect
        val decoded = withContext(ioDispatcher) {
            runCatching {
                val bytes = getDrawableResourceBytes(environment, resource)
                decodeSampledImageBitmap(bytes, maxDimensionPx)
            }.getOrNull()
        }
        if (decoded != null) {
            putCachedPhotoBitmap(cacheKey, decoded)
            bitmap = decoded
        }
    }

    return bitmap
}

/**
 * PRODUCTION IMAGE & ICON LOADER UTILITY (KMP)
 * Supports String asset names ("dining_hero") and Compose Multiplatform DrawableResource references.
 */

// 1. Dynamic Asset Name Loader (From DocumentNode.imageAsset)
@Composable
fun LoadImage(
    modifier: Modifier = Modifier,
    assetName: String?,
    description: String = "",
    contentScale: ContentScale = ContentScale.Crop
) {
    val exactPhoto = remember(assetName) { resolveExactPhotoDrawable(assetName) }
    if (exactPhoto != null) {
        val decoded = rememberAsyncPhotoBitmap(exactPhoto, maxDimensionPx = 960)
        if (decoded != null) {
            Image(
                bitmap = decoded,
                contentScale = contentScale,
                contentDescription = description,
                modifier = modifier.fillMaxSize()
            )
        }
        return
    }

    val resource = remember(assetName) {
        if (!assetName.isNullOrBlank()) {
            Res.allDrawableResources[assetName.lowercase().trim().replace(" ", "_").replace("-", "_")]
                ?: Res.drawable.services_icon
        } else {
            Res.drawable.services_icon
        }
    }

    LoadImage(
        imageID = resource,
        description = description,
        modifier = modifier,
        contentScale = contentScale
    )
}

// 2. DrawableResource Loader
@Composable
fun LoadImage(
    modifier: Modifier = Modifier,
    imageID: DrawableResource?,
    description: String = "",
    contentScale: ContentScale = ContentScale.Crop
) {
    Image(
        painter = painterResource(imageID ?: Res.drawable.services_icon),
        contentScale = contentScale,
        contentDescription = description,
        modifier = modifier.fillMaxSize()
    )
}
