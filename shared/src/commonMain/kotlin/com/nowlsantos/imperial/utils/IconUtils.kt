package com.nowlsantos.imperial.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.nowlsantos.imperial.resources.media_icon
import com.nowlsantos.imperial.resources.media_tv_icon
import com.nowlsantos.imperial.resources.press_reader_icon
import com.nowlsantos.imperial.resources.services_icon
import com.nowlsantos.imperial.resources.shopping_icon
import com.nowlsantos.imperial.resources.spa_etiquette_icon
import com.nowlsantos.imperial.resources.spa_icon
import com.nowlsantos.imperial.resources.spa_life_lived_icon
import com.nowlsantos.imperial.resources.spa_membership_icon
import com.nowlsantos.imperial.resources.spa_menu_icon
import com.nowlsantos.imperial.resources.spa_partners_icon
import com.nowlsantos.imperial.resources.spa_physical_icon
import com.nowlsantos.imperial.ui.theme.ImperialColors
import org.jetbrains.compose.resources.DrawableResource

private val WHITE_MONOCHROME_ICONS: Set<DrawableResource> by lazy {
    setOf(
        Res.drawable.housekeeping_icon,
        Res.drawable.dining_ordering_icon,
        Res.drawable.guest_programmes_icon,
        Res.drawable.concierge_recommends_icon,
        Res.drawable.dining_restaurants_bars_icon,
        Res.drawable.dining_minibar_icon,
        Res.drawable.dining_tray_clearance_icon,
        Res.drawable.media_icon,
        Res.drawable.press_reader_icon,
        Res.drawable.spa_menu_icon,
        Res.drawable.spa_etiquette_icon,
        Res.drawable.spa_membership_icon,
        Res.drawable.spa_physical_icon,
        Res.drawable.spa_life_lived_icon,
        Res.drawable.spa_partners_icon
    )
}

private val GOLD_LINE_ICONS: Set<DrawableResource> by lazy {
    setOf(
        Res.drawable.controls_icon,
        Res.drawable.services_icon,
        Res.drawable.dining_icon,
        Res.drawable.spa_icon,
        Res.drawable.shopping_icon,
        Res.drawable.media_tv_icon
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
 * PURE DYNAMIC CARD ASSET RESOLVER
 * Priority resolution: node.iconName -> node.imageAsset -> node.name
 */
fun resolveCardImageResource(node: DocumentNode): DrawableResource {
    node.iconName?.let { candidate ->
        val res = resolveDrawableByName(candidate)
        if (res != Res.drawable.services_icon) return res
    }
    node.imageAsset?.let { candidate ->
        val res = resolveDrawableByName(candidate)
        if (res != Res.drawable.services_icon) return res
    }
    val nameRes = resolveDrawableByName(node.name)
    if (nameRes != Res.drawable.services_icon) return nameRes

    return Res.drawable.services_icon
}

@Composable
fun getCardImageResource(node: DocumentNode): DrawableResource =
    remember(node.iconName, node.imageAsset, node.name) {
        resolveCardImageResource(node)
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
fun getMediaDrawable(imageKey: String?, categoryName: String = ""): DrawableResource =
    remember(imageKey, categoryName) {
        if (imageKey.isNullOrBlank()) {
            return@remember Res.drawable.media_icon
        }

        val cleanKey = imageKey.lowercase().trim().replace(" ", "_").replace("-", "_")
        Res.allDrawableResources[cleanKey]?.let { return@remember it }
        if (!cleanKey.endsWith("_icon")) {
            Res.allDrawableResources["${cleanKey}_icon"]?.let { return@remember it }
        }

        when {
            categoryName.equals("TV", ignoreCase = true) || cleanKey.contains("tv") -> Res.drawable.media_tv_icon
            else -> Res.drawable.media_icon
        }
    }
