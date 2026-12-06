package com.nowlsantos.imperial.ui.component.selection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
        group.children.forEachIndexed { idx, option ->
            val colors = ImperialTheme.colors
            val isSelected = selectedOption?.trim().equals(option.name.trim(), ignoreCase = true)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .selectable(
                        selected = isSelected,
                        onClick = { onOptionClick(option.name) }
                    )
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .border(
                            width = 2.dp,
                            color = if (isSelected) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colors.accentGoldBright, CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = option.name,
                        style = sfTypography.bodyLarge,
                        color = if (isSelected) colors.textPrimary else colors.textPrimary.copy(alpha = 0.78f),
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

                val optionPrice = option.price
                if (optionPrice != null && optionPrice > 0) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(Res.string.currency_extra_price_format, formatDecimal2(optionPrice)),
                        style = sfTypography.bodyMedium,
                        color = colors.accentGoldBright,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            if (idx < group.children.lastIndex) {
                OptionRowDivider()
            }
        }
    }
}
