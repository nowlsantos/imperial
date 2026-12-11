package com.nowlsantos.imperial.ui.component.selection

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.semantics.Role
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
private val COUNTER_BUTTON_SIZE = 34.dp
private const val DEFAULT_COUNTER_MAX = 10

private fun parseCounterSelectionMap(selectionValue: String?): Map<String, Int> {
    if (selectionValue.isNullOrBlank()) return emptyMap()
    val map = LinkedHashMap<String, Int>()
    for (part in selectionValue.split(",")) {
        val trimmed = part.trim()
        if (trimmed.isEmpty()) continue
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx >= 0) {
            val k = trimmed.substring(0, colonIdx).trim().lowercase()
            val v = trimmed.substring(colonIdx + 1).trim().toIntOrNull() ?: 1
            if (k.isNotEmpty() && v > 0) {
                map[k] = v
            }
        } else {
            val digits = COUNTER_DIGITS_REGEX.find(trimmed)?.value?.toIntOrNull() ?: 1
            val nameOnly = trimmed.replace(COUNTER_QTY_STRIP_REGEX, "").trim().lowercase()
            if (nameOnly.isNotEmpty()) {
                map[nameOnly] = digits
            } else {
                map[trimmed.lowercase()] = digits
            }
        }
    }
    return map
}

private fun formatCounterSelectionMap(
    counts: Map<String, Int>,
    canonicalNames: Map<String, String>
): String {
    if (counts.isEmpty()) return ""
    val sb = StringBuilder()
    for ((key, qty) in counts) {
        if (qty <= 0) continue
        if (sb.isNotEmpty()) sb.append(", ")
        sb.append(canonicalNames[key] ?: key).append(": ").append(qty)
    }
    return sb.toString()
}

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
    val countMap = remember(selectionValue) { parseCounterSelectionMap(selectionValue) }
    val canonicalNames = remember(group.children) {
        HashMap<String, String>(group.children.size).apply {
            for (child in group.children) {
                put(child.name.lowercase().trim(), child.name)
            }
        }
    }

    val maxLimit = group.maxSelections ?: DEFAULT_COUNTER_MAX
    val isSatisfied = countMap.values.any { it > 0 }
    val resolvedTitle = displayTitle.ifBlank { stringResource(Res.string.selection_additional_items) }
    val subtitle = group.content.takeIf { it.isNotBlank() } ?: stringResource(Res.string.selection_choose_quantities)

    val latestCountMap by rememberUpdatedState(countMap)
    val latestCanonicalNames by rememberUpdatedState(canonicalNames)
    val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)

    val updateQuantity = remember {
        { optKey: String, delta: Int ->
            val current = latestCountMap
            val nextQty = (current[optKey] ?: 0) + delta
            val nextMap = LinkedHashMap(current)
            if (nextQty <= 0) {
                nextMap.remove(optKey)
            } else {
                nextMap[optKey] = nextQty
            }
            latestOnSelectionChange(formatCounterSelectionMap(nextMap, latestCanonicalNames))
        }
    }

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
        val options = group.children
        for (idx in options.indices) {
            val option = options[idx]
            val optNameLower = option.name.lowercase().trim()
            val currentQty = countMap[optNameLower] ?: 0

            CounterOptionRow(
                option = option,
                optKey = optNameLower,
                currentQty = currentQty,
                maxLimit = maxLimit,
                onQuantityDelta = updateQuantity
            )

            if (idx < options.lastIndex) {
                OptionRowDivider()
            }
        }
    }
}

@Composable
private fun CounterOptionRow(
    option: DocumentNode,
    optKey: String,
    currentQty: Int,
    maxLimit: Int,
    onQuantityDelta: (optKey: String, delta: Int) -> Unit
) {
    val colors = ImperialTheme.colors
    val accentGold = colors.accentGoldBright
    val canDecrement = currentQty > 0
    val canIncrement = currentQty < maxLimit

    val unselectedLabelColor = remember(colors.textPrimary) { colors.textPrimary.copy(alpha = 0.78f) }
    val incrementActiveBg = remember(accentGold) { accentGold.copy(alpha = 0.20f) }
    val decrementBg = if (canDecrement) colors.controlSurfaceInactive else colors.pillBackground
    val incrementBg = if (canIncrement) incrementActiveBg else colors.pillBackground

    val formattedPrice = remember(option.price) {
        val price = option.price
        if (price != null && price > 0) formatDecimal2(price) else null
    }
    val onDecrement = remember(optKey, onQuantityDelta) { { onQuantityDelta(optKey, -1) } }
    val onIncrement = remember(optKey, onQuantityDelta) { { onQuantityDelta(optKey, 1) } }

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
                color = if (canDecrement) colors.textPrimary else unselectedLabelColor,
                fontWeight = if (canDecrement) FontWeight.SemiBold else FontWeight.Normal
            )
            if (option.content.isNotBlank()) {
                Text(
                    text = option.content,
                    style = sfTypography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (formattedPrice != null) {
                Text(
                    text = stringResource(Res.string.selection_extra_portion_format, formattedPrice),
                    style = sfTypography.labelMedium,
                    color = accentGold,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(COUNTER_BUTTON_SIZE)
                    .clip(CircleShape)
                    .drawWithCache {
                        val radius = size.minDimension * 0.5f
                        onDrawBehind {
                            drawCircle(color = decrementBg, radius = radius)
                        }
                    }
                    .clickable(enabled = canDecrement, role = Role.Button, onClick = onDecrement),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.selection_decrement_symbol),
                    style = sfTypography.titleMedium,
                    color = if (canDecrement) colors.textPrimary else colors.textMuted,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = currentQty.toString(),
                style = sfTypography.titleMedium,
                color = if (canDecrement) accentGold else colors.textSecondary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 24.dp)
            )

            Box(
                modifier = Modifier
                    .size(COUNTER_BUTTON_SIZE)
                    .clip(CircleShape)
                    .drawWithCache {
                        val radius = size.minDimension * 0.5f
                        onDrawBehind {
                            drawCircle(color = incrementBg, radius = radius)
                        }
                    }
                    .clickable(enabled = canIncrement, role = Role.Button, onClick = onIncrement),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.selection_increment_symbol),
                    style = sfTypography.titleMedium,
                    color = if (canIncrement) accentGold else colors.textMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
