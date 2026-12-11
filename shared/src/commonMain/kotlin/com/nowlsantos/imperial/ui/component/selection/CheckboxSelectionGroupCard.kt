package com.nowlsantos.imperial.ui.component.selection

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.platform.formatDecimal2
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.currency_extra_price_format
import com.nowlsantos.imperial.resources.selection_checkbox_content_remaining_format
import com.nowlsantos.imperial.resources.selection_checkbox_max_remaining_format
import com.nowlsantos.imperial.resources.selection_checkbox_multiple_allowed
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val CHECKBOX_SIZE = 20.dp
private val CHECKBOX_CORNER = 4.dp
private val CHECKBOX_BORDER_WIDTH = 2.dp
private val CHECKBOX_ICON_SIZE = 14.dp

/**
 * 2. CHECKBOX CONTROL: Multi-choice selection with optional maxSelections limit
 */
@Composable
fun CheckboxSelectionGroupCard(
    group: DocumentNode,
    selectionValue: String?,
    onSelectionChange: (String) -> Unit,
    displayTitle: String = group.name,
    isRequired: Boolean = false,
    selectedSummary: String? = null,
    isCollapsible: Boolean = false,
    isExpanded: Boolean = true,
    onToggleExpand: () -> Unit = {}
) {
    val checkedList = remember(selectionValue) {
        if (selectionValue.isNullOrBlank()) {
            emptyList()
        } else {
            selectionValue.split(",").mapNotNull { part ->
                val trimmed = part.trim()
                trimmed.takeIf { it.isNotBlank() }
            }
        }
    }

    val maxSelections = group.maxSelections
    val checkedCount = checkedList.size
    val remaining = if (maxSelections != null) (maxSelections - checkedCount).coerceAtLeast(0) else null
    val isSatisfied = checkedCount > 0
    val canToggleMore = maxSelections == null || checkedCount < maxSelections

    val subtitleText = when {
        group.content.isNotBlank() && maxSelections != null ->
            stringResource(Res.string.selection_checkbox_content_remaining_format, group.content, remaining ?: 0)
        maxSelections != null ->
            stringResource(Res.string.selection_checkbox_max_remaining_format, maxSelections, remaining ?: 0)
        group.content.isNotBlank() ->
            group.content
        else ->
            stringResource(Res.string.selection_checkbox_multiple_allowed)
    }

    val latestCheckedList by rememberUpdatedState(checkedList)
    val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)
    val toggleOption = remember {
        { optionName: String, currentlyChecked: Boolean ->
            val current = latestCheckedList
            val newSelections = if (currentlyChecked) {
                current.filterNot { it.equals(optionName, ignoreCase = true) }
            } else {
                current + optionName
            }
            latestOnSelectionChange(newSelections.joinToString(", "))
        }
    }

    SelectionGroupCard(
        title = displayTitle,
        subtitle = subtitleText,
        isSatisfied = isSatisfied,
        isRequired = isRequired,
        selectedSummary = selectedSummary,
        isCollapsible = isCollapsible,
        isExpanded = isExpanded,
        onToggleExpand = onToggleExpand
    ) {
        val options = group.children
        for (idx in options.indices) {
            val option = options[idx]
            val optTrim = option.name.trim()
            val isChecked = checkedList.any { it.equals(optTrim, ignoreCase = true) }

            CheckboxOptionRow(
                option = option,
                optTrim = optTrim,
                isChecked = isChecked,
                canToggleOn = canToggleMore,
                onToggle = toggleOption
            )

            if (idx < options.lastIndex) {
                OptionRowDivider()
            }
        }
    }
}

@Composable
private fun CheckboxOptionRow(
    option: DocumentNode,
    optTrim: String,
    isChecked: Boolean,
    canToggleOn: Boolean,
    onToggle: (optionName: String, currentlyChecked: Boolean) -> Unit
) {
    val colors = ImperialTheme.colors
    val accentGold = colors.accentGoldBright
    val enabledBorderColor = remember(colors.textPrimary) { colors.textPrimary.copy(alpha = 0.35f) }
    val disabledBorderColor = remember(colors.textPrimary) { colors.textPrimary.copy(alpha = 0.14f) }
    val unselectedLabelColor = remember(colors.textPrimary) { colors.textPrimary.copy(alpha = 0.78f) }

    val borderColor = when {
        isChecked -> accentGold
        canToggleOn -> enabledBorderColor
        else -> disabledBorderColor
    }
    val formattedPrice = remember(option.price) {
        val price = option.price
        if (price != null && price > 0) formatDecimal2(price) else null
    }
    val onClick = remember(optTrim, isChecked, onToggle) { { onToggle(optTrim, isChecked) } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(
                enabled = isChecked || canToggleOn,
                role = Role.Checkbox,
                onClick = onClick
            )
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(CHECKBOX_SIZE)
                .drawWithCache {
                    val cornerPx = CHECKBOX_CORNER.toPx()
                    val fillRadius = CornerRadius(cornerPx)
                    val strokePx = CHECKBOX_BORDER_WIDTH.toPx()
                    val halfStroke = strokePx * 0.5f
                    val borderTopLeft = Offset(halfStroke, halfStroke)
                    val borderSize = Size(
                        width = (size.width - strokePx).coerceAtLeast(0f),
                        height = (size.height - strokePx).coerceAtLeast(0f)
                    )
                    val borderRadius = CornerRadius((cornerPx - halfStroke).coerceAtLeast(0f))
                    val borderStroke = Stroke(width = strokePx)

                    onDrawBehind {
                        if (isChecked) {
                            drawRoundRect(color = accentGold, cornerRadius = fillRadius)
                        } else {
                            drawRoundRect(
                                color = borderColor,
                                topLeft = borderTopLeft,
                                size = borderSize,
                                cornerRadius = borderRadius,
                                style = borderStroke
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (isChecked) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = colors.onAccentGold,
                    modifier = Modifier.size(CHECKBOX_ICON_SIZE)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.name,
                style = sfTypography.bodyLarge,
                color = when {
                    isChecked -> colors.textPrimary
                    canToggleOn -> unselectedLabelColor
                    else -> colors.textMuted
                },
                fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal
            )
            if (option.content.isNotBlank()) {
                Text(
                    text = option.content,
                    style = sfTypography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        if (formattedPrice != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(Res.string.currency_extra_price_format, formattedPrice),
                style = sfTypography.bodyMedium,
                color = accentGold,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
