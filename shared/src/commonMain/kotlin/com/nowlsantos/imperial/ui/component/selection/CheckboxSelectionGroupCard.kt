package com.nowlsantos.imperial.ui.component.selection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
        selectionValue?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
    }

    val maxSelections = group.maxSelections
    val checkedCount = checkedList.size
    val remaining = if (maxSelections != null) (maxSelections - checkedCount).coerceAtLeast(0) else null
    val isSatisfied = checkedList.isNotEmpty()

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
        group.children.forEachIndexed { idx, option ->
            val colors = ImperialTheme.colors
            val optTrim = option.name.trim()
            val isChecked = checkedList.any { it.equals(optTrim, ignoreCase = true) }
            val canToggleOn = maxSelections == null || checkedCount < maxSelections

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable(enabled = isChecked || canToggleOn) {
                        val newSelections = if (isChecked) {
                            checkedList.filterNot { it.equals(optTrim, ignoreCase = true) }
                        } else {
                            checkedList + optTrim
                        }
                        onSelectionChange(newSelections.joinToString(", "))
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .border(
                            width = 2.dp,
                            color = when {
                                isChecked -> colors.accentGoldBright
                                canToggleOn -> colors.textPrimary.copy(alpha = 0.35f)
                                else -> colors.textPrimary.copy(alpha = 0.14f)
                            },
                            shape = RoundedCornerShape(4.dp)
                        )
                        .background(
                            color = if (isChecked) colors.accentGoldBright else Color.Transparent,
                            shape = RoundedCornerShape(4.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isChecked) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = colors.onAccentGold,
                            modifier = Modifier.size(14.dp)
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
                            canToggleOn -> colors.textPrimary.copy(alpha = 0.78f)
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
