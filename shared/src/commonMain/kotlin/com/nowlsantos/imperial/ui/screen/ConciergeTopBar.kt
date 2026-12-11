package com.nowlsantos.imperial.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.back_label
import com.nowlsantos.imperial.resources.open_menu_label
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val TOP_BAR_HEIGHT = 56.dp
private val ACTION_SLOT_SIZE = 48.dp
private val MENU_ICON_SIZE = 26.dp

private val BACK_BUTTON_ENTER = fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS)) +
    slideInHorizontally(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS)) { -it / 2 }
private val BACK_BUTTON_EXIT = fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)) +
    slideOutHorizontally(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)) { -it / 2 }
private val TITLE_CONTENT_TRANSFORM: ContentTransform =
    fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS))
        .togetherWith(fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)))
private val TITLE_SIZE_TRANSFORM = SizeTransform(clip = false)

private data class TopBarTitleState(
    val text: String,
    val isMainHub: Boolean
)

@Composable
internal fun ConciergeTopBar(
    title: String,
    isMainHub: Boolean,
    onBackClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    val colors = ImperialTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TOP_BAR_HEIGHT)
            .background(colors.background)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(ACTION_SLOT_SIZE),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = !isMainHub,
                enter = BACK_BUTTON_ENTER,
                exit = BACK_BUTTON_EXIT
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(Res.string.back_label),
                        tint = colors.textPrimary
                    )
                }
            }
        }

        AnimatedContent(
            targetState = TopBarTitleState(text = title, isMainHub = isMainHub),
            modifier = Modifier.weight(1f),
            transitionSpec = { TITLE_CONTENT_TRANSFORM.using(TITLE_SIZE_TRANSFORM) },
            contentAlignment = Alignment.Center,
            label = "topBarTitle"
        ) { state ->
            Text(
                text = state.text,
                modifier = Modifier.fillMaxWidth(),
                color = if (state.isMainHub) colors.mainHubTitle else colors.accentGold,
                fontFamily = sfTypography.titleMedium.fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = if (state.isMainHub) 18.sp else 17.sp,
                letterSpacing = if (state.isMainHub) 2.5.sp else 0.3.sp,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier.size(ACTION_SLOT_SIZE),
            contentAlignment = Alignment.Center
        ) {
            IconButton(onClick = onMenuClick) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = stringResource(Res.string.open_menu_label),
                    tint = colors.textPrimary,
                    modifier = Modifier.size(MENU_ICON_SIZE)
                )
            }
        }
    }
}
