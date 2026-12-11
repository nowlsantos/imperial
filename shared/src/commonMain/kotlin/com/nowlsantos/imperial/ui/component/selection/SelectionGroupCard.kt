package com.nowlsantos.imperial.ui.component.selection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.required_field
import com.nowlsantos.imperial.resources.selection_optional
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val CARD_CORNER = 16.dp
private val CARD_SHAPE = RoundedCornerShape(CARD_CORNER)
private val BADGE_CORNER = 8.dp
private val BORDER_WIDTH_NORMAL = 1.dp
private val BORDER_WIDTH_REQUIRED = 1.5.dp

private val ACCORDION_ENTER = expandVertically(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS)) +
    fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS))
private val ACCORDION_EXIT = shrinkVertically(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)) +
    fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS))

/**
 * Shared portrait-friendly container for Radio, Checkbox, and Counter option groups.
 * Supports optional accordion expand/collapse with live selection summary preview.
 */
@Composable
fun SelectionGroupCard(
    title: String,
    subtitle: String?,
    isSatisfied: Boolean,
    isRequired: Boolean,
    selectedSummary: String? = null,
    isCollapsible: Boolean = false,
    isExpanded: Boolean = true,
    onToggleExpand: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ImperialTheme.colors
    val cardSurfaceColor = colors.cardSurface
    val accentGold = colors.accentGoldBright
    val subtleBorder = colors.borderSubtle

    val borderColor = remember(isSatisfied, isRequired, accentGold, subtleBorder) {
        when {
            isSatisfied -> accentGold.copy(alpha = 0.55f)
            isRequired -> accentGold.copy(alpha = 0.40f)
            else -> subtleBorder
        }
    }
    val borderWidth = if (!isSatisfied && isRequired) BORDER_WIDTH_REQUIRED else BORDER_WIDTH_NORMAL
    val satisfiedBadgeBg = remember(accentGold) { accentGold.copy(alpha = 0.16f) }
    val requiredBadgeBg = remember(accentGold) { accentGold.copy(alpha = 0.12f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CARD_SHAPE)
            .drawWithCache {
                val cornerPx = CARD_CORNER.toPx()
                val fillRadius = CornerRadius(cornerPx)
                val strokePx = borderWidth.toPx()
                val halfStroke = strokePx * 0.5f
                val borderTopLeft = Offset(halfStroke, halfStroke)
                val borderSize = Size(
                    width = (size.width - strokePx).coerceAtLeast(0f),
                    height = (size.height - strokePx).coerceAtLeast(0f)
                )
                val borderRadius = CornerRadius((cornerPx - halfStroke).coerceAtLeast(0f))
                val borderStroke = Stroke(width = strokePx)

                onDrawBehind {
                    drawRoundRect(color = cardSurfaceColor, cornerRadius = fillRadius)
                    drawRoundRect(
                        color = borderColor,
                        topLeft = borderTopLeft,
                        size = borderSize,
                        cornerRadius = borderRadius,
                        style = borderStroke
                    )
                }
            }
    ) {
        val headerModifier = if (isCollapsible) {
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp)
        }

        val activeSubtitle = when {
            !isExpanded && !selectedSummary.isNullOrBlank() -> selectedSummary
            !subtitle.isNullOrBlank() -> subtitle
            else -> null
        }
        val showMetadataRow = activeSubtitle != null || isSatisfied || isRequired || isCollapsible

        Column(
            modifier = headerModifier,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                modifier = Modifier.fillMaxWidth(),
                style = sfTypography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.3.sp
            )

            if (showMetadataRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeSubtitle != null) {
                        Text(
                            text = activeSubtitle,
                            modifier = Modifier.weight(1f),
                            style = sfTypography.labelMedium,
                            color = if (!isExpanded && !selectedSummary.isNullOrBlank()) {
                                accentGold
                            } else {
                                colors.textSecondary
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    when {
                        isSatisfied -> {
                            Box(
                                modifier = Modifier
                                    .drawWithCache {
                                        val radius = CornerRadius(BADGE_CORNER.toPx())
                                        onDrawBehind {
                                            drawRoundRect(color = satisfiedBadgeBg, cornerRadius = radius)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = accentGold,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        isRequired -> {
                            Box(
                                modifier = Modifier
                                    .drawWithCache {
                                        val radius = CornerRadius(BADGE_CORNER.toPx())
                                        onDrawBehind {
                                            drawRoundRect(color = requiredBadgeBg, cornerRadius = radius)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(Res.string.required_field),
                                    style = sfTypography.labelSmall,
                                    color = accentGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        isCollapsible -> {
                            Text(
                                text = stringResource(Res.string.selection_optional),
                                style = sfTypography.labelSmall,
                                color = colors.textMuted,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (isCollapsible) {
                        Icon(
                            imageVector = if (isExpanded) {
                                Icons.Default.KeyboardArrowUp
                            } else {
                                Icons.Default.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = ACCORDION_ENTER,
            exit = ACCORDION_EXIT
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            ) {
                if (isCollapsible) {
                    HorizontalDivider(
                        color = colors.dividerSubtle,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                content()
            }
        }
    }
}

@Composable
internal fun OptionRowDivider() {
    HorizontalDivider(
        color = ImperialTheme.colors.dividerSubtle,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}
