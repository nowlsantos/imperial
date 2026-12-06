package com.nowlsantos.imperial.ui.component

import androidx.compose.runtime.Composable
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.utils.Logger

@Composable
fun RibbonHub(
    nodes: List<DocumentNode>,
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    isStreaming: Boolean = false,
    voiceVolume: Float = 0f,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onNodeClick: (DocumentNode) -> Unit,
    onPenchatClick: () -> Unit = {},
    onMicClick: () -> Unit = {}
) {
    Logger.d("RibbonHub rendering ${nodes.size} nodes: ${nodes.map { it.name }}", "RIBBON_HUB")

    ImperialDashboardHub(
        nodes = nodes,
        isListening = isListening,
        isSpeaking = isSpeaking,
        isStreaming = isStreaming,
        voiceVolume = voiceVolume,
        scrollEvent = scrollEvent,
        onScrollStatusChanged = onScrollStatusChanged,
        onNodeClick = onNodeClick,
        onPenchatClick = onPenchatClick,
        onMicClick = onMicClick
    )
}
