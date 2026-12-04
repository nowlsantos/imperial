package com.nowlsantos.imperial.utils

import androidx.compose.runtime.Composable
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.allDrawableResources
import com.nowlsantos.imperial.resources.media_icon
import com.nowlsantos.imperial.resources.media_movie_icon
import com.nowlsantos.imperial.resources.media_radio_icon
import com.nowlsantos.imperial.resources.media_tv_icon
import com.nowlsantos.imperial.resources.radio_default
import com.nowlsantos.imperial.resources.services_icon
import com.nowlsantos.common.DocumentNode
import org.jetbrains.compose.resources.DrawableResource

/**
 * PURE DYNAMIC RESOURCE RESOLVER (KMP)
 * Automatically resolves any PNG in composeResources/drawable/ matching the candidate string name.
 * Converts "Dining Icon" -> "dining_icon", "In-Room Dining Ordering" -> "in_room_dining_ordering", etc.
 */
fun resolveDrawableByName(name: String?): DrawableResource {
    if (name.isNullOrBlank()) return Res.drawable.services_icon

    // 1. Convert string to snake_case: "Room Controls" -> "room_controls"
    val cleanName = name.lowercase().trim().replace(" ", "_").replace("-", "_")
    Res.allDrawableResources[cleanName]?.let { return it }

    // 2. Try with "_icon" suffix: "dining" -> "dining_icon"
    if (!cleanName.endsWith("_icon")) {
        Res.allDrawableResources["${cleanName}_icon"]?.let { return it }
    }

    // Default fallback image if no PNG file exists in composeResources/drawable/
    return Res.drawable.services_icon
}

/**
 * PURE DYNAMIC CARD ASSET RESOLVER (COMPOSABLE)
 * Priority resolution: node.iconName -> node.imageAsset -> node.name
 */
@Composable
fun getCardImageResource(node: DocumentNode): DrawableResource {
    val candidates = listOfNotNull(node.iconName, node.imageAsset, node.name)

    for (candidate in candidates) {
        val res = resolveDrawableByName(candidate)
        if (res != Res.drawable.services_icon) {
            return res
        }
    }

    return Res.drawable.services_icon
}

/**
 * EXACT BANNER PHOTO RESOLVER
 * Resolves full-bleed photo assets from node.imageAsset without falling back to _icon assets.
 */
fun resolveExactPhotoDrawable(imageAsset: String?): DrawableResource? {
    if (imageAsset.isNullOrBlank()) return null
    val cleanName = imageAsset.lowercase().trim().replace(" ", "_").replace("-", "_")
    if (cleanName.endsWith("_icon")) return null
    return Res.allDrawableResources[cleanName]
}

/**
 * HIGH-SPEED DYNAMIC MEDIA DRAWABLE RESOLVER (COMPOSABLE)
 * Resolves channel/movie/radio artwork directly from Res.allDrawableResources with O(1) lookup.
 */
@Composable
fun getMediaDrawable(imageKey: String?, categoryName: String = ""): DrawableResource {
    if (imageKey.isNullOrBlank()) {
        return if (categoryName.equals("Radio", ignoreCase = true)) {
            Res.drawable.radio_default
        } else {
            Res.drawable.media_icon
        }
    }

    val cleanKey = imageKey.lowercase().trim().replace(" ", "_").replace("-", "_")
    Res.allDrawableResources[cleanKey]?.let { return it }
    if (!cleanKey.endsWith("_icon")) {
        Res.allDrawableResources["${cleanKey}_icon"]?.let { return it }
    }

    return when {
        categoryName.equals("Radio", ignoreCase = true) || cleanKey.contains("radio") -> Res.drawable.media_radio_icon
        categoryName.equals("Movies", ignoreCase = true) || cleanKey.contains("movie") -> Res.drawable.media_movie_icon
        categoryName.equals("TV", ignoreCase = true) || cleanKey.contains("tv") -> Res.drawable.media_tv_icon
        else -> Res.drawable.media_icon
    }
}
