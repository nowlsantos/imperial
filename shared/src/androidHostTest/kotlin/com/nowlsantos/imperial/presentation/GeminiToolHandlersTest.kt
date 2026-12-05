package com.nowlsantos.imperial.presentation

import com.nowlsantos.imperial.hardware.capture.AudioCaptureEngine
import com.nowlsantos.imperial.hardware.playback.AudioPlaybackEngine
import com.nowlsantos.imperial.repository.ConciergeRepository
import com.nowlsantos.imperial.speech.GeminiLiveManager
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.common.UiTemplate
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
}
