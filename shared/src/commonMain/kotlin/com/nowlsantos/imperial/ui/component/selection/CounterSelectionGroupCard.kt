package com.nowlsantos.imperial.ui.component.selection

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.platform.formatDecimal2
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.selection_additional_items
import com.nowlsantos.imperial.resources.selection_choose_quantities
import com.nowlsantos.imperial.resources.selection_decrement_symbol
import com.nowlsantos.imperial.resources.selection_extra_portion_format
import com.nowlsantos.imperial.resources.selection_increment_symbol
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val COUNTER_DIGITS_REGEX = Regex("\\d+")
private val COUNTER_QTY_STRIP_REGEX = Regex("\\d+|x|X")

/**
 * 3. COUNTER CONTROL: Quantity increment/decrement buttons per item
 */
@Composable
fun CounterSelectionGroupCard(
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
    val countMap = remember(selectionValue) {
        val map = mutableMapOf<String, Int>()
        if (!selectionValue.isNullOrBlank()) {
            selectionValue.split(",").forEach { part ->
                val trimmed = part.trim()
                if (trimmed.isNotBlank()) {
                    if (trimmed.contains(":")) {
                        val kv = trimmed.split(":")
                        if (kv.size >= 2) {
                            val k = kv[0].trim().lowercase()
                            val v = kv[1].trim().toIntOrNull() ?: 1
                            if (v > 0) map[k] = v
                        }
                    } else {
                        val digits = COUNTER_DIGITS_REGEX.find(trimmed)?.value?.toIntOrNull() ?: 1
                        val nameOnly = trimmed.replace(COUNTER_QTY_STRIP_REGEX, "").trim().lowercase()
                        if (nameOnly.isNotBlank()) {
                            map[nameOnly] = digits
                        } else {
                            map[trimmed.lowercase()] = digits
                        }
                    }
                }
            }
        }
        map
    }

    val maxLimit = group.maxSelections ?: 10
    val isSatisfied = countMap.values.sum() > 0
    val resolvedTitle = displayTitle.ifBlank { stringResource(Res.string.selection_additional_items) }
    val subtitle = group.content.takeIf { it.isNotBlank() } ?: stringResource(Res.string.selection_choose_quantities)

    SelectionGroupCard(
        title = resolvedTitle,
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
            val optNameLower = option.name.lowercase().trim()
            val currentQty = countMap[optNameLower] ?: 0
            val canIncrement = currentQty < maxLimit

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = option.name,
                        style = sfTypography.bodyLarge,
                        color = if (currentQty > 0) colors.textPrimary else colors.textPrimary.copy(alpha = 0.78f),
                        fontWeight = if (currentQty > 0) FontWeight.SemiBold else FontWeight.Normal
                    )
                    if (option.content.isNotBlank()) {
                        Text(
                            text = option.content,
                            style = sfTypography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    val optionPrice = option.price
                    if (optionPrice != null && optionPrice > 0) {
                        Text(
                            text = stringResource(Res.string.selection_extra_portion_format, formatDecimal2(optionPrice)),
                            style = sfTypography.labelMedium,
                            color = colors.accentGoldBright,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // COUNTER BUTTONS (- 0 +)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (currentQty > 0) colors.controlSurfaceInactive
                                else colors.pillBackground
                            )
                            .clickable(enabled = currentQty > 0) {
                                val newQty = currentQty - 1
                                val newMap = countMap.toMutableMap()
                                if (newQty <= 0) newMap.remove(optNameLower) else newMap[optNameLower] = newQty
                                val formatted = newMap.entries
                                    .filter { it.value > 0 }
                                    .joinToString(", ") { (k, v) ->
                                        val childName = group.children.find { it.name.lowercase().trim() == k }?.name ?: k
                                        "$childName: $v"
                                    }
                                onSelectionChange(formatted)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(Res.string.selection_decrement_symbol),
                            style = sfTypography.titleMedium,
                            color = if (currentQty > 0) colors.textPrimary else colors.textMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = currentQty.toString(),
                        style = sfTypography.titleMedium,
                        color = if (currentQty > 0) colors.accentGoldBright else colors.textSecondary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 24.dp)
                    )

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (canIncrement) colors.accentGoldBright.copy(alpha = 0.20f)
                                else colors.pillBackground
                            )
                            .clickable(enabled = canIncrement) {
                                val newQty = currentQty + 1
                                val newMap = countMap.toMutableMap()
                                newMap[optNameLower] = newQty
                                val formatted = newMap.entries
                                    .filter { it.value > 0 }
                                    .joinToString(", ") { (k, v) ->
                                        val childName = group.children.find { it.name.lowercase().trim() == k }?.name ?: k
                                        "$childName: $v"
                                    }
                                onSelectionChange(formatted)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(Res.string.selection_increment_symbol),
                            style = sfTypography.titleMedium,
                            color = if (canIncrement) colors.accentGoldBright else colors.textMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (idx < group.children.lastIndex) {
                OptionRowDivider()
            }
        }
    }
}
