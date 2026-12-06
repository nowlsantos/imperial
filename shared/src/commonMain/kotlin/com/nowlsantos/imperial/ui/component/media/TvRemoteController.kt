package com.nowlsantos.imperial.ui.component.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.RedPen
import com.nowlsantos.imperial.ui.theme.WhitePen
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.LoadImage
import com.nowlsantos.imperial.utils.getMediaDrawable
import com.nowlsantos.common.DocumentNode

/**
 * TV REMOTE CONTROLLER
 * Tailored for live IPTV broadcast channels with CH +/- controls, Info/EPG, and Cast to TV.
 */
@Composable
fun TvRemoteController(
    activeItem: DocumentNode?,
    nodeName: String,
    onMediaControlClick: (category: String, action: String, item: String) -> Unit
) {
    var isMuted by remember { mutableStateOf(false) }
    val iconSize = 50.dp
    val colors = ImperialTheme.colors

    Card(
        //modifier = Modifier.width(360.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.Start
        ) {
            // Live TV Header Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (activeItem != null) "LIVE IPTV BROADCAST" else "TV CONTROLLER",
                    style = sfTypography.labelLarge,
                    color = colors.textSecondary,
                    letterSpacing = 1.sp
                )
                if (activeItem != null) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = RedPen
                    ) {
                        Text(
                            text = "LIVE",
                            style = sfTypography.labelSmall,
                            color = WhitePen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = activeItem?.name ?: "Select a TV Channel",
                style = sfTypography.titleMedium,
                color = colors.accentGoldBright,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )

            // HERO LOGO / BROADCAST PREVIEW CARD
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.mediaArtworkBacking),
                contentAlignment = Alignment.Center
            ) {
                val heroImageRes = if (activeItem != null) {
                    getMediaDrawable(activeItem.imageAsset ?: activeItem.iconName ?: activeItem.name, nodeName)
                } else {
                    getMediaDrawable(null, nodeName)
                }

                LoadImage(
                    modifier = Modifier.padding(10.dp).fillMaxWidth(),
                    imageID = heroImageRes,
                    description = activeItem?.name ?: nodeName,
                    contentScale = ContentScale.Fit
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // TV CHANNEL CONTROLS (Row 1: CH - | EPG Info | CH +)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val buttonBg = if (activeItem != null) colors.controlSurfaceInactive else colors.pillBackground
                val buttonContentColor = if (activeItem != null) colors.textPrimary else colors.textMuted
                IconButton(
                    enabled = activeItem != null,
                    onClick = { activeItem?.let { onMediaControlClick(nodeName, "ChannelDown", it.name) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(iconSize)
                        .clip(RoundedCornerShape(8.dp))
                        .background(buttonBg)
                ) {
                    Text(
                        text = "CH -",
                        style = sfTypography.labelLarge,
                        color = buttonContentColor,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    enabled = activeItem != null,
                    onClick = { activeItem?.let { onMediaControlClick(nodeName, "EPG", it.name) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(iconSize)
                        .clip(RoundedCornerShape(8.dp))
                        .background(buttonBg)
                ) {
                    Icon(Icons.Default.Info, "TV Guide / EPG", tint = if (activeItem != null) colors.accentGoldBright else colors.accentGoldBright.copy(alpha = 0.3f))
                }

                IconButton(
                    enabled = activeItem != null,
                    onClick = { activeItem?.let { onMediaControlClick(nodeName, "ChannelUp", it.name) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(iconSize)
                        .clip(RoundedCornerShape(8.dp))
                        .background(buttonBg)
                ) {
                    Text(
                        text = "CH +",
                        style = sfTypography.labelLarge,
                        color = buttonContentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // VOLUME CONTROLS (Row 2: Vol - | Mute | Vol +)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val volIconSize = 60.dp
                val buttonBg = if (activeItem != null) colors.controlSurfaceInactive else colors.pillBackground
                val buttonContentColor = if (activeItem != null) colors.textPrimary else colors.textMuted

                IconButton(
                    enabled = activeItem != null,
                    onClick = { activeItem?.let { onMediaControlClick(nodeName, "VolumeDown", it.name) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(volIconSize)
                        .clip(RoundedCornerShape(8.dp))
                        .background(buttonBg)
                ) {
                    Icon(Icons.Default.Remove, "Volume Down", tint = buttonContentColor)
                }

                IconButton(
                    enabled = activeItem != null,
                    onClick = {
                        activeItem?.let {
                            isMuted = !isMuted
                            onMediaControlClick(nodeName, if (isMuted) "Mute" else "Unmute", it.name)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(volIconSize)
                        .clip(RoundedCornerShape(8.dp))
                        .background(buttonBg)
                ) {
                    Icon(if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, "Mute", tint = buttonContentColor)
                }

                IconButton(
                    enabled = activeItem != null,
                    onClick = { activeItem?.let { onMediaControlClick(nodeName, "VolumeUp", it.name) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(volIconSize)
                        .clip(RoundedCornerShape(8.dp))
                        .background(buttonBg)
                ) {
                    Icon(Icons.Default.Add, "Volume Up", tint = buttonContentColor)
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // PRIMARY STREAM BUTTON
            Button(
                enabled = activeItem != null,
                onClick = { activeItem?.let { onMediaControlClick(nodeName, "Stream", it.name) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentGoldBright,
                    disabledContainerColor = colors.accentGoldBright.copy(alpha = 0.3f)
                )
            ) {
                val ctaTint = if (activeItem != null) colors.onAccentGold else colors.onAccentGold.copy(alpha = 0.5f)
                Icon(Icons.Default.Tv, contentDescription = null, tint = ctaTint, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Cast Channel to TV",
                    style = sfTypography.titleSmall,
                    color = ctaTint,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
