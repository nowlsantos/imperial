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
import io.mockk.verify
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
        val sentAudioChunks = CopyOnWriteArrayList<ByteArray>()
        val sentTexts = CopyOnWriteArrayList<Pair<String, Boolean>>()
        val sentToolResponses = CopyOnWriteArrayList<List<LiveFunctionResponse>>()

        @Volatile
        var closed = false
        var sendToolResponseHook: (suspend () -> Unit)? = null

        override val events: Flow<LiveServerEvent> = inbound.receiveAsFlow()
        override val isConnected: Boolean
            get() = !closed

        override suspend fun sendAudio(pcm16kChunk: ByteArray) {
            sentAudioChunks.add(pcm16kChunk)
        }
        override suspend fun sendAudioStreamEnd() {}

        override suspend fun sendText(text: String, turnComplete: Boolean) {
            sentTexts.add(text to turnComplete)
        }

        override suspend fun sendToolResponse(responses: List<LiveFunctionResponse>) {
            sendToolResponseHook?.invoke()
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
            every { captureEngine.hasRecordPermission() } returns true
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
            assertEquals("gemini-live-1", capturedConfig.get()?.modelName)
            assertEquals("en-GB", capturedConfig.get()?.languageCode)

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
            every { captureEngine.hasRecordPermission() } returns true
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
            every { captureEngine.hasRecordPermission() } returns true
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

    @Test
    fun standby_ignoresPreResponseTurnCompleteAndWaitsForSpokenConfirmationAcrossWatchdogTick() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.hasRecordPermission() } returns true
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

            // Simulate Gemini emitting turnComplete=true for the toolCall turn WHILE sendToolResponse is in flight
            fakeTransport.sendToolResponseHook = {
                fakeTransport.inbound.send(
                    LiveServerEvent.ServerContent(
                        audioChunks = emptyList(),
                        textParts = emptyList(),
                        turnComplete = true,
                        interrupted = false
                    )
                )
                kotlinx.coroutines.delay(kotlin.time.Duration.parse("50ms"))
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

            // User says "Standby Aris" -> standby_system tool call
            fakeTransport.inbound.send(
                LiveServerEvent.ToolCall(
                    listOf(
                        LiveFunctionCall(
                            id = "call_standby_race",
                            name = "standby_system",
                            args = emptyMap()
                        )
                    )
                )
            )
            awaitCondition { fakeTransport.sentToolResponses.isNotEmpty() }

            // Cross the 1000ms SpeakingWatchdog tick before confirmation audio arrives
            Thread.sleep(1150)
            assertEquals(GeminiLiveState.Speaking, manager.state.value)
            assertTrue("Watchdog must NOT close session prematurely after pre-response turnComplete", !fakeTransport.closed)

            // Confirmation audio arrives and plays out
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = listOf(byteArrayOf(9, 8, 7, 6)),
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

    @Test
    fun warmupSession_connectsTransportWithoutStartingAudioHardwareUntilStartSession() = runBlocking {
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.hasRecordPermission() } returns true
            every { captureEngine.startCaptureStream() } returns emptyFlow()

            val playbackQueue = Channel<ByteArray?>(Channel.UNLIMITED)
            val playbackState = MutableStateFlow(PlaybackState.Idle)
            val playbackEngine = mockk<AudioPlaybackEngine>(relaxed = true)
            every { playbackEngine.audioQueue } returns playbackQueue
            every { playbackEngine.playbackState } returns playbackState

            val fakeTransport = FakeTransport()
            var connectCount = 0
            val fakeClient = GeminiLiveClient {
                connectCount++
                fakeTransport
            }

            val manager = GeminiLiveManager(
                scope = managerScope,
                audioCaptureEngine = captureEngine,
                audioPlaybackEngine = playbackEngine,
                liveClient = fakeClient
            )

            manager.warmupSession()
            awaitCondition { connectCount == 1 }
            Thread.sleep(60)

            assertEquals(GeminiLiveState.Idle, manager.state.value)
            @Suppress("UNUSED_FLOW")
            verify(exactly = 0) { captureEngine.startCaptureStream() }
            verify(exactly = 0) { playbackEngine.startConsumer() }

            manager.startSession()
            awaitCondition {
                fakeTransport.sentTexts.any { it.second && it.first.contains("welcome message") }
            }
            assertEquals(1, connectCount)
            @Suppress("UNUSED_FLOW")
            verify(atLeast = 1) { captureEngine.startCaptureStream() }
            verify(atLeast = 1) { playbackEngine.startConsumer() }

            manager.shutdown()
            awaitCondition { fakeTransport.closed }
        } finally {
            managerScope.cancel()
        }
    }

    @Test
    fun startSession_withoutRecordPermission_setsErrorAndDoesNotConnect() = runBlocking {
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.hasRecordPermission() } returns false
            val playbackEngine = mockk<AudioPlaybackEngine>(relaxed = true)
            every { playbackEngine.audioQueue } returns Channel(Channel.UNLIMITED)
            every { playbackEngine.playbackState } returns MutableStateFlow(PlaybackState.Idle)

            var connectCount = 0
            val fakeClient = GeminiLiveClient {
                connectCount++
                FakeTransport()
            }

            val manager = GeminiLiveManager(
                scope = managerScope,
                audioCaptureEngine = captureEngine,
                audioPlaybackEngine = playbackEngine,
                liveClient = fakeClient
            )

            manager.startSession()
            Thread.sleep(60)

            assertEquals(0, connectCount)
            assertTrue(manager.state.value is GeminiLiveState.Error)
            verify(exactly = 0) { playbackEngine.startConsumer() }
            manager.shutdown()
        } finally {
            managerScope.cancel()
        }
    }

    @Test
    fun protocolDrop_whileSpeaking_resetsStateToIdleAndStopsEngines() = runBlocking {
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.hasRecordPermission() } returns true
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

            manager.startSession()
            awaitCondition { manager.state.value == GeminiLiveState.Speaking }

            // Simulate sudden WebSocket drop while Aris is in Speaking state
            fakeTransport.inbound.close()

            awaitCondition { manager.state.value == GeminiLiveState.Idle }
            verify(atLeast = 1) { playbackEngine.stopPlayback() }
            verify(atLeast = 1) { captureEngine.stopCapture() }
            manager.shutdown()
        } finally {
            managerScope.cancel()
        }
    }

    @Test
    fun bargeIn_streamsMicAudioWhileSpeaking_andFlushesPlaybackOnServerInterrupted() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val micChunks = Channel<ByteArray>(Channel.UNLIMITED)
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.hasRecordPermission() } returns true
            every { captureEngine.startCaptureStream() } returns micChunks.receiveAsFlow()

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

            manager.startSession()
            awaitCondition { manager.state.value == GeminiLiveState.Speaking }

            // Aris is actively streaming audio
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = listOf(byteArrayOf(1, 2, 3, 4)),
                    textParts = emptyList(),
                    turnComplete = false,
                    interrupted = false
                )
            )
            awaitCondition { playbackQueue.tryReceive().getOrNull() != null }
            playbackState.value = PlaybackState.Playing

            // Guest speaks over Aris while Aris is Speaking -> full-duplex audio must stream to Gemini
            micChunks.send(byteArrayOf(11, 22, 33, 44))
            awaitCondition { fakeTransport.sentAudioChunks.isNotEmpty() }

            // Gemini detects barge-in and sends interrupted=true
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = emptyList(),
                    textParts = emptyList(),
                    turnComplete = false,
                    interrupted = true
                )
            )

            awaitCondition { manager.state.value == GeminiLiveState.Listening }
            verify(atLeast = 1) { playbackEngine.interruptPlayback() }

            manager.shutdown()
            micChunks.close()
            Unit
        } finally {
            managerScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun bargeIn_manualInterruptAssistant_flushesPlaybackAndDropsTrailingTurnAudio() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.hasRecordPermission() } returns true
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

            manager.startSession()
            awaitCondition { manager.state.value == GeminiLiveState.Speaking }

            // Aris begins speaking Turn 1 (turnComplete = false)
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = listOf(byteArrayOf(1, 2)),
                    textParts = emptyList(),
                    turnComplete = false,
                    interrupted = false
                )
            )
            awaitCondition { playbackQueue.tryReceive().getOrNull() != null }
            playbackState.value = PlaybackState.Playing

            // Guest taps mic button to interrupt Aris
            manager.interruptAssistant()
            playbackState.value = PlaybackState.Idle

            assertEquals(GeminiLiveState.Listening, manager.state.value)
            verify(atLeast = 1) { playbackEngine.interruptPlayback() }

            // Trailing stale chunk from Turn 1 arrives before Turn 1 completes -> must be dropped
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = listOf(byteArrayOf(9, 9)),
                    textParts = emptyList(),
                    turnComplete = false,
                    interrupted = false
                )
            )
            Thread.sleep(60)
            assertEquals(GeminiLiveState.Listening, manager.state.value)
            assertEquals(null, playbackQueue.tryReceive().getOrNull())

            // Turn 1 finishes on server, clearing discard guard
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = emptyList(),
                    textParts = emptyList(),
                    turnComplete = true,
                    interrupted = false
                )
            )
            Thread.sleep(40)
            assertEquals(GeminiLiveState.Listening, manager.state.value)

            // Next turn's audio plays normally
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = listOf(byteArrayOf(7, 8)),
                    textParts = emptyList(),
                    turnComplete = false,
                    interrupted = false
                )
            )
            awaitCondition { playbackQueue.tryReceive().getOrNull() != null }
            assertEquals(GeminiLiveState.Speaking, manager.state.value)

            manager.shutdown()
        } finally {
            managerScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun bargeIn_toolCallCancellation_skipsCancelledToolResponse() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.hasRecordPermission() } returns true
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
            val toolStarted = Channel<Unit>(1)
            manager.onNavigate = {
                toolStarted.trySend(Unit)
                kotlinx.coroutines.delay(kotlin.time.Duration.parse("5s"))
                "Opened Spa"
            }

            manager.startSession()
            awaitCondition { manager.state.value == GeminiLiveState.Speaking }
            fakeTransport.inbound.send(
                LiveServerEvent.ServerContent(emptyList(), emptyList(), turnComplete = true, interrupted = false)
            )
            awaitCondition { manager.state.value == GeminiLiveState.Listening }

            // Trigger slow tool call, then cancel it via ToolCallCancellation
            fakeTransport.inbound.send(
                LiveServerEvent.ToolCall(
                    listOf(
                        LiveFunctionCall(
                            id = "call_cancel_1",
                            name = "navigate_to",
                            args = mapOf("target" to JsonPrimitive("Spa and Wellness"))
                        )
                    )
                )
            )
            toolStarted.receive()

            fakeTransport.inbound.send(LiveServerEvent.ToolCallCancellation(ids = listOf("call_cancel_1")))
            awaitCondition { manager.state.value == GeminiLiveState.Listening }
            Thread.sleep(60)
            assertTrue("Cancelled tool call must not send a stale toolResponse", fakeTransport.sentToolResponses.isEmpty())

            manager.shutdown()
        } finally {
            managerScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun sessionResumption_goAwayHotSwapsTransportWithSavedHandleWithoutReGreeting() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.hasRecordPermission() } returns true
            every { captureEngine.startCaptureStream() } returns emptyFlow()

            val playbackQueue = Channel<ByteArray?>(Channel.UNLIMITED)
            val playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
            val playbackEngine = mockk<AudioPlaybackEngine>(relaxed = true)
            every { playbackEngine.audioQueue } returns playbackQueue
            every { playbackEngine.playbackState } returns playbackState

            val transport1 = FakeTransport()
            val transport2 = FakeTransport()
            val configs = CopyOnWriteArrayList<GeminiLiveModelConfig>()
            val fakeClient = GeminiLiveClient { config ->
                configs.add(config)
                if (configs.size == 1) transport1 else transport2
            }

            val manager = GeminiLiveManager(
                scope = managerScope,
                audioCaptureEngine = captureEngine,
                audioPlaybackEngine = playbackEngine,
                liveClient = fakeClient
            )

            manager.startSession()
            awaitCondition { transport1.sentTexts.any { it.second && it.first.contains("welcome message") } }

            transport1.inbound.send(
                LiveServerEvent.ServerContent(emptyList(), emptyList(), turnComplete = true, interrupted = false)
            )
            awaitCondition { manager.state.value == GeminiLiveState.Listening }

            // Server issues a resumable handle, then sends GoAway
            transport1.inbound.send(
                LiveServerEvent.SessionResumptionUpdate(newHandle = "resume_tok_123", resumable = true)
            )
            Thread.sleep(40)
            transport1.inbound.send(LiveServerEvent.GoAway(timeLeft = "15s"))

            // Manager should seamlessly hot-swap to transport2 with saved handle and NO duplicate welcome greeting
            awaitCondition { configs.size == 2 && transport1.closed }
            assertEquals(null, configs[0].sessionResumptionHandle)
            assertEquals("resume_tok_123", configs[1].sessionResumptionHandle)
            assertEquals(GeminiLiveState.Listening, manager.state.value)
            assertTrue("Resumed session must not re-send welcome greeting", transport2.sentTexts.isEmpty())

            // Verify resumed session actively receives events
            transport2.inbound.send(
                LiveServerEvent.ServerContent(
                    audioChunks = listOf(byteArrayOf(3, 4)),
                    textParts = emptyList(),
                    turnComplete = false,
                    interrupted = false
                )
            )
            awaitCondition { playbackQueue.tryReceive().getOrNull() != null }
            assertEquals(GeminiLiveState.Speaking, manager.state.value)

            manager.shutdown()
            awaitCondition { transport2.closed }
        } finally {
            managerScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun sessionResumption_transportDropWithHandle_recoversAutomatically() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val captureEngine = mockk<AudioCaptureEngine>(relaxed = true)
            every { captureEngine.hasRecordPermission() } returns true
            every { captureEngine.startCaptureStream() } returns emptyFlow()

            val playbackQueue = Channel<ByteArray?>(Channel.UNLIMITED)
            val playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
            val playbackEngine = mockk<AudioPlaybackEngine>(relaxed = true)
            every { playbackEngine.audioQueue } returns playbackQueue
            every { playbackEngine.playbackState } returns playbackState

            val transport1 = FakeTransport()
            val transport2 = FakeTransport()
            val configs = CopyOnWriteArrayList<GeminiLiveModelConfig>()
            val fakeClient = GeminiLiveClient { config ->
                configs.add(config)
                if (configs.size == 1) transport1 else transport2
            }

            val manager = GeminiLiveManager(
                scope = managerScope,
                audioCaptureEngine = captureEngine,
                audioPlaybackEngine = playbackEngine,
                liveClient = fakeClient
            )

            manager.startSession()
            awaitCondition { transport1.sentTexts.any { it.second && it.first.contains("welcome message") } }
            transport1.inbound.send(
                LiveServerEvent.ServerContent(emptyList(), emptyList(), turnComplete = true, interrupted = false)
            )
            awaitCondition { manager.state.value == GeminiLiveState.Listening }

            // Save resumption token, then abruptly drop transport1
            transport1.inbound.send(
                LiveServerEvent.SessionResumptionUpdate(newHandle = "resume_drop_456", resumable = true)
            )
            Thread.sleep(40)
            transport1.inbound.close()

            // Manager should auto-recover onto transport2 with the saved handle
            awaitCondition { configs.size == 2 }
            assertEquals("resume_drop_456", configs[1].sessionResumptionHandle)
            assertEquals(GeminiLiveState.Listening, manager.state.value)
            assertTrue("Recovered transport must remain open", !transport2.closed)

            manager.shutdown()
            awaitCondition { transport2.closed }
        } finally {
            managerScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
