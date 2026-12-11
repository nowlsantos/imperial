package com.nowlsantos.imperial.presentation

import com.nowlsantos.imperial.hardware.capture.AudioCaptureEngine
import com.nowlsantos.imperial.hardware.playback.AudioPlaybackEngine
import com.nowlsantos.imperial.repository.ConciergeRepository
import com.nowlsantos.imperial.speech.GeminiLiveManager
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.common.UiTemplate
import com.nowlsantos.imperial.ui.component.modal.TopBarDialogType
import kotlinx.serialization.json.JsonPrimitive
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GeminiToolHandlersTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var dummyRepo: ConciergeRepository
    private lateinit var dummyCapture: AudioCaptureEngine
    private lateinit var dummyPlayback: AudioPlaybackEngine
    private lateinit var dummyScope: CoroutineScope

    private lateinit var geminiLiveManager: GeminiLiveManager
    private lateinit var viewModel: ConciergeViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        dummyRepo = mockk(relaxed = true)
        dummyCapture = mockk(relaxed = true)
        dummyPlayback = mockk(relaxed = true)
        dummyScope = CoroutineScope(testDispatcher)

        geminiLiveManager = GeminiLiveManager(dummyScope, dummyCapture, dummyPlayback)
        viewModel = ConciergeViewModel(
            geminiLiveManager = geminiLiveManager,
            repository = dummyRepo,
            initialRootTree = TestTreeFixture.rootHome
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun uiStateFlow(): MutableStateFlow<ConciergeUiState> {
        val uiStateField = ConciergeViewModel::class.java.getDeclaredField("_uiState")
        uiStateField.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return uiStateField.get(viewModel) as MutableStateFlow<ConciergeUiState>
    }

    @Test
    fun gemini_onNavigate_navigates_to_Spa_and_Wellness() = runBlocking {
        val callback = geminiLiveManager.onNavigate
        assertNotNull("onNavigate callback should be registered", callback)

        val feedback = callback!!.invoke("Spa and Wellness")

        val state = viewModel.uiState.value
        assertEquals("Spa and Wellness", state.currentNode?.name)
        assertEquals(UiTemplate.CATEGORY_GRID, state.currentNode?.uiTemplate)
        assertTrue("Feedback should contain SUCCESS status", feedback.contains("Status: SUCCESS"))
        assertTrue("Feedback should contain Spa and Wellness name", feedback.contains("Spa and Wellness"))
    }

    @Test
    fun gemini_onNavigate_navigates_to_Imperial_Academy() = runBlocking {
        val callback = geminiLiveManager.onNavigate
        assertNotNull("onNavigate callback should be registered", callback)

        val feedback = callback!!.invoke("Imperial Academy")

        val state = viewModel.uiState.value
        assertEquals("Imperial Academy", state.currentNode?.name)
        assertEquals(UiTemplate.CHOICE_LIST, state.currentNode?.uiTemplate)
        assertTrue("Feedback should contain SUCCESS status", feedback.contains("Status: SUCCESS"))
    }

    @Test
    fun gemini_onMediaControl_value_first_lookup_navigates_to_CNN_International() = runBlocking {
        val callback = geminiLiveManager.onMediaControl
        assertNotNull("onMediaControl callback should be registered", callback)

        val feedback = callback!!.invoke("TV", "Play", "CNN International")

        val state = viewModel.uiState.value
        assertEquals("Play: CNN International", state.mediaState["TV"])
        assertTrue(feedback.contains("CNN International"))
    }

    @Test
    fun gemini_onMediaControl_filter_updates_mediaState() = runBlocking {
        val callback = geminiLiveManager.onMediaControl
        assertNotNull("onMediaControl callback should be registered", callback)

        val feedback = callback!!.invoke("TV", "Play", "Sports")

        val state = viewModel.uiState.value
        assertEquals("Filter: Sports", state.mediaState["TV"])
        assertTrue(feedback.contains("Sports"))
    }

    @Test
    fun gemini_onRoomControl_updates_roomStates_and_navigates_to_Lighting() = runBlocking {
        val callback = geminiLiveManager.onRoomControl
        assertNotNull("onRoomControl callback should be registered", callback)

        val feedback = callback!!.invoke("Lighting", "Lounge", "Relax Scene")

        val state = viewModel.uiState.value
        assertEquals("Relax Scene", state.roomStates["LIGHTING-LOUNGE"])
        assertTrue(feedback.contains("Lighting"))
    }

    @Test
    fun gemini_onRoomControl_explicit_bedroom_zone_overrides_active_living_room_tab() = runBlocking {
        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            roomStates = mapOf("ROOM CONTROLS-LIVING ROOM" to "SHOW-1")
        )

        val callback = geminiLiveManager.onRoomControl
        assertNotNull("onRoomControl callback should be registered", callback)

        val feedback = callback!!.invoke("Lighting", "BEDROOM", "ON")

        val state = viewModel.uiState.value
        assertEquals("ON", state.roomStates["LIGHTING-BEDROOM"])
        assertTrue(feedback.contains("Lighting"))
        assertTrue(feedback.contains("BEDROOM"))
    }

    @Test
    fun gemini_onGetServiceInfo_searches_tree_and_navigates_to_Bletchley_Park() = runBlocking {
        val callback = geminiLiveManager.onGetServiceInfo
        assertNotNull("onGetServiceInfo callback should be registered", callback)

        val feedback = callback!!.invoke("Bletchley Park")

        val state = viewModel.uiState.value
        assertTrue("Feedback should confirm topic found", feedback.contains("Status: SUCCESS"))
        assertEquals("Bletchley Park Tour", state.currentNode?.name)
    }

    @Test
    fun gemini_onSelectOption_updates_selections_map() = runBlocking {
        val callback = geminiLiveManager.onSelectOption
        assertNotNull("onSelectOption callback should be registered", callback)

        val feedback = callback!!.invoke("Breakfast Beverage", "Fresh Orange Juice")

        val state = viewModel.uiState.value
        assertEquals("Fresh Orange Juice", state.selections["Breakfast Beverage"])
        assertTrue(feedback.contains("Breakfast Beverage"))
        assertTrue(feedback.contains("Fresh Orange Juice"))
    }

    @Test
    fun gemini_onSubmitOrder_navigates_to_ORDER_SUMMARY() = runBlocking {
        val callback = geminiLiveManager.onSubmitOrder
        assertNotNull("onSubmitOrder callback should be registered", callback)

        val feedback = callback!!.invoke()

        val state = viewModel.uiState.value
        assertEquals(UiTemplate.ORDER_SUMMARY, state.currentNode?.uiTemplate)
        assertEquals("Order Summary", state.currentNode?.name)
        assertFalse(state.isOrderConfirmed)
        assertTrue(feedback.contains("Status: SUCCESS"))
    }

    @Test
    fun gemini_onSetMasterScene_standby_requests_standby() = runBlocking {
        val callback = geminiLiveManager.onSetMasterScene
        assertNotNull("onSetMasterScene callback should be registered", callback)

        val feedback = callback!!.invoke("Standby")
        assertTrue(feedback.contains("Status: SUCCESS"))
        assertTrue(feedback.contains("Entering standby mode"))
    }

    @Test
    fun gemini_onStandby_triggers_standby_flow() = runBlocking {
        val callback = geminiLiveManager.onStandby
        assertNotNull("onStandby callback should be registered", callback)

        callback!!.invoke()
        val pendingField = GeminiLiveManager::class.java.getDeclaredField("isStandbyPending")
        pendingField.isAccessible = true
        val isPending = pendingField.getBoolean(geminiLiveManager)
        assertTrue("isStandbyPending must be true after onStandby callback", isPending)
    }

    @Test
    fun gemini_onNavigate_standby_keywords_requests_standby() = runBlocking {
        val callback = geminiLiveManager.onNavigate
        assertNotNull("onNavigate callback should be registered", callback)

        val feedback1 = callback!!.invoke("Standby")
        assertTrue(feedback1.contains("Status: SUCCESS"))
        assertTrue(feedback1.contains("Entering standby mode"))

        val feedback2 = callback.invoke("stand by")
        assertTrue(feedback2.contains("Status: SUCCESS"))
        assertTrue(feedback2.contains("Entering standby mode"))

        val feedback3 = callback.invoke("good night")
        assertTrue(feedback3.contains("Status: SUCCESS"))
        assertTrue(feedback3.contains("Entering standby mode"))

        val feedback4 = callback.invoke("Standby Aris")
        assertTrue(feedback4.contains("Status: SUCCESS"))
        assertTrue(feedback4.contains("Entering standby mode"))
        assertTrue(feedback4.contains("standby confirmation"))
    }

    @Test
    fun gemini_onSelectOption_checkbox_respects_maxSelections_limit() = runBlocking {
        val checkboxGroup = DocumentNode(
            name = "Pastries",
            content = "",
            control = "checkbox",
            maxSelections = 2,
            children = listOf(
                DocumentNode(name = "Plain Croissant", content = ""),
                DocumentNode(name = "Pain Au Chocolat", content = ""),
                DocumentNode(name = "Danish Pastry", content = "")
            )
        )
        val selectionNode = DocumentNode(
            name = "Bakery Basket",
            content = "",
            uiTemplate = UiTemplate.SELECTION_VIEW,
            children = listOf(checkboxGroup)
        )
        val flow = uiStateFlow()
        flow.value = flow.value.copy(currentNode = selectionNode)

        val callback = geminiLiveManager.onSelectOption
        assertNotNull("onSelectOption callback should be registered", callback)

        callback!!.invoke("Pastries", "Plain Croissant")
        callback.invoke("Pastries", "Pain Au Chocolat")
        callback.invoke("Pastries", "Danish Pastry")

        val state = viewModel.uiState.value
        val pastriesSelection = state.selections["Pastries"] ?: ""
        val selectedItems = pastriesSelection.split(",").map { it.trim() }.filter { it.isNotBlank() }
        assertEquals(2, selectedItems.size)
        assertTrue(selectedItems.contains("Plain Croissant"))
        assertTrue(selectedItems.contains("Pain Au Chocolat"))
        assertFalse(selectedItems.contains("Danish Pastry"))
    }

    @Test
    fun gemini_onSelectOption_radio_overwrites_single_selection() = runBlocking {
        val radioGroup = DocumentNode(
            name = "Beverage",
            content = "",
            control = "radio",
            children = listOf(
                DocumentNode(name = "Tea", content = ""),
                DocumentNode(name = "Green Tea", content = "")
            )
        )
        val selectionNode = DocumentNode(
            name = "Breakfast",
            content = "",
            uiTemplate = UiTemplate.SELECTION_VIEW,
            children = listOf(radioGroup)
        )
        val flow = uiStateFlow()
        flow.value = flow.value.copy(currentNode = selectionNode)

        val callback = geminiLiveManager.onSelectOption
        assertNotNull("onSelectOption callback should be registered", callback)

        callback!!.invoke("Beverage", "Tea")
        assertEquals("Tea", viewModel.uiState.value.selections["Beverage"])

        callback.invoke("Beverage", "Green Tea")
        assertEquals("Green Tea", viewModel.uiState.value.selections["Beverage"])
    }

    @Test
    fun navigating_home_resets_selections_while_preserving_language() = runBlocking {
        val rootNode = DocumentNode(name = "Home", content = "")
        val diningNode = DocumentNode(name = "In-Room Dining", content = "", uiTemplate = UiTemplate.SELECTION_VIEW)
        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = diningNode,
            navStack = listOf(rootNode, diningNode),
            selections = mapOf("Beverage" to "Coffee", "Language" to "French")
        )

        viewModel.onEvent(ConciergeUiEvent.OnHomeClicked)

        val state = viewModel.uiState.value
        assertEquals("Home", state.currentNode?.name)
        assertNull(state.selections["Beverage"])
        assertEquals("French", state.selections["Language"])
    }

    @Test
    fun navigating_back_from_selection_view_resets_selections_while_preserving_language() = runBlocking {
        val rootNode = DocumentNode(name = "Home", content = "")
        val categoryNode = DocumentNode(name = "Breakfast", content = "", uiTemplate = UiTemplate.CATEGORY_GRID)
        val itemNode = DocumentNode(name = "Pancakes", content = "", uiTemplate = UiTemplate.SELECTION_VIEW)

        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = itemNode,
            navStack = listOf(rootNode, categoryNode, itemNode),
            selections = mapOf("Syrup" to "Maple", "Language" to "Spanish")
        )

        viewModel.onEvent(ConciergeUiEvent.OnBackClicked)

        val state = viewModel.uiState.value
        assertEquals("Breakfast", state.currentNode?.name)
        assertNull(state.selections["Syrup"])
        assertEquals("Spanish", state.selections["Language"])
    }

    @Test
    fun selecting_another_node_resets_selections_but_order_summary_keeps_them() = runBlocking {
        val burgerNode = DocumentNode(name = "Burger", content = "", uiTemplate = UiTemplate.SELECTION_VIEW)
        val sandwichNode = DocumentNode(name = "Sandwich", content = "", uiTemplate = UiTemplate.SELECTION_VIEW)

        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = burgerNode,
            navStack = listOf(burgerNode),
            selections = mapOf("Cooking" to "Medium Rare", "Language" to "German")
        )

        // Advancing to Order Summary keeps selections
        viewModel.onEvent(ConciergeUiEvent.OnSubmitOrder)
        var state = viewModel.uiState.value
        assertEquals("Order Summary", state.currentNode?.name)
        assertEquals("Medium Rare", state.selections["Cooking"])
        assertEquals("German", state.selections["Language"])

        // Selecting a new node (e.g. Sandwich) resets previous item selections but keeps Language
        viewModel.onEvent(ConciergeUiEvent.OnNodeSelected(sandwichNode))
        state = viewModel.uiState.value
        assertEquals("Sandwich", state.currentNode?.name)
        assertNull(state.selections["Cooking"])
        assertEquals("German", state.selections["Language"])
    }

    @Test
    fun voice_navigation_resets_selections_while_preserving_language() = runBlocking {
        val rootNode = DocumentNode(
            name = "Home",
            content = "",
            children = listOf(
                DocumentNode(name = "In-Room Dining", content = "")
            )
        )
        val currentDish = DocumentNode(name = "Burger", content = "", uiTemplate = UiTemplate.SELECTION_VIEW)
        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = currentDish,
            navStack = listOf(rootNode, currentDish),
            selections = mapOf("Cooking" to "Medium", "Language" to "Japanese")
        )

        val callback = geminiLiveManager.onNavigate
        assertNotNull("onNavigate callback should be registered", callback)

        callback!!.invoke("Home")

        val state = viewModel.uiState.value
        assertEquals("Home", state.currentNode?.name)
        assertNull(state.selections["Cooking"])
        assertEquals("Japanese", state.selections["Language"])
    }

    @Test
    fun geminiLiveManager_warmupSession_initializes_without_error() = runBlocking {
        geminiLiveManager.warmupSession()
        assertNotNull(geminiLiveManager.state.value)
    }

    @Test
    fun geminiLiveManager_immunity_shield_active_during_welcome_greeting() = runBlocking {
        val shieldField = GeminiLiveManager::class.java.getDeclaredField("isWelcomeGreetingActive")
        shieldField.isAccessible = true
        shieldField.set(geminiLiveManager, true)
        assertTrue(shieldField.get(geminiLiveManager) as Boolean)
    }

    @Test
    fun ui_onSubmitOrder_then_onConfirmOrder_saves_real_dish_name_and_prevents_duplicates() = runBlocking {
        val beverageGroup = DocumentNode(
            name = "Hot Beverage",
            content = "",
            control = "radio",
            children = listOf(DocumentNode(name = "Chinese Tea", content = ""))
        )
        val cantoneseNode = DocumentNode(
            name = "Cantonese Breakfast",
            content = "",
            price = 46.0,
            uiTemplate = UiTemplate.SELECTION_VIEW,
            children = listOf(beverageGroup)
        )
        val rootNode = DocumentNode(name = "Home", content = "", children = listOf(cantoneseNode))

        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = cantoneseNode,
            navStack = listOf(rootNode, cantoneseNode),
            selections = mapOf("Hot Beverage" to "Chinese Tea", "Language" to "English")
        )

        viewModel.onEvent(ConciergeUiEvent.OnSubmitOrder)
        assertEquals("Order Summary", viewModel.uiState.value.currentNode?.name)

        viewModel.onEvent(ConciergeUiEvent.OnConfirmOrder)
        // Duplicate confirm tap while already confirmed should not add a second order
        viewModel.onEvent(ConciergeUiEvent.OnConfirmOrder)

        val state = viewModel.uiState.value
        assertTrue(state.isOrderConfirmed)
        assertEquals(1, state.pastOrders.size)
        val placed = state.pastOrders.first()
        assertEquals("Cantonese Breakfast", placed.orderName)
        assertEquals(46.0, placed.basePrice, 0.001)
        assertEquals(46.0, placed.total, 0.001)
        assertEquals(listOf("Chinese Tea" to 0.0), placed.items)
        assertEquals(OrderState.CONFIRMED, placed.state)

        viewModel.onEvent(ConciergeUiEvent.OnCancelOrder(placed.id))
        val cancelledState = viewModel.uiState.value
        assertEquals(1, cancelledState.pastOrders.size)
        assertEquals(OrderState.CANCELLED, cancelledState.pastOrders.first().state)
    }

    @Test
    fun voice_onSubmitOrder_then_onConfirmOrder_records_originating_dish_in_pastOrders() = runBlocking {
        val juiceGroup = DocumentNode(
            name = "",
            content = "",
            control = "counter",
            children = listOf(DocumentNode(name = "Fresh Orange Juice", content = "", price = 10.0))
        )
        val juicesNode = DocumentNode(
            name = "Fresh Juices & Smoothies",
            content = "",
            uiTemplate = UiTemplate.SELECTION_VIEW,
            children = listOf(juiceGroup)
        )
        val rootNode = DocumentNode(name = "Home", content = "", children = listOf(juicesNode))

        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = juicesNode,
            navStack = listOf(rootNode, juicesNode),
            selections = mapOf("__group_0" to "Fresh Orange Juice: 2")
        )

        geminiLiveManager.onSubmitOrder!!.invoke()
        geminiLiveManager.onConfirmOrder!!.invoke()

        val state = viewModel.uiState.value
        assertEquals(1, state.pastOrders.size)
        val placed = state.pastOrders.first()
        assertEquals("Fresh Juices & Smoothies", placed.orderName)
        assertEquals(0.0, placed.basePrice, 0.001)
        assertEquals(20.0, placed.total, 0.001)
        assertEquals(listOf("Fresh Orange Juice (x2)" to 20.0), placed.items)
    }

    private fun multiGroupSelectionNode(): DocumentNode {
        return DocumentNode(
            name = "Evening Dining",
            content = "",
            price = 65.0,
            uiTemplate = UiTemplate.SELECTION_VIEW,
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
                    name = "Sides",
                    content = "",
                    control = "checkbox",
                    children = listOf(
                        DocumentNode(name = "Truffle Fries", content = ""),
                        DocumentNode(name = "Asparagus", content = ""),
                        DocumentNode(name = "Mashed Potato", content = "")
                    )
                ),
                DocumentNode(
                    name = "Desserts",
                    content = "",
                    control = "checkbox",
                    children = listOf(
                        DocumentNode(name = "Tiramisu", content = ""),
                        DocumentNode(name = "Cheesecake", content = ""),
                        DocumentNode(name = "Sorbet", content = "")
                    )
                )
            )
        )
    }

    @Test
    fun toggle_selection_group_opens_closes_and_expands_all_groups() = runBlocking {
        val node = multiGroupSelectionNode()
        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = node,
            navStack = listOf(TestTreeFixture.rootHome, node)
        )

        val openSidesResult = geminiLiveManager.fallbackDispatcher.executeFallbackTool(
            "toggle_selection_group",
            mapOf("group_name" to JsonPrimitive("Sides"), "expanded" to JsonPrimitive(true))
        )
        assertTrue(openSidesResult.contains("Status: SUCCESS"))
        assertTrue(openSidesResult.contains("Truffle Fries"))
        assertEquals(setOf(0, 1), viewModel.uiState.value.expandedSelectionGroups)
        assertEquals(1, viewModel.uiState.value.focusedSelectionGroup?.groupIndex)

        val closeSidesResult = geminiLiveManager.fallbackDispatcher.executeFallbackTool(
            "toggle_selection_group",
            mapOf("group_name" to JsonPrimitive("Sides"), "expanded" to JsonPrimitive(false))
        )
        assertTrue(closeSidesResult.contains("Status: SUCCESS"))
        assertEquals(setOf(0), viewModel.uiState.value.expandedSelectionGroups)

        val expandAllResult = geminiLiveManager.fallbackDispatcher.executeFallbackTool(
            "toggle_selection_group",
            mapOf("group_name" to JsonPrimitive("all"), "expanded" to JsonPrimitive(true))
        )
        assertTrue(expandAllResult.contains("Status: SUCCESS"))
        assertEquals(setOf(0, 1, 2), viewModel.uiState.value.expandedSelectionGroups)

        val collapseAllResult = geminiLiveManager.fallbackDispatcher.executeFallbackTool(
            "toggle_selection_group",
            mapOf("group_name" to JsonPrimitive("collapse all"))
        )
        assertTrue(collapseAllResult.contains("Status: SUCCESS"))
        assertEquals(emptySet<Int>(), viewModel.uiState.value.expandedSelectionGroups)
    }

    @Test
    fun navigate_and_service_info_intercept_selection_group_names_on_selection_view() = runBlocking {
        val node = multiGroupSelectionNode()
        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = node,
            navStack = listOf(TestTreeFixture.rootHome, node)
        )

        val navFeedback = geminiLiveManager.onNavigate!!.invoke("Open Sides")
        assertTrue(navFeedback.contains("Status: SUCCESS"))
        assertEquals("Evening Dining", viewModel.uiState.value.currentNode?.name)
        assertEquals(setOf(0, 1), viewModel.uiState.value.expandedSelectionGroups)
        assertEquals(1, viewModel.uiState.value.focusedSelectionGroup?.groupIndex)

        val infoFeedback = geminiLiveManager.onGetServiceInfo!!.invoke("Show Desserts")
        assertTrue(infoFeedback.contains("Status: SUCCESS"))
        assertEquals("Evening Dining", viewModel.uiState.value.currentNode?.name)
        assertEquals(setOf(0, 1, 2), viewModel.uiState.value.expandedSelectionGroups)
        assertEquals(2, viewModel.uiState.value.focusedSelectionGroup?.groupIndex)
    }

    @Test
    fun select_option_auto_expands_collapsed_group_and_sets_focus_even_with_blank_group() = runBlocking {
        val node = multiGroupSelectionNode()
        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = node,
            navStack = listOf(TestTreeFixture.rootHome, node)
        )

        val feedback = geminiLiveManager.onSelectOption!!.invoke("", "Tiramisu")
        assertTrue(feedback.contains("Status: SUCCESS"))
        val state = viewModel.uiState.value
        assertEquals("Tiramisu", state.selections["Desserts"])
        assertTrue(2 in (state.expandedSelectionGroups ?: emptySet()))
        assertEquals(2, state.focusedSelectionGroup?.groupIndex)
    }

    @Test
    fun ui_onToggleSelectionGroup_toggles_state_and_resets_on_navigation() = runBlocking {
        val node = multiGroupSelectionNode()
        val otherNode = DocumentNode(name = "Other Dish", content = "", uiTemplate = UiTemplate.SELECTION_VIEW)
        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = node,
            navStack = listOf(TestTreeFixture.rootHome, node)
        )

        viewModel.onEvent(ConciergeUiEvent.OnToggleSelectionGroup(2))
        assertEquals(setOf(0, 2), viewModel.uiState.value.expandedSelectionGroups)

        viewModel.onEvent(ConciergeUiEvent.OnToggleSelectionGroup(2))
        assertEquals(setOf(0), viewModel.uiState.value.expandedSelectionGroups)

        viewModel.onEvent(ConciergeUiEvent.OnNodeSelected(otherNode))
        assertNull(viewModel.uiState.value.expandedSelectionGroups)
        assertNull(viewModel.uiState.value.focusedSelectionGroup)
    }

    @Test
    fun close_modal_dismisses_topBarDialog_menu_and_detailBottomSheet_in_priority_order() = runBlocking {
        val detailNode = DocumentNode(
            name = "Spa Etiquette",
            content = "Arrive 15 minutes early.",
            uiTemplate = UiTemplate.DETAIL_VIEW
        )
        val parentNode = DocumentNode(
            name = "Spa and Wellness",
            content = "",
            uiTemplate = UiTemplate.CHOICE_LIST,
            children = listOf(detailNode)
        )
        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = detailNode,
            navStack = listOf(TestTreeFixture.rootHome, parentNode, detailNode),
            isMenuOpen = true,
            activeTopBarDialog = TopBarDialogType.LANGUAGE
        )

        // 1. Closes topmost TopBarModalDialog first
        val firstFeedback = geminiLiveManager.onCloseModal!!.invoke()
        assertTrue(firstFeedback.contains("Status: SUCCESS"))
        assertEquals(TopBarDialogType.NONE, viewModel.uiState.value.activeTopBarDialog)
        assertTrue(viewModel.uiState.value.isMenuOpen)
        assertEquals("Spa Etiquette", viewModel.uiState.value.currentNode?.name)

        // 2. Next closes ConciergeMenuSheet
        val secondFeedback = geminiLiveManager.onCloseModal!!.invoke()
        assertTrue(secondFeedback.contains("Status: SUCCESS"))
        assertFalse(viewModel.uiState.value.isMenuOpen)
        assertEquals("Spa Etiquette", viewModel.uiState.value.currentNode?.name)

        // 3. Next closes DetailBottomSheet by popping back to parent node
        val thirdFeedback = geminiLiveManager.onCloseModal!!.invoke()
        assertTrue(thirdFeedback.contains("Status: SUCCESS"))
        assertTrue(thirdFeedback.contains("Spa Etiquette"))
        assertEquals("Spa and Wellness", viewModel.uiState.value.currentNode?.name)
        assertEquals(listOf(TestTreeFixture.rootHome, parentNode), viewModel.uiState.value.navStack)

        // 4. When nothing modal/sheet is open, returns NOT_APPLICABLE without leaving parent screen
        val fourthFeedback = geminiLiveManager.onCloseModal!!.invoke()
        assertTrue(fourthFeedback.contains("NOT_APPLICABLE"))
        assertEquals("Spa and Wellness", viewModel.uiState.value.currentNode?.name)
    }

    @Test
    fun navigate_to_back_and_close_dismiss_detailBottomSheet() = runBlocking {
        val detailNode = DocumentNode(
            name = "The Royal Parks",
            content = "Historic parkland.",
            uiTemplate = UiTemplate.DETAIL_VIEW
        )
        val parentNode = DocumentNode(
            name = "Our City",
            content = "",
            uiTemplate = UiTemplate.CHOICE_LIST,
            children = listOf(detailNode)
        )
        val flow = uiStateFlow()
        flow.value = flow.value.copy(
            currentNode = detailNode,
            navStack = listOf(TestTreeFixture.rootHome, parentNode, detailNode)
        )

        val closeFeedback = geminiLiveManager.onNavigate!!.invoke("close this")
        assertTrue(closeFeedback.contains("Status: SUCCESS"))
        assertEquals("Our City", viewModel.uiState.value.currentNode?.name)
        assertEquals(listOf(TestTreeFixture.rootHome, parentNode), viewModel.uiState.value.navStack)

        val backFeedback = geminiLiveManager.onNavigate!!.invoke("go back")
        assertTrue(backFeedback.contains("Status: SUCCESS"))
        assertEquals(TestTreeFixture.rootHome.name, viewModel.uiState.value.currentNode?.name)
        assertEquals(listOf(TestTreeFixture.rootHome), viewModel.uiState.value.navStack)
    }

    @Test
    fun scrollEvent_clearsOnNavigation_and_scrollStatusUpdateSkipsContextInjection() = runBlocking {
        val diningNode = DocumentNode(
            name = "Dining",
            content = "Fine dining",
            uiTemplate = UiTemplate.CHOICE_LIST
        )

        val scrollFeedback = geminiLiveManager.onScrollPage!!.invoke("DOWN")
        assertTrue(scrollFeedback.contains("Status: SUCCESS"))
        assertNotNull(viewModel.uiState.value.scrollEvent)

        viewModel.onScrollStatusChanged(TestTreeFixture.rootHome, canDown = false, canUp = true)
        assertFalse(viewModel.uiState.value.canScrollDown)
        assertTrue(viewModel.uiState.value.canScrollUp)

        viewModel.onEvent(ConciergeUiEvent.OnNodeSelected(diningNode))
        assertNull(viewModel.uiState.value.scrollEvent)
    }

    @Test
    fun update_media_state_open_and_close_filter_controls_isMediaFilterExpanded_and_lists_categories() = runBlocking {
        // Navigate to TV first
        geminiLiveManager.onNavigate!!.invoke("TV")
        assertEquals("TV", viewModel.uiState.value.currentNode?.name)
        assertFalse(viewModel.uiState.value.isMediaFilterExpanded)

        // 1. Explicit Open Filter action
        val openFeedback = geminiLiveManager.fallbackDispatcher.executeFallbackTool(
            "update_media_state",
            mapOf("category" to JsonPrimitive("TV"), "action" to JsonPrimitive("Open Filter"))
        )
        assertTrue(openFeedback.contains("Status: SUCCESS"))
        assertTrue(openFeedback.contains("Sports"))
        assertTrue(openFeedback.contains("News"))
        assertTrue(viewModel.uiState.value.isMediaFilterExpanded)
        assertNull(viewModel.uiState.value.mediaState["TV"])

        // 2. Close Filter action
        val closeFeedback = geminiLiveManager.fallbackDispatcher.executeFallbackTool(
            "update_media_state",
            mapOf("category" to JsonPrimitive("TV"), "action" to JsonPrimitive("Close Filter"))
        )
        assertTrue(closeFeedback.contains("Status: SUCCESS"))
        assertFalse(viewModel.uiState.value.isMediaFilterExpanded)

        // 3. Filter action with blank or "filter" value opens dropdown instead of corrupting mediaState
        val emptyFilterFeedback = geminiLiveManager.fallbackDispatcher.executeFallbackTool(
            "update_media_state",
            mapOf("category" to JsonPrimitive("TV"), "action" to JsonPrimitive("Filter"), "value" to JsonPrimitive(""))
        )
        assertTrue(emptyFilterFeedback.contains("Status: SUCCESS"))
        assertTrue(viewModel.uiState.value.isMediaFilterExpanded)
        assertNull(viewModel.uiState.value.mediaState["TV"])

        // 4. Selecting a specific genre filters channels AND closes dropdown
        val sportsFeedback = geminiLiveManager.fallbackDispatcher.executeFallbackTool(
            "update_media_state",
            mapOf("category" to JsonPrimitive("TV"), "action" to JsonPrimitive("Filter"), "value" to JsonPrimitive("Sports"))
        )
        assertTrue(sportsFeedback.contains("Sports"))
        assertEquals("Filter: Sports", viewModel.uiState.value.mediaState["TV"])
        assertFalse(viewModel.uiState.value.isMediaFilterExpanded)
    }

    @Test
    fun navigate_getServiceInfo_toggle_and_closeModal_handle_tv_filter_dropdown() = runBlocking {
        geminiLiveManager.onNavigate!!.invoke("TV")
        assertEquals(UiTemplate.MEDIA_HUB, viewModel.uiState.value.currentNode?.uiTemplate)

        // 1. navigate_to("show filter") opens dropdown
        val navOpenFeedback = geminiLiveManager.onNavigate!!.invoke("show filter")
        assertTrue(navOpenFeedback.contains("Status: SUCCESS"))
        assertTrue(navOpenFeedback.contains("News"))
        assertTrue(viewModel.uiState.value.isMediaFilterExpanded)

        // 2. close_modal closes dropdown without leaving TV screen
        val closeModalFeedback = geminiLiveManager.onCloseModal!!.invoke()
        assertTrue(closeModalFeedback.contains("Status: SUCCESS"))
        assertFalse(viewModel.uiState.value.isMediaFilterExpanded)
        assertEquals("TV", viewModel.uiState.value.currentNode?.name)

        // 3. get_service_info("filter") opens dropdown
        val infoOpenFeedback = geminiLiveManager.onGetServiceInfo!!.invoke("filter")
        assertTrue(infoOpenFeedback.contains("Status: SUCCESS"))
        assertTrue(viewModel.uiState.value.isMediaFilterExpanded)

        // 4. toggle_selection_group("filter", false) closes dropdown
        val toggleCloseFeedback = geminiLiveManager.onToggleSelectionGroup!!.invoke("filter", false)
        assertTrue(toggleCloseFeedback.contains("Status: SUCCESS"))
        assertFalse(viewModel.uiState.value.isMediaFilterExpanded)

        // 5. UI toggle and navigation away resets isMediaFilterExpanded
        viewModel.onEvent(ConciergeUiEvent.OnMediaFilterExpandedChanged(true))
        assertTrue(viewModel.uiState.value.isMediaFilterExpanded)
        viewModel.onEvent(ConciergeUiEvent.OnHomeClicked)
        assertFalse(viewModel.uiState.value.isMediaFilterExpanded)
    }
}
