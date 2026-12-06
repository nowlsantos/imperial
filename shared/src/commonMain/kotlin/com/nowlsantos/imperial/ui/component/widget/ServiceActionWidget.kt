package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val icon = when {
        iconType.uppercase().contains("SPA") || iconType.uppercase().contains("MASSAGE") || iconType.uppercase().contains("FACIAL") || iconType.uppercase().contains("WELLNESS")
            -> Icons.Default.Spa
        iconType.uppercase().contains("SHOPPING") || iconType.uppercase().contains("SHOP") || iconType.uppercase().contains("BOUTIQUE") -> Icons.Default.ShoppingBag
        iconType.uppercase().contains("CAR") || iconType.uppercase().contains("TRANSPORT") -> Icons.Default.DirectionsCar
        iconType.uppercase().contains("HOUSEKEEPING") -> Icons.Default.CleaningServices
        iconType.uppercase().contains("MESSAGE") || iconType.uppercase().contains("NOTIFICATION") -> Icons.Default.Notifications
        iconType.uppercase().contains("RESTAURANT") || iconType.uppercase().contains("TABLE") -> Icons.Default.Restaurant
        iconType.uppercase().contains("ACADEMY") || iconType.uppercase().contains("TOUR") -> Icons.Default.Explore
        iconType.uppercase().contains("SCENE") -> Icons.Default.WbSunny
        iconType.uppercase().contains("PENCHAT") -> Icons.AutoMirrored.Filled.Chat
        iconType.uppercase().contains("DND") -> Icons.Default.DoNotDisturb
        else -> Icons.Default.Star
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.cardSurface,
            modifier = Modifier.size(180.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(72.dp),
                    tint = colors.accentGoldBright
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = title.uppercase(),
            style = sfTypography.titleLarge,
            color = colors.accentGoldBright,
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

        if (!status.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colors.accentGoldBright.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, colors.accentGoldBright.copy(alpha = 0.4f))
            ) {
                Text(
                    text = status.uppercase(),
                    style = sfTypography.labelMedium,
                    color = colors.accentGoldBright,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}
