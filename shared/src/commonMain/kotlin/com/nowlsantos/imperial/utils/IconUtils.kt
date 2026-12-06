package com.nowlsantos.imperial.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ColorFilter
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.allDrawableResources
import com.nowlsantos.imperial.resources.concierge_recommends_icon
import com.nowlsantos.imperial.resources.controls_icon
import com.nowlsantos.imperial.resources.dining_icon
import com.nowlsantos.imperial.resources.dining_minibar_icon
import com.nowlsantos.imperial.resources.dining_ordering_icon
import com.nowlsantos.imperial.resources.dining_restaurants_bars_icon
import com.nowlsantos.imperial.resources.dining_tray_clearance_icon
import com.nowlsantos.imperial.resources.gs_airport_flight_icon
import com.nowlsantos.imperial.resources.guest_programmes_icon
import com.nowlsantos.imperial.resources.housekeeping_icon
import com.nowlsantos.imperial.resources.makeup_room_icon
import com.nowlsantos.imperial.resources.media_connect_device_icon
import com.nowlsantos.imperial.resources.media_games_icon
import com.nowlsantos.imperial.resources.media_icon
import com.nowlsantos.imperial.resources.media_movie_icon
import com.nowlsantos.imperial.resources.media_radio_icon
import com.nowlsantos.imperial.resources.media_tv_icon
import com.nowlsantos.imperial.resources.peninsula_london_logo
import com.nowlsantos.imperial.resources.press_reader_icon
import com.nowlsantos.imperial.resources.privacy_icon
import com.nowlsantos.imperial.resources.radio_default
import com.nowlsantos.imperial.resources.radio_icon
import com.nowlsantos.imperial.resources.room_connect_icon
import com.nowlsantos.imperial.resources.services_icon
import com.nowlsantos.imperial.resources.shopping_icon
import com.nowlsantos.imperial.resources.spa_etiquette_icon
import com.nowlsantos.imperial.resources.spa_icon
import com.nowlsantos.imperial.resources.spa_life_lived_icon
import com.nowlsantos.imperial.resources.spa_membership_icon
import com.nowlsantos.imperial.resources.spa_menu_icon
import com.nowlsantos.imperial.resources.spa_partners_icon
import com.nowlsantos.imperial.resources.spa_physical_icon
import com.nowlsantos.imperial.resources.top_language_icon
import com.nowlsantos.imperial.resources.top_message_icon
import com.nowlsantos.imperial.resources.top_myorders_icon
import com.nowlsantos.imperial.resources.top_penchat_icon
import com.nowlsantos.imperial.resources.tv_icon
import com.nowlsantos.imperial.resources.valet_2
import com.nowlsantos.imperial.resources.valet_icon
import com.nowlsantos.imperial.resources.weather_icon
import com.nowlsantos.imperial.ui.theme.ImperialColors
import org.jetbrains.compose.resources.DrawableResource

private val WHITE_MONOCHROME_ICONS: Set<DrawableResource> by lazy {
    setOf(
        Res.drawable.tv_icon,
        Res.drawable.valet_icon,
        Res.drawable.valet_2,
        Res.drawable.privacy_icon,
        Res.drawable.makeup_room_icon,
        Res.drawable.housekeeping_icon,
        Res.drawable.dining_ordering_icon,
        Res.drawable.guest_programmes_icon,
        Res.drawable.concierge_recommends_icon,
        Res.drawable.dining_restaurants_bars_icon,
        Res.drawable.dining_minibar_icon,
        Res.drawable.dining_tray_clearance_icon,
        Res.drawable.media_icon,
        Res.drawable.media_movie_icon,
        Res.drawable.media_radio_icon,
        Res.drawable.media_games_icon,
        Res.drawable.media_connect_device_icon,
        Res.drawable.radio_icon,
        Res.drawable.press_reader_icon,
        Res.drawable.room_connect_icon,
        Res.drawable.spa_menu_icon,
        Res.drawable.spa_etiquette_icon,
        Res.drawable.spa_membership_icon,
        Res.drawable.spa_physical_icon,
        Res.drawable.spa_life_lived_icon,
        Res.drawable.spa_partners_icon,
        Res.drawable.top_language_icon,
        Res.drawable.top_myorders_icon,
        Res.drawable.top_penchat_icon,
        Res.drawable.weather_icon
    )
}

private val GOLD_LINE_ICONS: Set<DrawableResource> by lazy {
    setOf(
        Res.drawable.controls_icon,
        Res.drawable.services_icon,
        Res.drawable.dining_icon,
        Res.drawable.spa_icon,
        Res.drawable.shopping_icon,
        Res.drawable.media_tv_icon,
        Res.drawable.top_message_icon,
        Res.drawable.peninsula_london_logo
    )
}

private val DARK_MONOCHROME_ICONS: Set<DrawableResource> by lazy {
    setOf(
        Res.drawable.gs_airport_flight_icon
    )
}

/**
 * Returns an adaptive ColorFilter so monochrome white/gold/black PNG icons remain legible
 * in both Dark and Light mode without modifying multi-tone icons or full-bleed photos.
 */
fun iconColorFilter(res: DrawableResource, colors: ImperialColors): ColorFilter? {
    return when {
        !colors.isDark && res in WHITE_MONOCHROME_ICONS -> ColorFilter.tint(colors.textPrimary)
        !colors.isDark && res in GOLD_LINE_ICONS -> ColorFilter.tint(colors.accentGold)
        colors.isDark && res in DARK_MONOCHROME_ICONS -> ColorFilter.tint(colors.textPrimary)
        else -> null
    }
}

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
