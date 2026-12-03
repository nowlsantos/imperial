package com.nowlsantos.imperial.utils

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.allDrawableResources
import com.nowlsantos.imperial.resources.services_icon
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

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

// 3. Icon Loader with Optional Tinting (From DocumentNode.iconName)
@Composable
fun LoadIconImage(
    modifier: Modifier = Modifier,
    iconName: String?,
    description: String = "",
    tint: Color? = null
) {
    val resource = remember(iconName) {
        if (!iconName.isNullOrBlank()) {
            Res.allDrawableResources[iconName.lowercase().trim().replace(" ", "_").replace("-", "_")]
                ?: Res.drawable.services_icon
        } else {
            Res.drawable.services_icon
        }
    }

    Image(
        painter = painterResource(resource),
        contentDescription = description,
        modifier = modifier,
        colorFilter = tint?.let { ColorFilter.tint(it) }
    )
}

// 4. Overload for DrawableResource Icon
@Composable
fun LoadIconImage(
    modifier: Modifier = Modifier,
    imageID: DrawableResource,
    description: String = "",
    tint: Color? = null
) {
    Image(
        painter = painterResource(imageID),
        contentDescription = description,
        modifier = modifier,
        colorFilter = tint?.let { ColorFilter.tint(it) }
    )
}
