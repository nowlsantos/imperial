package com.nowlsantos.imperial.domain.order

import com.nowlsantos.common.DocumentNode
import com.nowlsantos.common.UiTemplate
import com.nowlsantos.imperial.utils.buildPlacedOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SelectionOrderCalculatorTest {

    @Test
    fun setPackage_requiresRadioCourses_butAllowsOptionalCheckboxAndCounter() {
        val setMenu = DocumentNode(
            name = "The Imperial Breakfast",
            content = "Breakfast set",
            uiTemplate = UiTemplate.SELECTION_VIEW,
            price = 49.0,
            children = listOf(
                DocumentNode(
                    name = "Fresh Fruit Juice or Smoothie",
                    content = "",
                    control = "radio",
                    children = listOf(DocumentNode(name = "Fresh Orange Juice", content = ""))
                ),
                DocumentNode(
                    name = "Coffee or Tea",
                    content = "",
                    control = "radio",
                    children = listOf(DocumentNode(name = "Flat White", content = ""))
                ),
                DocumentNode(
                    name = "Bakery Basket",
                    content = "",
                    control = "checkbox",
                    maxSelections = 3,
                    children = listOf(DocumentNode(name = "Plain Croissant", content = ""))
                ),
                DocumentNode(
                    name = "Eggs Quantity",
                    content = "",
                    control = "counter",
                    children = listOf(DocumentNode(name = "Hash Brown", content = ""))
                )
            )
        )

        val partial = SelectionOrderCalculator.calculateOrderSummary(
            setMenu,
            mapOf("Fresh Fruit Juice or Smoothie" to "Fresh Orange Juice")
        )
        assertFalse(partial.isOrderReady)
        assertEquals(1, partial.missingRequiredCount)
        assertEquals(49.0, partial.total)

        val completeRadios = SelectionOrderCalculator.calculateOrderSummary(
            setMenu,
            mapOf(
                "Fresh Fruit Juice or Smoothie" to "Fresh Orange Juice",
                "Coffee or Tea" to "Flat White"
            )
        )
        assertTrue(completeRadios.isOrderReady)
        assertEquals(0, completeRadios.missingRequiredCount)
        assertEquals(2, completeRadios.items.size)
        assertEquals(49.0, completeRadios.total)
    }

    @Test
    fun multiDishCategoryWithoutSetPrice_allowsOrderingSingleDishWithoutBlockingUnrelatedGroups() {
        val freeRangeEggs = DocumentNode(
            name = "Free Range Eggs",
            content = "",
            uiTemplate = UiTemplate.SELECTION_VIEW,
            children = listOf(
                DocumentNode(
                    name = "Two Eggs Any Style",
                    content = "",
                    control = "radio",
                    children = listOf(DocumentNode(name = "Sunny side up", content = ""))
                ),
                DocumentNode(
                    name = "Omelette with Choice of Filling",
                    content = "",
                    control = "checkbox",
                    maxSelections = 3,
                    children = listOf(DocumentNode(name = "Gruyere Cheese", content = ""))
                )
            )
        )

        val empty = SelectionOrderCalculator.calculateOrderSummary(freeRangeEggs, emptyMap())
        assertFalse(empty.isOrderReady)

        val oneDishSelected = SelectionOrderCalculator.calculateOrderSummary(
            freeRangeEggs,
            mapOf("Two Eggs Any Style" to "Sunny side up")
        )
        assertTrue(oneDishSelected.isOrderReady)
        assertEquals(listOf("Sunny side up" to 0.0), oneDishSelected.items)
    }

    @Test
    fun unnamedGroupUsesStableStorageKeyAndTotalsCounterPrices() {
        val freshJuices = DocumentNode(
            name = "Fresh Juices & Smoothies",
            content = "",
            uiTemplate = UiTemplate.SELECTION_VIEW,
            children = listOf(
                DocumentNode(
                    name = "Juices, Smoothies and Fruits",
                    content = "",
                    children = listOf(DocumentNode(name = "Orange", content = "", price = 0.0))
                ),
                DocumentNode(
                    name = "",
                    content = "",
                    control = "counter",
                    children = listOf(
                        DocumentNode(name = "Seasonal Fruit Plate", content = "", price = 14.0),
                        DocumentNode(name = "Berry Bowl", content = "", price = 12.0)
                    )
                )
            )
        )

        val summary = SelectionOrderCalculator.calculateOrderSummary(
            freshJuices,
            mapOf(
                "Juices, Smoothies and Fruits" to "Orange",
                "__group_1" to "Seasonal Fruit Plate: 2"
            )
        )

        assertTrue(summary.isOrderReady)
        assertEquals("Additional Items", summary.groupStates[1].displayTitle)
        assertEquals(28.0, summary.total)
        assertEquals(listOf("Orange" to 0.0, "Seasonal Fruit Plate (x2)" to 28.0), summary.items)

        val placed = buildPlacedOrder(
            freshJuices,
            mapOf(
                "Juices, Smoothies and Fruits" to "Orange",
                "__group_1" to "Seasonal Fruit Plate: 2"
            )
        )
        assertEquals(28.0, placed.total)
        assertEquals(summary.items, placed.items)
    }

    @Test
    fun defaultExpandedGroupIndices_and_findMatchingGroup_handleCollapsedAccordions() {
        val dinnerMenu = DocumentNode(
            name = "Dinner Set",
            content = "",
            uiTemplate = UiTemplate.SELECTION_VIEW,
            price = 75.0,
            children = listOf(
                DocumentNode(
                    name = "Starter",
                    content = "",
                    control = "radio",
                    children = listOf(
                        DocumentNode(name = "Soup", content = ""),
                        DocumentNode(name = "Salad", content = ""),
                        DocumentNode(name = "Tartare", content = "")
                    )
                ),
                DocumentNode(
                    name = "Main Course",
                    content = "",
                    control = "radio",
                    children = listOf(
                        DocumentNode(name = "Sea Bass", content = ""),
                        DocumentNode(name = "Ribeye", content = ""),
                        DocumentNode(name = "Risotto", content = "")
                    )
                ),
                DocumentNode(
                    name = "Sides",
                    content = "",
                    control = "checkbox",
                    children = listOf(
                        DocumentNode(name = "Truffle Fries", content = ""),
                        DocumentNode(name = "Spinach", content = ""),
                        DocumentNode(name = "Broccolini", content = "")
                    )
                )
            )
        )

        val calculated = SelectionOrderCalculator.calculateOrderSummary(dinnerMenu, emptyMap())
        assertEquals(setOf(0), SelectionOrderCalculator.defaultExpandedGroupIndices(calculated))

        val sidesMatch = SelectionOrderCalculator.findMatchingGroup(calculated, "open Sides")
        assertEquals(2, sidesMatch?.index)
        assertEquals("Sides", sidesMatch?.displayTitle)

        val mainMatch = SelectionOrderCalculator.findMatchingGroup(calculated, "show Main")
        assertEquals(1, mainMatch?.index)

        val childFallbackMatch = SelectionOrderCalculator.findMatchingGroup(calculated, "Truffle Fries")
        assertEquals(2, childFallbackMatch?.index)
    }
}
