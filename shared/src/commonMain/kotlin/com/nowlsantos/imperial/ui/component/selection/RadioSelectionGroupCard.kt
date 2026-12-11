package com.nowlsantos.imperial.ui.component.selection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.platform.formatDecimal2
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.currency_extra_price_format
import com.nowlsantos.imperial.resources.selection_radio_options_count_format
import com.nowlsantos.imperial.resources.selection_radio_select_one
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val RADIO_INDICATOR_SIZE = 20.dp
private val RADIO_STROKE_WIDTH = 2.dp
private val RADIO_INNER_PADDING = 4.dp

/**
 * 1. RADIO CONTROL: Single choice selection per group
 */
@Composable
fun RadioSelectionGroupCard(
    group: DocumentNode,
    selectedOption: String?,
    onOptionClick: (String) -> Unit,
    displayTitle: String = group.name,
    isRequired: Boolean = true,
    selectedSummary: String? = selectedOption,
    isCollapsible: Boolean = false,
    isExpanded: Boolean = true,
    onToggleExpand: () -> Unit = {}
) {
    val isSatisfied = !selectedOption.isNullOrBlank()
    val subtitle = group.content.takeIf { it.isNotBlank() }
        ?: if (isCollapsible && !isExpanded) {
            stringResource(Res.string.selection_radio_options_count_format, group.children.size)
        } else {
            stringResource(Res.string.selection_radio_select_one)
        }

    val trimmedSelected = remember(selectedOption) { selectedOption?.trim() }
    val latestOnOptionClick by rememberUpdatedState(onOptionClick)
    val selectOption = remember { { name: String -> latestOnOptionClick(name) } }

    SelectionGroupCard(
        title = displayTitle,
        subtitle = subtitle,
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
            val isSelected = trimmedSelected != null && trimmedSelected.equals(option.name.trim(), ignoreCase = true)
            RadioOptionRow(
                option = option,
                isSelected = isSelected,
                onSelect = selectOption
            )

            if (idx < options.lastIndex) {
                OptionRowDivider()
            }
        }
    }
}

@Composable
private fun RadioOptionRow(
    option: DocumentNode,
    isSelected: Boolean,
    onSelect: (String) -> Unit
) {
    val colors = ImperialTheme.colors
    val accentGold = colors.accentGoldBright
    val unselectedRingColor = remember(colors.textPrimary) { colors.textPrimary.copy(alpha = 0.35f) }
    val unselectedLabelColor = remember(colors.textPrimary) { colors.textPrimary.copy(alpha = 0.78f) }
    val ringColor = if (isSelected) accentGold else unselectedRingColor

    val formattedPrice = remember(option.price) {
        val price = option.price
        if (price != null && price > 0) formatDecimal2(price) else null
    }
    val onClick = remember(option.name, onSelect) { { onSelect(option.name) } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(RADIO_INDICATOR_SIZE)
                .drawWithCache {
                    val strokePx = RADIO_STROKE_WIDTH.toPx()
                    val outerRadius = (size.minDimension - strokePx) * 0.5f
                    val innerRadius = (size.minDimension * 0.5f - RADIO_INNER_PADDING.toPx()).coerceAtLeast(0f)
                    val ringStroke = Stroke(width = strokePx)

                    onDrawBehind {
                        drawCircle(color = ringColor, radius = outerRadius, style = ringStroke)
                        if (isSelected) {
                            drawCircle(color = accentGold, radius = innerRadius)
                        }
                    }
                }
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.name,
                style = sfTypography.bodyLarge,
                color = if (isSelected) colors.textPrimary else unselectedLabelColor,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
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
