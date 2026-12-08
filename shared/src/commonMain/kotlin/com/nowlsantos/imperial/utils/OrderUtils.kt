package com.nowlsantos.imperial.utils

import com.nowlsantos.common.DocumentNode
import com.nowlsantos.common.UiTemplate
import com.nowlsantos.imperial.domain.order.SelectionOrderCalculator
import com.nowlsantos.imperial.presentation.ActionDefaultText
import com.nowlsantos.imperial.presentation.PlacedOrder

private val NON_ALNUM_REGEX = Regex("[^a-z0-9]")

fun resolveOrderNode(
    currentNode: DocumentNode?,
    navStack: List<DocumentNode> = emptyList()
): DocumentNode? {
    val originNode = navStack.lastOrNull {
        it.uiTemplate != UiTemplate.ORDER_SUMMARY &&
            !it.name.equals(ActionDefaultText.ORDER_SUMMARY.value, ignoreCase = true)
    }
    return when {
        currentNode == null -> originNode
        currentNode.name.equals(ActionDefaultText.ORDER_SUMMARY.value, ignoreCase = true) && originNode != null ->
            currentNode.copy(
                name = originNode.name,
                price = currentNode.price ?: originNode.price,
                children = currentNode.children.ifEmpty { originNode.children }
            )
        else -> currentNode
    }
}

fun buildPlacedOrder(
    node: DocumentNode?,
    selections: Map<String, String>,
    navStack: List<DocumentNode> = emptyList()
): PlacedOrder {
    val resolvedNode = resolveOrderNode(node, navStack)
    val summary = SelectionOrderCalculator.calculateOrderSummary(resolvedNode, selections)
    val explicitName = resolvedNode?.name
        ?.takeIf { it.isNotBlank() && !it.equals(ActionDefaultText.ORDER_SUMMARY.value, ignoreCase = true) }
    val orderName = explicitName ?: "In-Room Dining Order"
    return PlacedOrder(
        orderName = orderName,
        items = summary.items,
        total = summary.total,
        basePrice = summary.baseSetPrice,
        hasDefaultOrderName = explicitName == null,
        lineItems = summary.lineItems
    )
}

fun resolveBestOption(group: DocumentNode, rawOption: String): String {
    val q = rawOption.lowercase().trim()
    group.children.find { it.name.lowercase() == q }?.let { return it.name }
    group.children.find { it.name.lowercase().contains(q) || q.contains(it.name.lowercase()) }?.let { return it.name }
    val qTokens = q.split(NON_ALNUM_REGEX).filter { it.isNotBlank() }
    var bestMatch: DocumentNode? = null
    var maxOverlap = 0
    group.children.forEach { child ->
        val cTokens = child.name.lowercase().split(NON_ALNUM_REGEX).filter { it.isNotBlank() }
        val overlap = qTokens.count { qt -> cTokens.any { ct -> ct == qt || ct.contains(qt) || qt.contains(ct) } }
        if (overlap > maxOverlap) {
            maxOverlap = overlap
            bestMatch = child
        }
    }
    return bestMatch?.name ?: rawOption
}
