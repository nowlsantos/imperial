package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

@Composable
fun HamburgerMenuSheet(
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

    val roomControlSyntheticContent = stringResource(Res.string.synthetic_node_request_format, roomControlLabel)
    val tvRemoteSyntheticContent = stringResource(Res.string.synthetic_node_request_format, tvRemoteLabel)
    val guestServicesSyntheticContent = stringResource(Res.string.synthetic_node_request_format, guestServicesLabel)
    val diningSyntheticContent = stringResource(Res.string.synthetic_node_request_format, diningLabel)
    val spaWellnessSyntheticContent = stringResource(Res.string.synthetic_node_request_format, spaWellnessLabel)
    val shoppingSyntheticContent = stringResource(Res.string.synthetic_node_request_format, shoppingLabel)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS)),
        exit = fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.SHEET_EXIT_MS))
    ) {
        val scrollState = rememberScrollState()
        val canScrollDown by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
        val canScrollUp by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
        var lastHandledScrollId by remember { mutableStateOf(scrollEvent?.id) }

        LaunchedEffect(visible) {
            if (visible) {
                scrollState.scrollTo(0)
            }
        }

        LaunchedEffect(canScrollDown, canScrollUp) {
            onScrollStatusChanged(canScrollDown, canScrollUp)
        }

        LaunchedEffect(scrollEvent) {
            scrollEvent?.let { event ->
                if (event.id == lastHandledScrollId) return@let
                lastHandledScrollId = event.id
                val scrollSpec = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
                when (event.direction) {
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
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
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
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.textPrimary.copy(alpha = 0.25f))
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
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 20.sp
                            )

                            Surface(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clickable(onClick = onDismiss),
                                shape = CircleShape,
                                color = colors.closeButtonBackground
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(Res.string.close_label),
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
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
                                    onClick = { onOpenModal(TopBarDialogType.MESSAGES) }
                                )
                                MenuSectionDivider()
                                MenuRowItem(
                                    icon = Icons.Outlined.ShoppingBag,
                                    label = stringResource(Res.string.menu_my_orders),
                                    trailingText = activeOrdersCount.takeIf { it > 0 }?.toString(),
                                    onClick = { onOpenModal(TopBarDialogType.MY_ORDERS) }
                                )
                            }

                            // LANGUAGE
                            MenuSection(title = stringResource(Res.string.menu_section_language)) {
                                MenuRowItem(
                                    icon = Icons.Outlined.Language,
                                    label = stringResource(Res.string.menu_language),
                                    trailingText = languageCode,
                                    onClick = { onOpenModal(TopBarDialogType.LANGUAGE) }
                                )
                            }

                            // HOTEL
                            MenuSection(title = stringResource(Res.string.menu_section_hotel)) {
                                MenuRowItem(
                                    icon = Icons.Filled.Home,
                                    label = stringResource(Res.string.menu_back_to_main),
                                    onClick = onHomeClick
                                )
                                MenuSectionDivider()
                                MenuRowItem(
                                    icon = Icons.Outlined.Tune,
                                    label = roomControlLabel,
                                    onClick = {
                                        onNodeClick(
                                            findNodeOrSynthetic(
                                                nodes = nodes,
                                                targetName = "Room Controls",
                                                syntheticContent = roomControlSyntheticContent
                                            )
                                        )
                                    }
                                )
                                MenuSectionDivider()
                                MenuRowItem(
                                    icon = Icons.Outlined.Tv,
                                    label = tvRemoteLabel,
                                    onClick = {
                                        onNodeClick(
                                            findNodeOrSynthetic(
                                                nodes = nodes,
                                                targetName = "TV",
                                                displayName = "TV",
                                                syntheticContent = tvRemoteSyntheticContent
                                            )
                                        )
                                    }
                                )
                                MenuSectionDivider()
                                MenuRowItem(
                                    icon = Icons.Outlined.NotificationsNone,
                                    label = guestServicesLabel,
                                    onClick = {
                                        onNodeClick(
                                            findNodeOrSynthetic(
                                                nodes = nodes,
                                                targetName = "Guest Services",
                                                syntheticContent = guestServicesSyntheticContent
                                            )
                                        )
                                    }
                                )
                                MenuSectionDivider()
                                MenuRowItem(
                                    icon = Icons.Outlined.RoomService,
                                    label = diningLabel,
                                    onClick = {
                                        onNodeClick(
                                            findNodeOrSynthetic(
                                                nodes = nodes,
                                                targetName = "Dining",
                                                syntheticContent = diningSyntheticContent
                                            )
                                        )
                                    }
                                )
                                MenuSectionDivider()
                                MenuRowItem(
                                    icon = Icons.Outlined.Spa,
                                    label = spaWellnessLabel,
                                    onClick = {
                                        onNodeClick(
                                            findNodeOrSynthetic(
                                                nodes = nodes,
                                                targetName = "Spa and Wellness",
                                                syntheticContent = spaWellnessSyntheticContent
                                            )
                                        )
                                    }
                                )
                                MenuSectionDivider()
                                MenuRowItem(
                                    icon = Icons.Outlined.ShoppingBag,
                                    label = shoppingLabel,
                                    onClick = {
                                        onNodeClick(
                                            findNodeOrSynthetic(
                                                nodes = nodes,
                                                targetName = "Shopping",
                                                syntheticContent = shoppingSyntheticContent
                                            )
                                        )
                                    }
                                )
                                MenuSectionDivider()
                                MenuRowItem(
                                    icon = Icons.Outlined.Mail,
                                    label = stringResource(Res.string.menu_penchat),
                                    onClick = { onOpenModal(TopBarDialogType.MESSAGES) }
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
                                    onCheckedChange = { onThemeToggle() }
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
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

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = colors.cardSurface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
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
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(34.dp),
            shape = RoundedCornerShape(8.dp),
            color = colors.iconBadgeBackground
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colors.accentGold,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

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
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ImperialTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(34.dp),
            shape = RoundedCornerShape(8.dp),
            color = colors.iconBadgeBackground
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colors.accentGold,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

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
            onCheckedChange = onCheckedChange,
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
private fun MenuSectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = ImperialTheme.colors.dividerSubtle
    )
}
