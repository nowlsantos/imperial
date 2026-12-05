package com.nowlsantos.imperial.speech

import com.nowlsantos.imperial.hardware.capture.AudioCaptureEngine
import com.nowlsantos.imperial.hardware.playback.AudioPlaybackEngine
import com.nowlsantos.imperial.hardware.playback.PlaybackState
import com.nowlsantos.imperial.speech.live.GeminiLiveClient
import com.nowlsantos.imperial.speech.live.GeminiLiveModelConfig
import com.nowlsantos.imperial.speech.live.LiveFunctionCall
import com.nowlsantos.imperial.speech.live.LiveFunctionResponse
import com.nowlsantos.imperial.speech.live.LiveServerEvent
import com.nowlsantos.imperial.speech.live.LiveSessionTransport
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference

@OptIn(ExperimentalCoroutinesApi::class)
class GeminiLiveManagerTest {

    private class FakeTransport : LiveSessionTransport {
        val inbound = Channel<LiveServerEvent>(Channel.UNLIMITED)
        val sentTexts = CopyOnWriteArrayList<Pair<String, Boolean>>()
        val sentToolResponses = CopyOnWriteArrayList<List<LiveFunctionResponse>>()

        @Volatile
        var closed = false

        override val events: Flow<LiveServerEvent> = inbound.receiveAsFlow()
        override val isConnected: Boolean
            get() = !closed

        override suspend fun sendAudio(pcm16kChunk: ByteArray) {}
        override suspend fun sendAudioStreamEnd() {}

        override suspend fun sendText(text: String, turnComplete: Boolean) {
            sentTexts.add(text to turnComplete)
        }

        override suspend fun sendToolResponse(responses: List<LiveFunctionResponse>) {
            sentToolResponses.add(responses)
        }

        override suspend fun close() {
            closed = true
            inbound.close()
        }
    }

    private fun awaitCondition(timeoutMs: Long = 3000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(15)
        }
        assertTrue("Condition was not met within ${timeoutMs}ms", condition())
    }

    @Test
    fun startSession_connectsWithGemini38Live_triggersGreeting_andDispatchesToolCall() = runBlocking {
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.startCaptureStream() } returns emptyFlow()

            val playbackQueue = Channel<ByteArray?>(Channel.UNLIMITED)
            val playbackState = MutableStateFlow(PlaybackState.Idle)
            val playbackEngine = mockk<AudioPlaybackEngine>(relaxed = true)
            every { playbackEngine.audioQueue } returns playbackQueue
            every { playbackEngine.playbackState } returns playbackState

            val fakeTransport = FakeTransport()
            val capturedConfig = AtomicReference<GeminiLiveModelConfig?>(null)
            val fakeClient = GeminiLiveClient { config ->
                capturedConfig.set(config)
                fakeTransport
            }

            val manager = GeminiLiveManager(
                scope = managerScope,
                audioCaptureEngine = captureEngine,
                audioPlaybackEngine = playbackEngine,
                liveClient = fakeClient
            )

            val navigatedTarget = AtomicReference<String?>(null)
            manager.onNavigate = { target ->
                navigatedTarget.set(target)
                "Opened $target"
            }

            manager.startSession()
            awaitCondition {
                fakeTransport.sentTexts.any { it.second && it.first.contains("welcome message") }
            }
            assertEquals("gemini-3.8-live", capturedConfig.get()?.modelName)

            // Complete welcome greeting turn so manager transitions from Speaking -> Listening
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = emptyList(),
                    textParts = emptyList(),
                    turnComplete = true,
                    interrupted = false
                )
            )
            awaitCondition { manager.state.value == GeminiLiveState.Listening }

            manager.sendContextUpdate("Current screen: Home")
            awaitCondition {
                fakeTransport.sentTexts.any { !it.second && it.first.contains("SYSTEM MEMORY SYNC") }
            }

            fakeTransport.inbound.send(
                LiveServerEvent.ToolCall(
                    listOf(
                        LiveFunctionCall(
                            id = "call_99",
                            name = "navigate_to",
                            args = mapOf("target" to JsonPrimitive("Spa and Wellness"))
                        )
                    )
                )
            )
            awaitCondition { fakeTransport.sentToolResponses.isNotEmpty() }

            assertEquals("Spa and Wellness", navigatedTarget.get())
            val response = fakeTransport.sentToolResponses[0][0]
            assertEquals("call_99", response.id)
            assertEquals("navigate_to", response.name)
            assertEquals("Opened Spa and Wellness", response.result)

            manager.stopSession(reWarmup = false)
            awaitCondition { fakeTransport.closed }
        } finally {
            managerScope.cancel()
        }
    }

    @Test
    fun standby_waitsForConfirmationAudioPlaybackDrainBeforeClosingSession() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.startCaptureStream() } returns emptyFlow()

            val playbackQueue = Channel<ByteArray?>(Channel.UNLIMITED)
            val playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
            val playbackEngine = mockk<AudioPlaybackEngine>(relaxed = true)
            every { playbackEngine.audioQueue } returns playbackQueue
            every { playbackEngine.playbackState } returns playbackState

            val fakeTransport = FakeTransport()
            val fakeClient = GeminiLiveClient { fakeTransport }

            val manager = GeminiLiveManager(
                scope = managerScope,
                audioCaptureEngine = captureEngine,
                audioPlaybackEngine = playbackEngine,
                liveClient = fakeClient
            )
            manager.onStandby = {
                manager.requestStandbyAfterPlayback()
            }

            manager.startSession()
            awaitCondition {
                fakeTransport.sentTexts.any { it.second && it.first.contains("welcome message") }
            }

            // Complete welcome greeting turn so manager transitions to Listening
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = emptyList(),
                    textParts = emptyList(),
                    turnComplete = true,
                    interrupted = false
                )
            )
            awaitCondition { manager.state.value == GeminiLiveState.Listening }

            // User says "Standby Aris" -> Gemini invokes standby_system
            fakeTransport.inbound.send(
                LiveServerEvent.ToolCall(
                    listOf(
                        LiveFunctionCall(
                            id = "call_standby",
                            name = "standby_system",
                            args = emptyMap()
                        )
                    )
                )
            )
            awaitCondition { fakeTransport.sentToolResponses.isNotEmpty() }
            val standbyResponse = fakeTransport.sentToolResponses[0][0]
            assertEquals("standby_system", standbyResponse.name)
            assertTrue(standbyResponse.result.contains("Entering standby mode"))
            assertTrue(standbyResponse.result.contains("standby confirmation"))

            // Simulate Gemini streaming confirmation audio chunks and turnComplete BEFORE playbackState flips to Playing
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = listOf(byteArrayOf(1, 2, 3, 4)),
                    textParts = emptyList(),
                    turnComplete = false,
                    interrupted = false
                )
            )
            // Drain queue as AudioPlaybackEngine does right before setting PlaybackState.Playing
            awaitCondition { playbackQueue.tryReceive().getOrNull() != null }

            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = emptyList(),
                    textParts = emptyList(),
                    turnComplete = true,
                    interrupted = false
                )
            )

            // Give protocol coroutine a moment to process turnComplete; must NOT close before audio plays!
            Thread.sleep(100)
            assertEquals(GeminiLiveState.Speaking, manager.state.value)
            assertTrue("Session must stay open until standby confirmation finishes playing", !fakeTransport.closed)

            // Playback engine enters Playing, then drains to Idle
            playbackState.value = PlaybackState.Playing
            Thread.sleep(50)
            assertEquals(GeminiLiveState.Speaking, manager.state.value)
            assertTrue(!fakeTransport.closed)

            playbackState.value = PlaybackState.Idle
            awaitCondition { manager.state.value == GeminiLiveState.Idle && fakeTransport.closed }
        } finally {
            managerScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun standby_nudgesSpokenConfirmationWhenToolTurnCompletesWithoutAudio() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.startCaptureStream() } returns emptyFlow()

            val playbackQueue = Channel<ByteArray?>(Channel.UNLIMITED)
            val playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
            val playbackEngine = mockk<AudioPlaybackEngine>(relaxed = true)
            every { playbackEngine.audioQueue } returns playbackQueue
            every { playbackEngine.playbackState } returns playbackState

            val fakeTransport = FakeTransport()
            val fakeClient = GeminiLiveClient { fakeTransport }

            val manager = GeminiLiveManager(
                scope = managerScope,
                audioCaptureEngine = captureEngine,
                audioPlaybackEngine = playbackEngine,
                liveClient = fakeClient
            )
            manager.onStandby = {
                manager.requestStandbyAfterPlayback()
            }

            manager.startSession()
            awaitCondition {
                fakeTransport.sentTexts.any { it.second && it.first.contains("welcome message") }
            }

            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = emptyList(),
                    textParts = emptyList(),
                    turnComplete = true,
                    interrupted = false
                )
            )
            awaitCondition { manager.state.value == GeminiLiveState.Listening }

            // Gemini invokes standby_system and sends an empty turnComplete without audio
            fakeTransport.inbound.send(
                LiveServerEvent.ToolCall(
                    listOf(
                        LiveFunctionCall(
                            id = "call_standby_silent",
                            name = "standby_system",
                            args = emptyMap()
                        )
                    )
                )
            )
            awaitCondition { fakeTransport.sentToolResponses.isNotEmpty() }

            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = emptyList(),
                    textParts = emptyList(),
                    turnComplete = true,
                    interrupted = false
                )
            )

            // Manager must NOT close silently; it must nudge Gemini to speak confirmation
            awaitCondition {
                fakeTransport.sentTexts.any { it.second && it.first.contains("entering standby mode") }
            }
            assertEquals(GeminiLiveState.Speaking, manager.state.value)
            assertTrue("Session must remain open for nudged standby speech", !fakeTransport.closed)

            // Now Gemini streams the confirmation audio and drains
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = listOf(byteArrayOf(5, 6, 7, 8)),
                    textParts = emptyList(),
                    turnComplete = true,
                    interrupted = false
                )
            )
            awaitCondition { playbackQueue.tryReceive().getOrNull() != null }
            playbackState.value = PlaybackState.Playing
            Thread.sleep(40)
            assertTrue(!fakeTransport.closed)

            playbackState.value = PlaybackState.Idle
            awaitCondition { manager.state.value == GeminiLiveState.Idle && fakeTransport.closed }
        } finally {
            managerScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
