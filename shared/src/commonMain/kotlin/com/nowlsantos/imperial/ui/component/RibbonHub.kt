package com.nowlsantos.imperial.ui.component

import androidx.compose.runtime.Composable
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.utils.Logger

@Composable
fun RibbonHub(
    nodes: List<DocumentNode>,
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    isStreaming: Boolean = false,
    voiceVolume: Float = 0f,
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
        onNodeClick = onNodeClick,
        onPenchatClick = onPenchatClick,
        onMicClick = onMicClick
    )
}
