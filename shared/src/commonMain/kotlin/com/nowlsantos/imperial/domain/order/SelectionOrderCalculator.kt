package com.nowlsantos.imperial.domain.order

import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.utils.resolveBestOption

data class SelectionGroupState(
    val index: Int,
    val group: DocumentNode,
    val storageKey: String,
    val displayTitle: String,
    val controlType: String,
    val rawSelectionValue: String?,
    val selectedSummary: String?,
    val selectedCount: Int,
    val isSatisfied: Boolean,
    val isRequired: Boolean
)

data class CalculatedOrderSummary(
    val baseSetPrice: Double,
    val items: List<Pair<String, Double>>,
    val total: Double,
    val groupStates: List<SelectionGroupState>,
    val isOrderReady: Boolean,
    val missingRequiredCount: Int
)

object SelectionOrderCalculator {

    fun groupStorageKey(group: DocumentNode, index: Int): String {
        val trimmed = group.name.trim()
        return trimmed.ifBlank { "__group_$index" }
    }

    fun displayGroupTitle(parentNodeName: String, group: DocumentNode, controlType: String): String {
        val trimmed = group.name.trim()
        if (trimmed.isBlank()) {
            return when (controlType) {
                "counter" -> "Additional Items"
                "checkbox" -> "Add-ons"
                else -> "Selection"
            }
        }
        if (trimmed.equals(parentNodeName.trim(), ignoreCase = true)) {
            return "Customize Your Selection"
        }
        return trimmed
    }

    fun isGroupOptionalByName(group: DocumentNode): Boolean {
        val name = group.name.trim().lowercase()
        if (name.isBlank()) return true
        return name == "add on" ||
            name == "add-on" ||
            name == "addon" ||
            name == "add ons" ||
            name == "add-ons" ||
            name == "addons" ||
            name == "specials" ||
            name == "extras" ||
            name == "extra" ||
            name.contains("optional")
    }

    fun resolveSelectionEntry(
        group: DocumentNode,
        index: Int,
        selections: Map<String, String>
    ): Map.Entry<String, String>? {
        val storageKey = groupStorageKey(group, index)
        selections.entries.find { (key, _) ->
            key.trim().equals(storageKey, ignoreCase = true)
        }?.let { return it }

        val groupName = group.name.trim()
        if (groupName.isNotBlank()) {
            val gLower = groupName.lowercase()
            selections.entries.find { (key, _) ->
                val k = key.trim().lowercase()
                k.isNotBlank() && (
                    gLower == k ||
                        gLower.contains(k) ||
                        k.contains(gLower) ||
                        group.children.any { c ->
                            val cLower = c.name.lowercase()
                            cLower.contains(k) || k.contains(cLower)
                        }
                    )
            }?.let { return it }
        }

        // Fallback: match by selected option value belonging to this group's children
        return selections.entries.find { (key, value) ->
            !key.startsWith("__group_") &&
                value.isNotBlank() &&
                group.children.any { c ->
                    val cLower = c.name.lowercase()
                    val vLower = value.lowercase()
                    cLower.contains(vLower) || vLower.contains(cLower)
                }
        }
    }

    fun calculateOrderSummary(
        node: DocumentNode?,
        selections: Map<String, String>
    ): CalculatedOrderSummary {
        if (node == null) {
            return CalculatedOrderSummary(
                baseSetPrice = 0.0,
                items = emptyList(),
                total = 0.0,
                groupStates = emptyList(),
                isOrderReady = false,
                missingRequiredCount = 0
            )
        }

        val baseSetPrice = (node.price ?: 0.0).coerceAtLeast(0.0)
        val isSetPackage = baseSetPrice > 0.0
        val groups = node.children
        val totalGroups = groups.size

        var total = baseSetPrice
        val items = mutableListOf<Pair<String, Double>>()
        val rawStates = mutableListOf<SelectionGroupState>()

        groups.forEachIndexed { index, group ->
            val controlType = group.control?.lowercase()?.trim() ?: "radio"
            val storageKey = groupStorageKey(group, index)
            val displayTitle = displayGroupTitle(node.name, group, controlType)
            val selectionValue = resolveSelectionEntry(group, index, selections)?.value?.trim()

            val groupItems = mutableListOf<Pair<String, Double>>()
            val summaryLabels = mutableListOf<String>()
            var selectedCount = 0

            if (!selectionValue.isNullOrBlank()) {
                when (controlType) {
                    "checkbox" -> {
                        val selectedNames = selectionValue.split(",")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                        selectedNames.forEach { optName ->
                            val resolvedOptName = resolveBestOption(group, optName)
                            val option = group.children.find { it.name.equals(resolvedOptName, ignoreCase = true) }
                            val displayName = option?.name ?: resolvedOptName
                            val price = option?.price ?: 0.0
                            if (groupItems.none { it.first.equals(displayName, ignoreCase = true) }) {
                                groupItems.add(displayName to price)
                                summaryLabels.add(displayName)
                                selectedCount += 1
                            }
                        }
                    }

                    "counter" -> {
                        selectionValue.split(",")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .forEach { part ->
                                val kv = part.split(":")
                                val optName = if (kv.size >= 2) kv[0].trim() else part.replace(Regex("\\d+|x|X"), "").trim()
                                val qty = if (kv.size >= 2) {
                                    kv[1].trim().toIntOrNull() ?: 1
                                } else {
                                    Regex("\\d+").find(part)?.value?.toIntOrNull() ?: 1
                                }
                                if (qty > 0 && optName.isNotBlank()) {
                                    val resolvedOptName = resolveBestOption(group, optName)
                                    val option = group.children.find { it.name.equals(resolvedOptName, ignoreCase = true) }
                                    val unitPrice = option?.price ?: 0.0
                                    val totalPrice = unitPrice * qty
                                    val resolvedName = option?.name ?: resolvedOptName
                                    val displayName = if (qty > 1) "$resolvedName (x$qty)" else resolvedName
                                    if (groupItems.none { it.first.equals(displayName, ignoreCase = true) }) {
                                        groupItems.add(displayName to totalPrice)
                                        summaryLabels.add(displayName)
                                        selectedCount += qty
                                    }
                                }
                            }
                    }

                    else -> {
                        val resolvedOptName = resolveBestOption(group, selectionValue)
                        val option = group.children.find { it.name.equals(resolvedOptName, ignoreCase = true) }
                        val displayName = option?.name ?: resolvedOptName
                        val price = option?.price ?: 0.0
                        groupItems.add(displayName to price)
                        summaryLabels.add(displayName)
                        selectedCount = 1
                    }
                }
            }

            groupItems.forEach { item ->
                if (items.none { it.first.equals(item.first, ignoreCase = true) }) {
                    items.add(item)
                    total += item.second
                }
            }

            val isSatisfied = selectedCount > 0
            val isRequired = when {
                totalGroups == 1 -> true
                isSetPackage -> controlType == "radio" && !isGroupOptionalByName(group)
                else -> false
            }

            val selectedSummary = when {
                summaryLabels.isEmpty() -> null
                summaryLabels.size <= 2 -> summaryLabels.joinToString(", ")
                else -> "${summaryLabels.first()} +${summaryLabels.size - 1} more"
            }

            rawStates.add(
                SelectionGroupState(
                    index = index,
                    group = group,
                    storageKey = storageKey,
                    displayTitle = displayTitle,
                    controlType = controlType,
                    rawSelectionValue = selectionValue,
                    selectedSummary = selectedSummary,
                    selectedCount = selectedCount,
                    isSatisfied = isSatisfied,
                    isRequired = isRequired
                )
            )
        }

        val hasRequiredGroups = rawStates.any { it.isRequired }
        val missingRequiredCount = if (hasRequiredGroups) {
            rawStates.count { it.isRequired && !it.isSatisfied }
        } else {
            if (groups.isNotEmpty() && items.isEmpty()) 1 else 0
        }

        val isOrderReady = when {
            groups.isEmpty() -> true
            hasRequiredGroups -> missingRequiredCount == 0
            else -> items.isNotEmpty()
        }

        return CalculatedOrderSummary(
            baseSetPrice = baseSetPrice,
            items = items,
            total = total,
            groupStates = rawStates,
            isOrderReady = isOrderReady,
            missingRequiredCount = missingRequiredCount
        )
    }

    fun defaultExpandedGroupIndices(calculated: CalculatedOrderSummary): Set<Int> {
        if (calculated.groupStates.size <= 2) {
            return calculated.groupStates.map { it.index }.toSet()
        }
        val firstRequiredIncomplete = calculated.groupStates.firstOrNull { it.isRequired && !it.isSatisfied }?.index
        val fallbackFirst = calculated.groupStates.firstOrNull()?.index
        return calculated.groupStates.mapNotNull { state ->
            val defaultExpanded = state.isSatisfied ||
                state.group.children.size <= 2 ||
                state.index == (firstRequiredIncomplete ?: fallbackFirst)
            if (defaultExpanded) state.index else null
        }.toSet()
    }

    fun findMatchingGroup(
        calculated: CalculatedOrderSummary,
        query: String
    ): SelectionGroupState? {
        val cleaned = query.trim().lowercase()
            .removePrefix("open ")
            .removePrefix("show ")
            .removePrefix("expand ")
            .removePrefix("close ")
            .removePrefix("collapse ")
            .removePrefix("the ")
            .trim()
        if (cleaned.isBlank()) return null

        // 1. Exact match on raw group name, display title, or storage key
        calculated.groupStates.firstOrNull { state ->
            state.group.name.trim().equals(cleaned, ignoreCase = true) ||
                state.displayTitle.trim().equals(cleaned, ignoreCase = true) ||
                state.storageKey.trim().equals(cleaned, ignoreCase = true)
        }?.let { return it }

        // 2. Substring / partial match on group name or display title
        calculated.groupStates.firstOrNull { state ->
            val raw = state.group.name.trim().lowercase()
            val title = state.displayTitle.trim().lowercase()
            (raw.isNotBlank() && (raw.contains(cleaned) || cleaned.contains(raw))) ||
                (title.isNotBlank() && (title.contains(cleaned) || cleaned.contains(title)))
        }?.let { return it }

        // 3. Fallback: match a child option name belonging to a single group
        return calculated.groupStates.firstOrNull { state ->
            state.group.children.any { child ->
                val cName = child.name.trim().lowercase()
                cName == cleaned || (cName.isNotBlank() && (cName.contains(cleaned) || cleaned.contains(cName)))
            }
        }
    }
}
