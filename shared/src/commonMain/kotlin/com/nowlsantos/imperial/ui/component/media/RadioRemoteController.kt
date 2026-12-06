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
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.LoadImage
import com.nowlsantos.imperial.utils.getMediaDrawable
import com.nowlsantos.common.DocumentNode

/**
 * RADIO REMOTE CONTROLLER
 * Tailored for high-fidelity audio streams with Prev/Next Station, Equalizer presets, and Speaker streaming.
 */
@Composable
fun RadioRemoteController(
    activeItem: DocumentNode?,
    nodeName: String,
    onMediaControlClick: (category: String, action: String, item: String) -> Unit
) {
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    val colors = ImperialTheme.colors
    val buttonBg = if (activeItem != null) colors.controlSurfaceInactive else colors.pillBackground
    val buttonContentColor = if (activeItem != null) colors.textPrimary else colors.textMuted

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
            // Radio Header Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (activeItem != null) "HI-FI AUDIO STREAM" else "RADIO CONTROLLER",
                    style = sfTypography.labelMedium,
                    color = colors.textSecondary,
                    letterSpacing = 1.sp
                )
                if (activeItem != null) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = colors.accentGoldBright.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, colors.accentGoldBright)
                    ) {
                        Text(
                            text = "STEREO",
                            style = sfTypography.labelSmall,
                            color = colors.accentGoldBright,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = activeItem?.name ?: "Select a Radio Station",
                style = sfTypography.titleMedium,
                color = colors.accentGoldBright,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )

            // HERO LOGO / STATION ART CARD
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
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
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    imageID = heroImageRes,
                    description = activeItem?.name ?: nodeName,
                    contentScale = ContentScale.Fit
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // STATION CONTROLS (Row 1: Prev | Play/Pause | Next)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    enabled = activeItem != null,
                    onClick = { activeItem?.let { onMediaControlClick(nodeName, "Previous", it.name) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(buttonBg)
                ) {
                    Icon(Icons.Default.SkipPrevious, "Previous Station", tint = buttonContentColor)
                }

                IconButton(
                    enabled = activeItem != null,
                    onClick = {
                        activeItem?.let {
                            isPlaying = !isPlaying
                            onMediaControlClick(nodeName, if (isPlaying) "Play" else "Pause", it.name)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(buttonBg)
                ) {
                    Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play/Pause", tint = if (activeItem != null) colors.accentGoldBright else colors.accentGoldBright.copy(alpha = 0.3f))
                }

                IconButton(
                    enabled = activeItem != null,
                    onClick = { activeItem?.let { onMediaControlClick(nodeName, "Next", it.name) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(buttonBg)
                ) {
                    Icon(Icons.Default.SkipNext, "Next Station", tint = buttonContentColor)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // VOLUME CONTROLS (Row 2: Vol - | Mute | Vol +)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    enabled = activeItem != null,
                    onClick = { activeItem?.let { onMediaControlClick(nodeName, "VolumeDown", it.name) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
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
                        .height(48.dp)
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
                        .height(48.dp)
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
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ctaTint, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Stream to Room",
                    style = sfTypography.titleSmall,
                    color = ctaTint,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
