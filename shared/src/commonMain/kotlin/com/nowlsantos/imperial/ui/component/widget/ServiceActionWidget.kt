package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DoNotDisturb
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.presentation.ActionStatus
import com.nowlsantos.imperial.presentation.ServiceSubtitleType
import com.nowlsantos.imperial.presentation.SystemStateKey
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.guests_datetime_format
import com.nowlsantos.imperial.resources.room_makeup_title
import com.nowlsantos.imperial.resources.status_available
import com.nowlsantos.imperial.resources.status_confirmed
import com.nowlsantos.imperial.resources.status_priority_dispatch
import com.nowlsantos.imperial.resources.status_reserved
import com.nowlsantos.imperial.resources.status_scheduled
import com.nowlsantos.imperial.resources.status_spa_reserved
import com.nowlsantos.imperial.resources.table_reservation_subtitle_format
import com.nowlsantos.imperial.resources.transport_subtitle_format
import com.nowlsantos.imperial.resources.valet_box_pickup_format
import com.nowlsantos.imperial.resources.valet_default_shoe_shine
import com.nowlsantos.imperial.resources.vehicle_status_format
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val ICON_CONTAINER_SIZE = 180.dp
private val ICON_CONTAINER_CORNER = 24.dp
private val ICON_SIZE = 72.dp
private val STATUS_BADGE_CORNER = 8.dp
private val STATUS_BADGE_BORDER_WIDTH = 1.dp

private fun resolveServiceActionIcon(iconType: String): ImageVector = when {
    iconType.contains("SPA", ignoreCase = true) ||
        iconType.contains("MASSAGE", ignoreCase = true) ||
        iconType.contains("FACIAL", ignoreCase = true) ||
        iconType.contains("WELLNESS", ignoreCase = true) -> Icons.Default.Spa
    iconType.contains("SHOPPING", ignoreCase = true) ||
        iconType.contains("SHOP", ignoreCase = true) ||
        iconType.contains("BOUTIQUE", ignoreCase = true) -> Icons.Default.ShoppingBag
    iconType.contains("CAR", ignoreCase = true) ||
        iconType.contains("TRANSPORT", ignoreCase = true) -> Icons.Default.DirectionsCar
    iconType.contains("HOUSEKEEPING", ignoreCase = true) -> Icons.Default.CleaningServices
    iconType.contains("MESSAGE", ignoreCase = true) ||
        iconType.contains("NOTIFICATION", ignoreCase = true) -> Icons.Default.Notifications
    iconType.contains("RESTAURANT", ignoreCase = true) ||
        iconType.contains("TABLE", ignoreCase = true) -> Icons.Default.Restaurant
    iconType.contains("ACADEMY", ignoreCase = true) ||
        iconType.contains("TOUR", ignoreCase = true) -> Icons.Default.Explore
    iconType.contains("SCENE", ignoreCase = true) -> Icons.Default.WbSunny
    iconType.contains("PENCHAT", ignoreCase = true) -> Icons.AutoMirrored.Filled.Chat
    iconType.contains("DND", ignoreCase = true) -> Icons.Default.DoNotDisturb
    else -> Icons.Default.Star
}

/**
 * Resolves structured [actionParams] into localized UI subtitle and status strings from strings.xml.
 */
@Composable
internal fun resolveServiceActionDisplay(
    actionParams: Map<String, String>?,
    fallbackSubtitle: String
): Pair<String, String> {
    val arg1 = actionParams?.get(SystemStateKey.SUBTITLE_ARG_1.key).orEmpty()
    val arg2 = actionParams?.get(SystemStateKey.SUBTITLE_ARG_2.key).orEmpty()
    val subtitle = when (actionParams?.get(SystemStateKey.SUBTITLE_TYPE.key)) {
        ServiceSubtitleType.HOUSEKEEPING_DEFAULT.value -> stringResource(Res.string.room_makeup_title)
        ServiceSubtitleType.VALET_BOX_PICKUP.value -> stringResource(
            Res.string.valet_box_pickup_format,
            arg1.ifBlank { stringResource(Res.string.valet_default_shoe_shine) }
        )
        ServiceSubtitleType.GUESTS_DATETIME.value -> stringResource(Res.string.guests_datetime_format, arg1, arg2)
        ServiceSubtitleType.TRANSPORT.value -> stringResource(Res.string.transport_subtitle_format, arg1, arg2)
        ServiceSubtitleType.TABLE_RESERVATION.value -> stringResource(Res.string.table_reservation_subtitle_format, arg1, arg2)
        else -> actionParams?.get(SystemStateKey.SUBTITLE.key) ?: fallbackSubtitle
    }

    val vehicle = actionParams?.get(SystemStateKey.STATUS_VEHICLE.key)
    val rawStatus = actionParams?.get(SystemStateKey.STATUS.key)
    val status = when {
        !vehicle.isNullOrBlank() -> stringResource(Res.string.vehicle_status_format, vehicle)
        rawStatus == ActionStatus.CONFIRMED.value -> stringResource(Res.string.status_confirmed)
        rawStatus == ActionStatus.SCHEDULED.value -> stringResource(Res.string.status_scheduled)
        rawStatus == ActionStatus.RESERVED.value -> stringResource(Res.string.status_reserved)
        rawStatus == ActionStatus.SPA_RESERVED.value -> stringResource(Res.string.status_spa_reserved)
        rawStatus == ActionStatus.PRIORITY_DISPATCH.value -> stringResource(Res.string.status_priority_dispatch)
        !rawStatus.isNullOrBlank() -> rawStatus
        else -> stringResource(Res.string.status_available)
    }

    return subtitle to status
}

/**
 * SERVICE ACTION WIDGET
 * Action card for Spa, Shopping, Transport, Table reservations, Pen Academy, and PenChat.
 */
@Composable
fun ServiceActionWidget(
    title: String,
    subtitle: String?,
    status: String?,
    iconType: String = "SERVICE"
) {
    val colors = ImperialTheme.colors
    val cardSurfaceColor = colors.cardSurface
    val accentColor = colors.accentGoldBright
    val badgeBgColor = remember(accentColor) { accentColor.copy(alpha = 0.2f) }
    val badgeBorderColor = remember(accentColor) { accentColor.copy(alpha = 0.4f) }

    val icon = remember(iconType) { resolveServiceActionIcon(iconType) }
    val displayTitle = remember(title) { title.uppercase() }
    val displayStatus = remember(status) {
        if (!status.isNullOrBlank()) status.uppercase() else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(ICON_CONTAINER_SIZE)
                .drawWithCache {
                    val cornerRadius = CornerRadius(ICON_CONTAINER_CORNER.toPx())
                    onDrawBehind {
                        drawRoundRect(color = cardSurfaceColor, cornerRadius = cornerRadius)
                    }
                }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(ICON_SIZE),
                tint = accentColor
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = displayTitle,
            style = sfTypography.titleLarge,
            color = accentColor,
            letterSpacing = 2.sp
        )

        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = sfTypography.bodyLarge,
                color = colors.textPrimary
            )
        }

        if (displayStatus != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .drawWithCache {
                        val cornerPx = STATUS_BADGE_CORNER.toPx()
                        val fillRadius = CornerRadius(cornerPx)
                        val strokePx = STATUS_BADGE_BORDER_WIDTH.toPx()
                        val halfStroke = strokePx * 0.5f
                        val borderTopLeft = Offset(halfStroke, halfStroke)
                        val borderSize = Size(
                            width = (size.width - strokePx).coerceAtLeast(0f),
                            height = (size.height - strokePx).coerceAtLeast(0f)
                        )
                        val borderRadius = CornerRadius((cornerPx - halfStroke).coerceAtLeast(0f))
                        val borderStroke = Stroke(width = strokePx)

                        onDrawBehind {
                            drawRoundRect(color = badgeBgColor, cornerRadius = fillRadius)
                            drawRoundRect(
                                color = badgeBorderColor,
                                topLeft = borderTopLeft,
                                size = borderSize,
                                cornerRadius = borderRadius,
                                style = borderStroke
                            )
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = displayStatus,
                    style = sfTypography.labelMedium,
                    color = accentColor
                )
            }
        }
    }
}
