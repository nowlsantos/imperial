package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.RoomService
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.close_label
import com.nowlsantos.imperial.resources.lang_code_ar
import com.nowlsantos.imperial.resources.lang_code_en
import com.nowlsantos.imperial.resources.lang_code_es
import com.nowlsantos.imperial.resources.lang_code_fr
import com.nowlsantos.imperial.resources.lang_code_ja
import com.nowlsantos.imperial.resources.lang_code_zh
import com.nowlsantos.imperial.resources.menu_back_to_main
import com.nowlsantos.imperial.resources.menu_dining
import com.nowlsantos.imperial.resources.menu_guest_services
import com.nowlsantos.imperial.resources.menu_language
import com.nowlsantos.imperial.resources.menu_messages
import com.nowlsantos.imperial.resources.menu_mode
import com.nowlsantos.imperial.resources.menu_mode_dark
import com.nowlsantos.imperial.resources.menu_mode_light
import com.nowlsantos.imperial.resources.menu_my_orders
import com.nowlsantos.imperial.resources.menu_penchat
import com.nowlsantos.imperial.resources.menu_room_control
import com.nowlsantos.imperial.resources.menu_section_hotel
import com.nowlsantos.imperial.resources.menu_section_language
import com.nowlsantos.imperial.resources.menu_section_my_stay
import com.nowlsantos.imperial.resources.menu_section_settings
import com.nowlsantos.imperial.resources.menu_shopping
import com.nowlsantos.imperial.resources.menu_spa_wellness
import com.nowlsantos.imperial.resources.menu_title
import com.nowlsantos.imperial.resources.menu_tv_remote
import com.nowlsantos.imperial.resources.synthetic_node_request_format
import com.nowlsantos.imperial.ui.component.findNodeOrSynthetic
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val SHEET_SHAPE = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
private val SECTION_SHAPE = RoundedCornerShape(12.dp)
private val ICON_BADGE_SHAPE = RoundedCornerShape(8.dp)
private val DRAG_HANDLE_SHAPE = RoundedCornerShape(2.dp)

private class MenuScrollIdTracker(var lastHandledId: Long? = null)

private data class HotelMenuDestination(
    val icon: ImageVector,
    val label: String,
    val node: DocumentNode
)

@Composable
fun ConciergeMenuSheet(
    visible: Boolean,
    nodes: List<DocumentNode>,
    activeLanguage: String,
    activeOrdersCount: Int = 0,
    isDarkMode: Boolean = true,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onHomeClick: () -> Unit,
    onNodeClick: (DocumentNode) -> Unit,
    onOpenModal: (TopBarDialogType) -> Unit,
    onThemeToggle: () -> Unit = {}
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS)),
        exit = fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.SHEET_EXIT_MS))
    ) {
        ConciergeMenuSheetContent(
            nodes = nodes,
            activeLanguage = activeLanguage,
            activeOrdersCount = activeOrdersCount,
            isDarkMode = isDarkMode,
            scrollEvent = scrollEvent,
            onScrollStatusChanged = onScrollStatusChanged,
            onDismiss = onDismiss,
            onHomeClick = onHomeClick,
            onNodeClick = onNodeClick,
            onOpenModal = onOpenModal,
            onThemeToggle = onThemeToggle
        )
    }
}

@Composable
private fun AnimatedVisibilityScope.ConciergeMenuSheetContent(
    nodes: List<DocumentNode>,
    activeLanguage: String,
    activeOrdersCount: Int,
    isDarkMode: Boolean,
    scrollEvent: ScrollEvent?,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onHomeClick: () -> Unit,
    onNodeClick: (DocumentNode) -> Unit,
    onOpenModal: (TopBarDialogType) -> Unit,
    onThemeToggle: () -> Unit
) {
    val colors = ImperialTheme.colors
    val languageCode = stringResource(
        when {
            activeLanguage.contains("Chinese", ignoreCase = true) -> Res.string.lang_code_zh
            activeLanguage.contains("Arabic", ignoreCase = true) -> Res.string.lang_code_ar
            activeLanguage.contains("French", ignoreCase = true) -> Res.string.lang_code_fr
            activeLanguage.contains("Spanish", ignoreCase = true) -> Res.string.lang_code_es
            activeLanguage.contains("Japanese", ignoreCase = true) -> Res.string.lang_code_ja
            else -> Res.string.lang_code_en
        }
    )

    val roomControlLabel = stringResource(Res.string.menu_room_control)
    val tvRemoteLabel = stringResource(Res.string.menu_tv_remote)
    val guestServicesLabel = stringResource(Res.string.menu_guest_services)
    val diningLabel = stringResource(Res.string.menu_dining)
    val spaWellnessLabel = stringResource(Res.string.menu_spa_wellness)
    val shoppingLabel = stringResource(Res.string.menu_shopping)

    val roomControlSynthetic = stringResource(Res.string.synthetic_node_request_format, roomControlLabel)
    val tvRemoteSynthetic = stringResource(Res.string.synthetic_node_request_format, tvRemoteLabel)
    val guestServicesSynthetic = stringResource(Res.string.synthetic_node_request_format, guestServicesLabel)
    val diningSynthetic = stringResource(Res.string.synthetic_node_request_format, diningLabel)
    val spaWellnessSynthetic = stringResource(Res.string.synthetic_node_request_format, spaWellnessLabel)
    val shoppingSynthetic = stringResource(Res.string.synthetic_node_request_format, shoppingLabel)

    val hotelDestinations = remember(
        nodes,
        roomControlLabel,
        tvRemoteLabel,
        guestServicesLabel,
        diningLabel,
        spaWellnessLabel,
        shoppingLabel,
        roomControlSynthetic,
        tvRemoteSynthetic,
        guestServicesSynthetic,
        diningSynthetic,
        spaWellnessSynthetic,
        shoppingSynthetic
    ) {
        listOf(
            HotelMenuDestination(
                icon = Icons.Outlined.Tune,
                label = roomControlLabel,
                node = findNodeOrSynthetic(nodes, "Room Controls", syntheticContent = roomControlSynthetic)
            ),
            HotelMenuDestination(
                icon = Icons.Outlined.Tv,
                label = tvRemoteLabel,
                node = findNodeOrSynthetic(nodes, "TV", displayName = "TV", syntheticContent = tvRemoteSynthetic)
            ),
            HotelMenuDestination(
                icon = Icons.Outlined.NotificationsNone,
                label = guestServicesLabel,
                node = findNodeOrSynthetic(nodes, "Guest Services", syntheticContent = guestServicesSynthetic)
            ),
            HotelMenuDestination(
                icon = Icons.Outlined.RoomService,
                label = diningLabel,
                node = findNodeOrSynthetic(nodes, "Dining", syntheticContent = diningSynthetic)
            ),
            HotelMenuDestination(
                icon = Icons.Outlined.Spa,
                label = spaWellnessLabel,
                node = findNodeOrSynthetic(nodes, "Spa and Wellness", syntheticContent = spaWellnessSynthetic)
            ),
            HotelMenuDestination(
                icon = Icons.Outlined.ShoppingBag,
                label = shoppingLabel,
                node = findNodeOrSynthetic(nodes, "Shopping", syntheticContent = shoppingSynthetic)
            )
        )
    }

    val scrollState = rememberScrollState()
    val canScrollDown by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
    val canScrollUp by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
    val scrollTracker = remember { MenuScrollIdTracker(scrollEvent?.id) }

    LaunchedEffect(canScrollDown, canScrollUp) {
        onScrollStatusChanged(canScrollDown, canScrollUp)
    }

    if (scrollEvent != null) {
        LaunchedEffect(scrollEvent.id) {
            if (scrollEvent.id == scrollTracker.lastHandledId) return@LaunchedEffect
            scrollTracker.lastHandledId = scrollEvent.id
            if (scrollState.maxValue <= 0) return@LaunchedEffect

            val scrollSpec = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
            when (scrollEvent.direction) {
                "DOWN" -> scrollState.animateScrollTo(
                    (scrollState.value + 500).coerceAtMost(scrollState.maxValue),
                    animationSpec = scrollSpec
                )
                "UP" -> scrollState.animateScrollTo(
                    (scrollState.value - 500).coerceAtLeast(0),
                    animationSpec = scrollSpec
                )
                "TOP" -> scrollState.animateScrollTo(0, animationSpec = scrollSpec)
                "BOTTOM" -> scrollState.animateScrollTo(scrollState.maxValue, animationSpec = scrollSpec)
            }
        }
    }

    val openMessages = remember(onOpenModal) { { onOpenModal(TopBarDialogType.MESSAGES) } }
    val openOrders = remember(onOpenModal) { { onOpenModal(TopBarDialogType.MY_ORDERS) } }
    val openLanguages = remember(onOpenModal) { { onOpenModal(TopBarDialogType.LANGUAGE) } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrimBackdrop)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .fillMaxHeight(0.92f)
                .animateEnterExit(
                    enter = slideInVertically(ConciergeMotion.smoothTween(ConciergeMotion.SHEET_ENTER_MS)) { it } +
                        fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS)),
                    exit = slideOutVertically(ConciergeMotion.smoothTween(ConciergeMotion.SHEET_EXIT_MS)) { it } +
                        fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS))
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = SHEET_SHAPE,
            color = colors.sheetBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                // Drag handle pill
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 38.dp, height = 4.dp)
                        .background(colors.textPrimary.copy(alpha = 0.25f), DRAG_HANDLE_SHAPE)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Header: "Menu" + Close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.menu_title),
                        style = sfTypography.titleLarge,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 20.sp
                    )

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.closeButtonBackground)
                            .debouncedClick(debounceTimeMs = 200L, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(Res.string.close_label),
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // MY STAY
                    MenuSection(title = stringResource(Res.string.menu_section_my_stay)) {
                        MenuRowItem(
                            icon = Icons.Outlined.Mail,
                            label = stringResource(Res.string.menu_messages),
                            onClick = openMessages
                        )
                        MenuSectionDivider()
                        MenuRowItem(
                            icon = Icons.Outlined.ShoppingBag,
                            label = stringResource(Res.string.menu_my_orders),
                            trailingText = if (activeOrdersCount > 0) activeOrdersCount.toString() else null,
                            onClick = openOrders
                        )
                    }

                    // LANGUAGE
                    MenuSection(title = stringResource(Res.string.menu_section_language)) {
                        MenuRowItem(
                            icon = Icons.Outlined.Language,
                            label = stringResource(Res.string.menu_language),
                            trailingText = languageCode,
                            onClick = openLanguages
                        )
                    }

                    // HOTEL
                    MenuSection(title = stringResource(Res.string.menu_section_hotel)) {
                        MenuRowItem(
                            icon = Icons.Filled.Home,
                            label = stringResource(Res.string.menu_back_to_main),
                            onClick = onHomeClick
                        )

                        for (i in hotelDestinations.indices) {
                            val destination = hotelDestinations[i]
                            MenuSectionDivider()
                            MenuDestinationRowItem(
                                destination = destination,
                                onNodeClick = onNodeClick
                            )
                        }

                        MenuSectionDivider()
                        MenuRowItem(
                            icon = Icons.Outlined.Mail,
                            label = stringResource(Res.string.menu_penchat),
                            onClick = openMessages
                        )
                    }

                    // SETTINGS
                    MenuSection(title = stringResource(Res.string.menu_section_settings)) {
                        MenuSwitchRowItem(
                            icon = if (isDarkMode) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                            label = stringResource(Res.string.menu_mode),
                            valueText = stringResource(
                                if (isDarkMode) Res.string.menu_mode_dark else Res.string.menu_mode_light
                            ),
                            checked = isDarkMode,
                            onToggle = onThemeToggle
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun MenuDestinationRowItem(
    destination: HotelMenuDestination,
    onNodeClick: (DocumentNode) -> Unit
) {
    val onClick = remember(destination.node, onNodeClick) { { onNodeClick(destination.node) } }
    MenuRowItem(
        icon = destination.icon,
        label = destination.label,
        onClick = onClick
    )
}

@Composable
private fun MenuSection(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = ImperialTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = sfTypography.labelMedium,
            color = colors.textMuted,
            letterSpacing = 1.sp,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SECTION_SHAPE)
                .background(colors.cardSurface)
        ) {
            content()
        }
    }
}

@Composable
private fun MenuRowItem(
    icon: ImageVector,
    label: String,
    trailingText: String? = null,
    onClick: () -> Unit
) {
    val colors = ImperialTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .debouncedClick(debounceTimeMs = 200L, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MenuIconBadge(icon = icon, contentDescription = label)

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = label,
            style = sfTypography.bodyLarge,
            color = colors.textPrimary,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )

        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = sfTypography.bodyMedium,
                color = colors.textSecondary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(end = 8.dp)
            )
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun MenuSwitchRowItem(
    icon: ImageVector,
    label: String,
    valueText: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val colors = ImperialTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .debouncedClick(debounceTimeMs = 200L, onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MenuIconBadge(icon = icon, contentDescription = label)

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = label,
            style = sfTypography.bodyLarge,
            color = colors.textPrimary,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = valueText,
            style = sfTypography.bodyMedium,
            color = colors.textSecondary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(end = 10.dp)
        )

        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.accentGold,
                checkedTrackColor = colors.accentGoldBright.copy(alpha = 0.25f),
                checkedBorderColor = colors.accentGoldBright,
                uncheckedThumbColor = colors.textPrimary.copy(alpha = 0.85f),
                uncheckedTrackColor = colors.closeButtonBackground,
                uncheckedBorderColor = colors.borderSubtle
            )
        )
    }
}

@Composable
private fun MenuIconBadge(
    icon: ImageVector,
    contentDescription: String
) {
    val colors = ImperialTheme.colors
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(colors.iconBadgeBackground, ICON_BADGE_SHAPE),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.accentGold,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun MenuSectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = ImperialTheme.colors.dividerSubtle
    )
}
