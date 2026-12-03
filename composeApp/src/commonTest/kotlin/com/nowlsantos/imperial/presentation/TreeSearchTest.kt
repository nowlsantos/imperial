package com.nowlsantos.imperial.presentation

import com.nowlsantos.imperial.domain.navigation.NodeNavigationEngine
import com.nowlsantos.common.UiTemplate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TreeSearchTest {

    private val navigationEngine = NodeNavigationEngine()

    @Test
    fun exact_category_match_for_Media_returns_Media_category_grid_node() {
        val root = TestTreeFixture.rootHome
        val path = navigationEngine.findPathToNode("Media", root)

        assertNotNull(path, "Path should not be null for 'Media'")
        assertEquals(2, path.size) // [Home, Media]
        assertEquals("Home", path[0].name)
        assertEquals("Media", path[1].name)
        assertEquals(UiTemplate.CATEGORY_GRID, path[1].uiTemplate)
    }

    @Test
    fun deep_item_match_for_CNN_International_returns_full_ancestry_stack() {
        val root = TestTreeFixture.rootHome
        val path = navigationEngine.findPathToNode("CNN International", root)

        assertNotNull(path, "Path should not be null for 'CNN International'")
        assertEquals(4, path.size) // [Home, Media, TV, CNN International]
        assertEquals("Home", path[0].name)
        assertEquals("Media", path[1].name)
        assertEquals("TV", path[2].name)
        assertEquals("CNN International", path[3].name)
        assertEquals(UiTemplate.DETAIL_VIEW, path[3].uiTemplate)
    }

    @Test
    fun keyword_search_for_congee_resolves_to_Cantonese_Breakfast_parent_selection_view() {
        val root = TestTreeFixture.rootHome
        val path = navigationEngine.findPathToNode("congee", root)

        assertNotNull(path, "Path should not be null for keyword 'congee'")
        assertTrue(path.any { it.name == "Cantonese Breakfast" })
        val selectionNode = path.find { it.uiTemplate == UiTemplate.SELECTION_VIEW }
        assertNotNull(selectionNode, "Path should contain a SELECTION_VIEW node")
        assertEquals("Cantonese Breakfast", selectionNode.name)
    }

    @Test
    fun in_room_dining_search_resolves_to_In_Room_Dining_Ordering_node() {
        val root = TestTreeFixture.rootHome
        val path1 = navigationEngine.findPathToNode("In-room dining", root)
        assertNotNull(path1, "Path should not be null for 'In-room dining'")
        assertEquals("In-Room Dining Ordering", path1.last().name)

        val path2 = navigationEngine.findPathToNode("In Room Dining", root)
        assertNotNull(path2, "Path should not be null for 'In Room Dining'")
        assertEquals("In-Room Dining Ordering", path2.last().name)
    }

    @Test
    fun exact_name_search_for_CNN_International_does_not_return_first_sibling_BBC_World_News() {
        val root = TestTreeFixture.rootHome
        val path = navigationEngine.findPathToNode("CNN International", root)

        assertNotNull(path)
        assertEquals("CNN International", path.last().name)
        assertNotEquals("BBC World News", path.last().name)
    }

    @Test
    fun exact_category_match_for_Spa_and_Wellness_returns_Spa_and_Wellness_node() {
        val root = TestTreeFixture.rootHome
        val path = navigationEngine.findPathToNode("Spa and Wellness", root)

        assertNotNull(path)
        assertEquals("Spa and Wellness", path.last().name)
        assertEquals(UiTemplate.CATEGORY_GRID, path.last().uiTemplate)
    }

    @Test
    fun search_for_non_existent_topic_returns_null() {
        val root = TestTreeFixture.rootHome
        val path = navigationEngine.findPathToNode("Mars Exploration Shuttle", root)

        assertNull(path, "Path should be null for non-existent topic")
    }
}
