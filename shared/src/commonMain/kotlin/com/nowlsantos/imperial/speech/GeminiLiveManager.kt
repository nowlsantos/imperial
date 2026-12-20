package com.nowlsantos.imperial.speech

import com.nowlsantos.imperial.AppConfig
import com.nowlsantos.imperial.domain.tool.ToolCallDispatcher
import com.nowlsantos.imperial.domain.tool.ToolExecutionResult
import com.nowlsantos.imperial.hardware.capture.AudioCaptureEngine
import com.nowlsantos.imperial.hardware.playback.AudioPlaybackEngine
import com.nowlsantos.imperial.hardware.playback.PlaybackState
import com.nowlsantos.imperial.platform.PlatformLock
import com.nowlsantos.imperial.platform.createPlatformHttpClientEngine
import com.nowlsantos.imperial.platform.currentTimeMillis
import com.nowlsantos.imperial.platform.ioDispatcher
import com.nowlsantos.imperial.platform.platformSynchronized
import com.nowlsantos.imperial.speech.config.ArisSystemPrompt
import com.nowlsantos.imperial.speech.config.GeminiToolDeclarations
import com.nowlsantos.imperial.speech.live.GeminiLiveClient
import com.nowlsantos.imperial.speech.live.GeminiLiveConnectionException
import com.nowlsantos.imperial.speech.live.GeminiLiveModelConfig
import com.nowlsantos.imperial.speech.live.KtorGeminiLiveClient
import com.nowlsantos.imperial.speech.live.LiveFunctionResponse
import com.nowlsantos.imperial.speech.live.LiveServerEvent
import com.nowlsantos.imperial.speech.live.LiveSessionTransport
import com.nowlsantos.imperial.speech.tool.GeminiToolDispatcher
import com.nowlsantos.imperial.utils.Logger
import com.nowlsantos.common.DocumentNode
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.WebSockets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

sealed interface GeminiLiveState {
    data object Idle : GeminiLiveState
    data object Connecting : GeminiLiveState
    data object Listening : GeminiLiveState
    data object Speaking : GeminiLiveState
    data class Error(val message: String) : GeminiLiveState
}

/**
 * GEMINI LIVE MANAGER
 * Direct Ktor WebSocket native audio-streaming voice session manager for Gemini Live (gemini-live-1).
 * Features full-duplex barge-in, seamless session resumption, and fast watchdog recovery.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GeminiLiveManager(
    private val scope: CoroutineScope,
    private val audioCaptureEngine: AudioCaptureEngine,
    private val audioPlaybackEngine: AudioPlaybackEngine,
    private val toolDispatcher: ToolCallDispatcher? = null,
    private val liveClient: GeminiLiveClient? = null,
    private val bargeInEnabled: Boolean = true
) {
    private val _state = MutableStateFlow<GeminiLiveState>(GeminiLiveState.Idle)
    val state: StateFlow<GeminiLiveState> = _state.asStateFlow()

    @Volatile
    private var session: LiveSessionTransport? = null
    private var connectJob: Job? = null
    private var reconnectJob: Job? = null
    private var protocolJob: Job? = null
    private var stateObserverJob: Job? = null
    private var silenceTimeoutJob: Job? = null
    private var unmuteJob: Job? = null
    private val activeToolJobs = mutableSetOf<Job>()
    private val activeToolJobsById = mutableMapOf<String, Job>()
    private val cancelledToolCallIds = mutableSetOf<String>()
    private val toolExecutionMutex = Mutex()
    private var captureJob: Job? = null
    @Volatile
    private var ownedFallbackHttpClient: HttpClient? = null
    private val fallbackLiveClient: GeminiLiveClient by lazy {
        val wsClient = HttpClient(createPlatformHttpClientEngine()) {
            install(WebSockets) {
                pingIntervalMillis = 20_000L
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000L
            }
        }
        ownedFallbackHttpClient = wsClient
        KtorGeminiLiveClient(
            httpClient = wsClient,
            apiKey = AppConfig.GEMINI_API_KEY
        )
    }

    @Volatile
    private var isStandbyPending = false

    @Volatile
    private var awaitingStandbyToolResponseSend = false

    @Volatile
    private var pendingToolExecutions = 0

    @Volatile
    private var hasNudgedStandbySpeech = false

    @Volatile
    private var hasPlaybackEnteredActiveForTurn = false

    @Volatile
    private var isServerTurnComplete = true

    @Volatile
    private var hasReceivedAudioForTurn = false

    @Volatile
    private var speakingEnteredAtMillis = 0L

    @Volatile
    private var isWelcomeGreetingActive = false

    @Volatile
    private var discardAudioUntilTurnReset = false

    @Volatile
    private var resumptionHandle: String? = null

    @Volatile
    private var resumptionHandleSavedAtMillis = 0L

    @Volatile
    private var isResumingSession = false

    @Volatile
    private var consecutiveReconnectFailures = 0

    @Volatile
    private var cachedDirectoryRoot: DocumentNode? = null

    @Volatile
    private var cachedDirectoryPrompt: String = ""

    private val audioStateLock = PlatformLock()

    companion object {
        // Gemini Live resumption tokens expire after 2 hours; rotate/expire locally at 110 minutes.
        private const val RESUMPTION_HANDLE_MAX_AGE_MS = 110L * 60L * 1000L
        private const val MAX_RECONNECT_ATTEMPTS = 2
    }

    /**
     * Dynamic Root Node Provider.
     */
    var getRootNode: (() -> DocumentNode?)? = null

    /**
     * Callback triggered as soon as Aris begins streaming speech audio for a turn.
     */
    var onAudioSpeechStarted: (() -> Unit)? = null

    val fallbackDispatcher = GeminiToolDispatcher()

    // Fallback lambdas
    var onSpokenTextReceived: ((String) -> Unit)?
        get() = fallbackDispatcher.onSpokenTextReceived
        set(value) { fallbackDispatcher.onSpokenTextReceived = value }
    var onNavigate: (suspend (String) -> String)?
        get() = fallbackDispatcher.onNavigate
        set(value) { fallbackDispatcher.onNavigate = value }
    var onScrollPage: (suspend (String) -> String)?
        get() = fallbackDispatcher.onScrollPage
        set(value) { fallbackDispatcher.onScrollPage = value }
    var onSetTheme: ((Boolean) -> Unit)?
        get() = fallbackDispatcher.onSetTheme
        set(value) { fallbackDispatcher.onSetTheme = value }
    var onRoomControl: (suspend (String, String, String) -> String)?
        get() = fallbackDispatcher.onRoomControl
        set(value) { fallbackDispatcher.onRoomControl = value }
    var onMediaControl: (suspend (String, String, String) -> String)?
        get() = fallbackDispatcher.onMediaControl
        set(value) { fallbackDispatcher.onMediaControl = value }
    var onGetServiceInfo: (suspend (String) -> String)?
        get() = fallbackDispatcher.onGetServiceInfo
        set(value) { fallbackDispatcher.onGetServiceInfo = value }
    var onSelectOption: (suspend (String, String) -> String)?
        get() = fallbackDispatcher.onSelectOption
        set(value) { fallbackDispatcher.onSelectOption = value }
    var onToggleSelectionGroup: (suspend (String, Boolean) -> String)?
        get() = fallbackDispatcher.onToggleSelectionGroup
        set(value) { fallbackDispatcher.onToggleSelectionGroup = value }
    var onSubmitOrder: (suspend () -> String)?
        get() = fallbackDispatcher.onSubmitOrder
        set(value) { fallbackDispatcher.onSubmitOrder = value }
    var onConfirmOrder: (suspend () -> String)?
        get() = fallbackDispatcher.onConfirmOrder
        set(value) { fallbackDispatcher.onConfirmOrder = value }
    var onCancelOrder: (suspend (String) -> String)?
        get() = fallbackDispatcher.onCancelOrder
        set(value) { fallbackDispatcher.onCancelOrder = value }
    var onBookSpa: (suspend (String, Int, String) -> String)?
        get() = fallbackDispatcher.onBookSpa
        set(value) { fallbackDispatcher.onBookSpa = value }
    var onRequestHousekeeping: (suspend (String, Boolean) -> String)?
        get() = fallbackDispatcher.onRequestHousekeeping
        set(value) { fallbackDispatcher.onRequestHousekeeping = value }
    var onSetDoNotDisturb: (suspend (Boolean, String) -> String)?
        get() = fallbackDispatcher.onSetDoNotDisturb
        set(value) { fallbackDispatcher.onSetDoNotDisturb = value }
    var onScheduleValet: (suspend (String) -> String)?
        get() = fallbackDispatcher.onScheduleValet
        set(value) { fallbackDispatcher.onScheduleValet = value }
    var onBookExperience: (suspend (String, Int, String) -> String)?
        get() = fallbackDispatcher.onBookExperience
        set(value) { fallbackDispatcher.onBookExperience = value }
    var onRequestTransportation: (suspend (String, String, String) -> String)?
        get() = fallbackDispatcher.onRequestTransportation
        set(value) { fallbackDispatcher.onRequestTransportation = value }
    var onReserveTable: (suspend (String, Int, String) -> String)?
        get() = fallbackDispatcher.onReserveTable
        set(value) { fallbackDispatcher.onReserveTable = value }
    var onSetMasterScene: (suspend (String) -> String)?
        get() = fallbackDispatcher.onSetMasterScene
        set(value) { fallbackDispatcher.onSetMasterScene = value }
    var onSendPenChat: (suspend (String, String) -> String)?
        get() = fallbackDispatcher.onSendPenChat
        set(value) { fallbackDispatcher.onSendPenChat = value }
    var onGetWeather: (suspend () -> String)?
        get() = fallbackDispatcher.onGetWeather
        set(value) { fallbackDispatcher.onGetWeather = value }
    var onCloseModal: (suspend () -> String)?
        get() = fallbackDispatcher.onCloseModal
        set(value) { fallbackDispatcher.onCloseModal = value }
    var onStandby: (() -> Unit)?
        get() = fallbackDispatcher.onStandby
        set(value) { fallbackDispatcher.onStandby = value }

    private var speakingWatchdogJob: Job? = null

    init {
        ensurePlaybackStateObserver()
    }

    fun hasRecordPermission(): Boolean = audioCaptureEngine.hasRecordPermission()

    fun canSendContextUpdate(): Boolean = session != null && _state.value != GeminiLiveState.Speaking

    private fun resolveLiveClient(): GeminiLiveClient = liveClient ?: fallbackLiveClient

    private fun startSpeakingWatchdog() {
        if (speakingWatchdogJob?.isActive == true) return
        speakingWatchdogJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(1000.milliseconds)
                var sessionToNudgeForStandby: LiveSessionTransport? = null
                var shouldStopSession = false
                platformSynchronized(audioStateLock) {
                    if (session != null && _state.value == GeminiLiveState.Speaking) {
                        val isPlaybackIdle = audioPlaybackEngine.playbackState.value == PlaybackState.Idle
                        val isQueueEmpty = audioPlaybackEngine.audioQueue.isEmpty
                        val isToolRunning = pendingToolExecutions > 0 || activeToolJobs.isNotEmpty()
                        val elapsedSpeakingMs = currentTimeMillis() - speakingEnteredAtMillis

                        if (isStandbyPending && !awaitingStandbyToolResponseSend && !isToolRunning &&
                            !hasReceivedAudioForTurn && !hasNudgedStandbySpeech && elapsedSpeakingMs > 2500L
                        ) {
                            hasNudgedStandbySpeech = true
                            isServerTurnComplete = false
                            speakingEnteredAtMillis = currentTimeMillis()
                            sessionToNudgeForStandby = session
                        } else {
                            // Only recover if the server turn is already marked complete, OR if we have been stuck
                            // waiting for audio for > 8 seconds with no tool call in progress.
                            val awaitingAudioStart = isStandbyPending && (
                                awaitingStandbyToolResponseSend ||
                                    (hasReceivedAudioForTurn && !hasPlaybackEnteredActiveForTurn && elapsedSpeakingMs <= 2000L)
                                )
                            if (isPlaybackIdle && isQueueEmpty && !isToolRunning && !awaitingAudioStart &&
                                (isServerTurnComplete || elapsedSpeakingMs > 8000L)
                            ) {
                                Logger.w("SPEAKING WATCHDOG: Recovering from hung Speaking state (enforcing turn completion).", "ARIS_GEMINI")
                                isServerTurnComplete = true
                                hasPlaybackEnteredActiveForTurn = false
                                if (isStandbyPending) {
                                    isStandbyPending = false
                                    awaitingStandbyToolResponseSend = false
                                    shouldStopSession = true
                                } else {
                                    scheduleMicUnmute()
                                }
                            }
                        }
                    }
                }
                if (shouldStopSession) {
                    stopSession()
                }
                if (sessionToNudgeForStandby != null) {
                    Logger.d("STANDBY_FLOW: Watchdog prompting Aris to speak standby confirmation after silent delay.", "ARIS_GEMINI")
                    scope.launch(ioDispatcher) {
                        try {
                            sessionToNudgeForStandby?.sendText(
                                "Speak a brief, warm British confirmation to the guest right now acknowledging that you are entering standby mode.",
                                turnComplete = true
                            )
                        } catch (e: Exception) {
                            Logger.w("STANDBY_FLOW: Failed to prompt standby confirmation: ${e.message}", "ARIS_GEMINI")
                            stopSession()
                        }
                    }
                }
            }
        }
    }

    fun requestStandbyAfterPlayback() {
        platformSynchronized(audioStateLock) {
            isStandbyPending = true
            awaitingStandbyToolResponseSend = true
            hasNudgedStandbySpeech = false
            hasPlaybackEnteredActiveForTurn = false
            discardAudioUntilTurnReset = false
            speakingEnteredAtMillis = currentTimeMillis()
            audioCaptureEngine.pauseRecording()
        }
        Logger.d("STANDBY_FLOW: requestStandbyAfterPlayback queued; waiting for spoken confirmation audio.", "ARIS_GEMINI")
    }

    /**
     * Manual tap-to-interrupt (barge-in): immediately silences Aris, cancels in-flight tool work,
     * drops any trailing packets from the interrupted turn, and switches to active Listening.
     */
    fun interruptAssistant() {
        val didInterrupt = platformSynchronized(audioStateLock) {
            if (session == null || isStandbyPending || _state.value != GeminiLiveState.Speaking) {
                return@platformSynchronized false
            }
            unmuteJob?.cancel()
            unmuteJob = null
            discardAudioUntilTurnReset = !isServerTurnComplete
            hasReceivedAudioForTurn = false
            hasPlaybackEnteredActiveForTurn = false
            isWelcomeGreetingActive = false
            if (activeToolJobsById.isNotEmpty()) {
                cancelledToolCallIds.addAll(activeToolJobsById.keys)
                activeToolJobsById.clear()
            }
            activeToolJobs.forEach { it.cancel() }
            activeToolJobs.clear()
            _state.value = GeminiLiveState.Listening
            audioCaptureEngine.resumeRecording()
            resetSilenceTimeout()
            true
        }
        if (didInterrupt) {
            audioPlaybackEngine.interruptPlayback()
            Logger.d("BARGE_IN: Guest interrupted Aris manually; playback flushed and mic active.", "ARIS_GEMINI")
        }
    }

    private fun validResumptionHandleLocked(): String? {
        val handle = resumptionHandle?.takeIf { it.isNotBlank() } ?: return null
        val ageMs = currentTimeMillis() - resumptionHandleSavedAtMillis
        if (ageMs > RESUMPTION_HANDLE_MAX_AGE_MS) {
            resumptionHandle = null
            resumptionHandleSavedAtMillis = 0L
            return null
        }
        return handle
    }

    private fun ensurePlaybackStateObserver() {
        platformSynchronized(audioStateLock) {
            if (stateObserverJob?.isActive == true) return@platformSynchronized
            stateObserverJob = scope.launch(Dispatchers.Default) {
                audioPlaybackEngine.playbackState.collect { playbackState ->
                    var shouldStopSession = false
                    platformSynchronized(audioStateLock) {
                        when (playbackState) {
                            PlaybackState.Playing, PlaybackState.Draining -> {
                                hasPlaybackEnteredActiveForTurn = true
                                unmuteJob?.cancel()
                                unmuteJob = null
                                silenceTimeoutJob?.cancel()
                                if (_state.value != GeminiLiveState.Speaking) {
                                    speakingEnteredAtMillis = currentTimeMillis()
                                }
                                _state.value = GeminiLiveState.Speaking
                                if (isStandbyPending || !bargeInEnabled) {
                                    audioCaptureEngine.pauseRecording()
                                } else {
                                    audioCaptureEngine.resumeRecording()
                                }
                            }
                            PlaybackState.Idle -> {
                                if (isStandbyPending && !awaitingStandbyToolResponseSend &&
                                    hasPlaybackEnteredActiveForTurn && (isServerTurnComplete || hasReceivedAudioForTurn)
                                ) {
                                    hasPlaybackEnteredActiveForTurn = false
                                    isStandbyPending = false
                                    shouldStopSession = true
                                } else if (!isStandbyPending &&
                                    session != null &&
                                    _state.value == GeminiLiveState.Speaking &&
                                    (isServerTurnComplete || hasReceivedAudioForTurn)
                                ) {
                                    // Resilient state transition: once playback drains after receiving turn audio or server turn completion, resume listening
                                    hasPlaybackEnteredActiveForTurn = false
                                    isServerTurnComplete = true
                                    scheduleMicUnmute()
                                }
                            }
                        }
                    }
                    if (shouldStopSession) {
                        stopSession()
                    }
                }
            }
        }
    }

    private fun scheduleMicUnmute() {
        unmuteJob?.cancel()
        unmuteJob = scope.launch(Dispatchers.Default) {
            // Short settle with hardware AEC full-duplex barge-in; longer reverberation guard when barge-in is disabled
            delay(if (bargeInEnabled) 50.milliseconds else 450.milliseconds)
            platformSynchronized(audioStateLock) {
                if (session == null) return@platformSynchronized
                isWelcomeGreetingActive = false
                _state.value = GeminiLiveState.Listening
                hasReceivedAudioForTurn = false
                hasPlaybackEnteredActiveForTurn = false
                isServerTurnComplete = false
                audioCaptureEngine.resumeRecording()
                resetSilenceTimeout()
            }
        }
    }

    private fun resetSilenceTimeout() {
        silenceTimeoutJob?.cancel()
        silenceTimeoutJob = scope.launch(ioDispatcher) {
            delay(60.seconds)
            if (_state.value == GeminiLiveState.Listening) {
                withContext(Dispatchers.Main) {
                    stopSession()
                }
            }
        }
    }

    private fun buildDynamicDirectoryPrompt(): String {
        val root = getRootNode?.invoke() ?: return ""
        if (cachedDirectoryRoot === root && cachedDirectoryPrompt.isNotEmpty()) {
            return cachedDirectoryPrompt
        }
        val names = LinkedHashSet<String>()
        fun collectNames(node: DocumentNode) {
            if (node.name.isNotBlank()) {
                names.add(node.name)
            }
            node.children.forEach { collectNames(it) }
        }
        collectNames(root)
        val built = "\n\n[DYNAMIC HOTEL NAVIGATION DIRECTORY]\nList of valid target names: ${names.joinToString(", ")}"
        cachedDirectoryRoot = root
        cachedDirectoryPrompt = built
        return built
    }

    private fun createModelConfig(sessionResumptionHandle: String? = null): GeminiLiveModelConfig {
        val dynamicDirectory = buildDynamicDirectoryPrompt()
        val fullSystemInstruction = ArisSystemPrompt.SYSTEM_INSTRUCTION + dynamicDirectory

        return GeminiLiveModelConfig(
            modelName = GeminiLiveModelConfig.DEFAULT_MODEL_NAME,
            voiceName = "Puck",
            languageCode = GeminiLiveModelConfig.DEFAULT_LANGUAGE_CODE,
            systemInstruction = fullSystemInstruction,
            tools = GeminiToolDeclarations.ALL_DECLARATIONS,
            sessionResumptionHandle = sessionResumptionHandle,
            enableSessionResumption = true,
            enableContextWindowCompression = true,
            enableBargeIn = bargeInEnabled
        )
    }

    fun warmupSession() {
        ensurePlaybackStateObserver()
        val shouldSkip = platformSynchronized(audioStateLock) {
            session != null || connectJob?.isActive == true || isResumingSession || _state.value != GeminiLiveState.Idle
        }
        if (shouldSkip) return

        connectJob = scope.launch(ioDispatcher) {
            try {
                Logger.d("HOT STANDBY: Pre-warming Gemini Live WebSocket (${GeminiLiveModelConfig.DEFAULT_MODEL_NAME})...", "ARIS_GEMINI")
                val config = createModelConfig()
                val newSession = resolveLiveClient().connect(config)
                var accepted = false
                platformSynchronized(audioStateLock) {
                    if (isActive && session == null && _state.value == GeminiLiveState.Idle) {
                        session = newSession
                        accepted = true
                    }
                }
                if (!accepted) {
                    newSession.close()
                    return@launch
                }

                startProtocolJob(newSession)
                Logger.d("HOT STANDBY: Gemini Live WebSocket pre-warmed successfully.", "ARIS_GEMINI")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w("HOT STANDBY: Pre-warm deferred: ${e.message}", "ARIS_GEMINI")
                platformSynchronized(audioStateLock) {
                    session = null
                }
            }
        }
    }

    fun startSession() {
        if (!audioCaptureEngine.hasRecordPermission()) {
            Logger.w("Cannot start Gemini Live session without RECORD_AUDIO permission.", "ARIS_GEMINI")
            _state.value = GeminiLiveState.Error("Microphone permission is required to speak with Aris.")
            return
        }
        ensurePlaybackStateObserver()

        var existingWarmSession: LiveSessionTransport? = null
        val shouldReturnEarly = platformSynchronized(audioStateLock) {
            if (_state.value == GeminiLiveState.Connecting || _state.value == GeminiLiveState.Speaking) {
                return@platformSynchronized true
            }

            isStandbyPending = false
            awaitingStandbyToolResponseSend = false
            hasNudgedStandbySpeech = false
            hasPlaybackEnteredActiveForTurn = false
            isServerTurnComplete = false
            hasReceivedAudioForTurn = false
            discardAudioUntilTurnReset = false
            isWelcomeGreetingActive = true
            consecutiveReconnectFailures = 0
            speakingEnteredAtMillis = currentTimeMillis()

            val existingSession = session
            if (existingSession != null && existingSession.isConnected && protocolJob?.isActive == true) {
                Logger.d("HOT STANDBY: Instant-triggering welcome message on warm session...", "ARIS_GEMINI")
                _state.value = GeminiLiveState.Speaking
                if (bargeInEnabled) {
                    audioCaptureEngine.resumeRecording()
                } else {
                    audioCaptureEngine.pauseRecording()
                }
                audioPlaybackEngine.startConsumer()
                startSpeakingWatchdog()
                existingWarmSession = existingSession
                return@platformSynchronized true
            }

            _state.value = GeminiLiveState.Connecting
            startSpeakingWatchdog()
            false
        }

        val warmSession = existingWarmSession
        if (warmSession != null) {
            ensureCaptureJobStarted()
            scope.launch(ioDispatcher) {
                try {
                    warmSession.sendText("Please greet the guest with your welcome message.", turnComplete = true)
                } catch (e: Exception) {
                    Logger.w("Pre-warmed session send failed, reconnecting: ${e.message}", "ARIS_GEMINI")
                    stopSession(reWarmup = false)
                    startSession()
                }
            }
            return
        }
        if (shouldReturnEarly) return

        connectJob = scope.launch(ioDispatcher) {
            try {
                val config = createModelConfig()
                val newSession = resolveLiveClient().connect(config)
                var accepted = false
                platformSynchronized(audioStateLock) {
                    if (isActive) {
                        session = newSession
                        accepted = true
                    }
                }
                if (!accepted) {
                    newSession.close()
                    return@launch
                }

                audioPlaybackEngine.startConsumer()
                ensureCaptureJobStarted()
                startProtocolJob(newSession)

                Logger.d("DEBUG: Connection established (${config.modelName}). Triggering welcome message...", "ARIS_GEMINI")
                platformSynchronized(audioStateLock) {
                    speakingEnteredAtMillis = currentTimeMillis()
                    _state.value = GeminiLiveState.Speaking
                    isWelcomeGreetingActive = true
                }
                if (bargeInEnabled) {
                    audioCaptureEngine.resumeRecording()
                } else {
                    audioCaptureEngine.pauseRecording()
                }
                newSession.sendText("Please greet the guest with your welcome message.", turnComplete = true)

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e("CRITICAL: Connection failed (${e::class.simpleName}): ${e.message}", e, "ARIS_GEMINI")
                if (e is GeminiLiveConnectionException) {
                    Logger.w("HANDSHAKE FAILURE ADVICE: Verify GEMINI_API_KEY in local.properties and ensure the Generative Language API is enabled in Google Cloud Console.", "ARIS_GEMINI")
                }
                val errorMessage = e.message ?: "Connection Failed: Channel closed by server"
                _state.value = GeminiLiveState.Error(errorMessage)
                stopSession(reWarmup = false)
            }
        }
    }

    private fun resumeActiveSession(handle: String, reason: String) {
        val shouldStart = platformSynchronized(audioStateLock) {
            if (isResumingSession || isStandbyPending) return@platformSynchronized false
            val currentState = _state.value
            if (currentState == GeminiLiveState.Idle || currentState is GeminiLiveState.Error) {
                return@platformSynchronized false
            }
            isResumingSession = true
            true
        }
        if (!shouldStart) return

        Logger.d("SESSION_RESUMPTION: Hot-reconnecting session (reason=$reason, handle=${handle.take(8)}...)", "ARIS_GEMINI")
        reconnectJob?.cancel()
        reconnectJob = scope.launch(ioDispatcher) {
            try {
                val config = createModelConfig(sessionResumptionHandle = handle)
                val resumedSession = resolveLiveClient().connect(config)

                var accepted = false
                var previousSession: LiveSessionTransport? = null
                var shouldFlushPlayback = false
                platformSynchronized(audioStateLock) {
                    val stillActive = isActive &&
                        !isStandbyPending &&
                        _state.value != GeminiLiveState.Idle &&
                        _state.value !is GeminiLiveState.Error
                    if (stillActive) {
                        previousSession = session
                        session = resumedSession
                        isResumingSession = false
                        consecutiveReconnectFailures = 0
                        discardAudioUntilTurnReset = false
                        val playbackActive = hasReceivedAudioForTurn &&
                            audioPlaybackEngine.playbackState.value != PlaybackState.Idle
                        if (previousSession == null && _state.value == GeminiLiveState.Speaking) {
                            shouldFlushPlayback = true
                            hasReceivedAudioForTurn = false
                            hasPlaybackEnteredActiveForTurn = false
                            isServerTurnComplete = true
                            _state.value = GeminiLiveState.Listening
                            audioCaptureEngine.resumeRecording()
                            resetSilenceTimeout()
                        } else if (_state.value == GeminiLiveState.Speaking && playbackActive) {
                            // Let buffered audio from the outgoing turn drain cleanly, then return to Listening
                            isServerTurnComplete = true
                        } else if (_state.value == GeminiLiveState.Speaking) {
                            hasReceivedAudioForTurn = false
                            hasPlaybackEnteredActiveForTurn = false
                            isServerTurnComplete = true
                            _state.value = GeminiLiveState.Listening
                            audioCaptureEngine.resumeRecording()
                            resetSilenceTimeout()
                        }
                        accepted = true
                    } else {
                        isResumingSession = false
                    }
                }

                if (!accepted) {
                    resumedSession.close()
                    return@launch
                }

                if (shouldFlushPlayback) {
                    audioPlaybackEngine.interruptPlayback()
                }

                audioPlaybackEngine.startConsumer()
                ensureCaptureJobStarted()
                startProtocolJob(resumedSession)

                // Close replaced session if its protocolJob hadn't already closed it
                if (previousSession != null && previousSession !== resumedSession) {
                    runCatching { previousSession?.close() }
                }
                Logger.d("SESSION_RESUMPTION: Seamlessly resumed Gemini Live session with conversation memory intact.", "ARIS_GEMINI")
            } catch (e: CancellationException) {
                platformSynchronized(audioStateLock) {
                    isResumingSession = false
                }
                throw e
            } catch (e: Exception) {
                Logger.w("SESSION_RESUMPTION: Resume failed ($reason): ${e.message}", "ARIS_GEMINI")
                platformSynchronized(audioStateLock) {
                    consecutiveReconnectFailures++
                    resumptionHandle = null
                    resumptionHandleSavedAtMillis = 0L
                    isResumingSession = false
                }
                stopSession(reWarmup = false)
            }
        }
    }

    private fun ensureCaptureJobStarted() {
        platformSynchronized(audioStateLock) {
            if (captureJob?.isActive == true) return@platformSynchronized
            captureJob = scope.launch(ioDispatcher) {
                try {
                    audioCaptureEngine.startCaptureStream().collect { chunk ->
                        val currentSession = session
                        val canStreamAudio = currentSession != null &&
                            !isResumingSession &&
                            !isStandbyPending &&
                            (_state.value == GeminiLiveState.Listening ||
                                (bargeInEnabled && _state.value == GeminiLiveState.Speaking))
                        if (canStreamAudio) {
                            try {
                                currentSession.sendAudio(chunk)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Logger.w("Audio chunk send skipped during transport transition: ${e.message}", "ARIS_GEMINI")
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.e("Capture stream exception: ${e.message}", e, "ARIS_GEMINI")
                }
            }
        }
    }

    private fun startProtocolJob(activeSession: LiveSessionTransport) {
        protocolJob?.cancel()
        protocolJob = scope.launch(Dispatchers.Default) {
            try {
                Logger.d("PROTOCOL: Observer Started.", "ARIS_GEMINI")
                activeSession.events.collect { event ->
                    handleProtocolEvent(event)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e("PROTOCOL ERROR: ${e.message}", e, "ARIS_GEMINI")
            } finally {
                Logger.w("PROTOCOL: Observer Finished.", "ARIS_GEMINI")
                var resumeHandleForDrop: String? = null
                var droppedWithoutRecovery = false
                platformSynchronized(audioStateLock) {
                    if (session === activeSession) {
                        session = null
                        val currentState = _state.value
                        val wasActive = currentState != GeminiLiveState.Idle && currentState !is GeminiLiveState.Error
                        if (wasActive && !isResumingSession) {
                            val candidateHandle = if (!isStandbyPending &&
                                consecutiveReconnectFailures < MAX_RECONNECT_ATTEMPTS
                            ) {
                                validResumptionHandleLocked()
                            } else {
                                null
                            }
                            if (candidateHandle != null) {
                                resumeHandleForDrop = candidateHandle
                            } else {
                                droppedWithoutRecovery = true
                            }
                        }
                    }
                }
                withContext(NonCancellable + ioDispatcher) {
                    activeSession.close()
                }
                val handle = resumeHandleForDrop
                if (handle != null) {
                    resumeActiveSession(handle = handle, reason = "transport_drop")
                } else if (droppedWithoutRecovery) {
                    withContext(NonCancellable) {
                        stopSession(reWarmup = false)
                    }
                }
            }
        }
    }

    fun sendContextUpdate(contextText: String) {
        val currentSession = session ?: return
        if (_state.value == GeminiLiveState.Speaking) return
        scope.launch(ioDispatcher) {
            try {
                val formatted = if (contextText.startsWith("[SYSTEM MEMORY SYNC")) {
                    contextText
                } else {
                    "[SYSTEM MEMORY SYNC - DO NOT SPEAK ALOUD] $contextText"
                }
                // turnComplete = false injects screen state silently without forcing a spoken turn or interrupting generation
                currentSession.sendText(formatted, turnComplete = false)
            } catch (e: Exception) {
                Logger.e("Context update failed", e, "ARIS_GEMINI")
            }
        }
    }

    private suspend fun handleProtocolEvent(event: LiveServerEvent) {
        when (event) {
            is LiveServerEvent.SessionResumptionUpdate -> {
                platformSynchronized(audioStateLock) {
                    if (event.resumable && !event.newHandle.isNullOrBlank()) {
                        resumptionHandle = event.newHandle
                        resumptionHandleSavedAtMillis = currentTimeMillis()
                        Logger.d(
                            "SESSION_RESUMPTION: Updated resumption handle (${event.newHandle.take(8)}...)",
                            "ARIS_GEMINI"
                        )
                    }
                }
            }
            is LiveServerEvent.ServerContent -> {
                if (event.interrupted) {
                    val shouldHandleBargeIn = platformSynchronized(audioStateLock) {
                        if (isStandbyPending || !bargeInEnabled) {
                            return@platformSynchronized false
                        }
                        unmuteJob?.cancel()
                        unmuteJob = null
                        discardAudioUntilTurnReset = false
                        hasReceivedAudioForTurn = false
                        hasPlaybackEnteredActiveForTurn = false
                        isServerTurnComplete = true
                        isWelcomeGreetingActive = false
                        _state.value = GeminiLiveState.Listening
                        audioCaptureEngine.resumeRecording()
                        resetSilenceTimeout()
                        true
                    }
                    if (shouldHandleBargeIn) {
                        audioPlaybackEngine.interruptPlayback()
                        Logger.d("BARGE_IN: Server detected guest speech interruption; playback flushed and listening.", "ARIS_GEMINI")
                    } else {
                        Logger.d("STANDBY/MIC LOCK: Ignoring server-side interruption while standby farewell completes.", "ARIS_GEMINI")
                    }
                    return
                }

                val droppedAsStaleTurn = platformSynchronized(audioStateLock) {
                    if (!discardAudioUntilTurnReset) {
                        false
                    } else {
                        if (event.turnComplete) {
                            discardAudioUntilTurnReset = false
                            isServerTurnComplete = true
                        }
                        true
                    }
                }
                if (droppedAsStaleTurn) {
                    return
                }

                if (event.audioChunks.isNotEmpty()) {
                    platformSynchronized(audioStateLock) {
                        isServerTurnComplete = false
                        hasReceivedAudioForTurn = true
                        speakingEnteredAtMillis = currentTimeMillis()
                        unmuteJob?.cancel()
                        if (isStandbyPending || !bargeInEnabled) {
                            audioCaptureEngine.pauseRecording()
                        } else {
                            audioCaptureEngine.resumeRecording()
                        }
                        _state.value = GeminiLiveState.Speaking
                        startSpeakingWatchdog()
                    }
                    withContext(Dispatchers.Main) {
                        onAudioSpeechStarted?.invoke()
                    }
                }

                event.audioChunks.forEach { chunk ->
                    audioPlaybackEngine.audioQueue.send(chunk)
                }

                if (event.turnComplete) {
                    var sessionToNudgeForStandby: LiveSessionTransport? = null
                    var ignoredPreResponseTurnComplete = false
                    var shouldStopSession = false
                    platformSynchronized(audioStateLock) {
                        val isToolInFlight = pendingToolExecutions > 0 || awaitingStandbyToolResponseSend
                        if (isToolInFlight && !hasReceivedAudioForTurn && event.audioChunks.isEmpty()) {
                            ignoredPreResponseTurnComplete = true
                        } else {
                            isServerTurnComplete = true
                            val isPlaybackIdle = audioPlaybackEngine.playbackState.value == PlaybackState.Idle
                            val isQueueEmpty = audioPlaybackEngine.audioQueue.isEmpty
                            if (isStandbyPending) {
                                if (!awaitingStandbyToolResponseSend && !hasReceivedAudioForTurn && !hasNudgedStandbySpeech) {
                                    hasNudgedStandbySpeech = true
                                    isServerTurnComplete = false
                                    speakingEnteredAtMillis = currentTimeMillis()
                                    _state.value = GeminiLiveState.Speaking
                                    sessionToNudgeForStandby = session
                                } else {
                                    val canStopNow = !awaitingStandbyToolResponseSend && isPlaybackIdle && isQueueEmpty &&
                                        (hasPlaybackEnteredActiveForTurn || (hasNudgedStandbySpeech && !hasReceivedAudioForTurn))
                                    if (canStopNow) {
                                        Logger.d("STANDBY_FLOW: Turn complete and standby audio drained; closing session.", "ARIS_GEMINI")
                                        hasPlaybackEnteredActiveForTurn = false
                                        isStandbyPending = false
                                        hasNudgedStandbySpeech = false
                                        shouldStopSession = true
                                    }
                                }
                            } else if (!hasReceivedAudioForTurn || (isPlaybackIdle && isQueueEmpty)) {
                                hasPlaybackEnteredActiveForTurn = false
                                scheduleMicUnmute()
                            }
                        }
                    }
                    if (shouldStopSession) {
                        stopSession()
                    }
                    if (ignoredPreResponseTurnComplete) {
                        Logger.d("TOOL_FLOW: Ignoring pre-response turnComplete while tool execution is in flight.", "ARIS_GEMINI")
                    } else if (!shouldStopSession) {
                        audioPlaybackEngine.audioQueue.send(null)
                    }
                    if (sessionToNudgeForStandby != null) {
                        Logger.d("STANDBY_FLOW: Tool turn completed without audio; prompting Aris to speak standby confirmation.", "ARIS_GEMINI")
                        scope.launch(ioDispatcher) {
                            try {
                                sessionToNudgeForStandby?.sendText(
                                    "Speak a brief, warm British confirmation to the guest right now acknowledging that you are entering standby mode.",
                                    turnComplete = true
                                )
                            } catch (e: Exception) {
                                Logger.w("STANDBY_FLOW: Failed to prompt standby confirmation: ${e.message}", "ARIS_GEMINI")
                                stopSession()
                            }
                        }
                    }
                }
            }
            is LiveServerEvent.ToolCall -> {
                platformSynchronized(audioStateLock) {
                    discardAudioUntilTurnReset = false
                    if (isStandbyPending || !bargeInEnabled) {
                        audioCaptureEngine.pauseRecording()
                    }
                    pendingToolExecutions++
                    hasReceivedAudioForTurn = false
                    hasPlaybackEnteredActiveForTurn = false
                    isServerTurnComplete = false
                    speakingEnteredAtMillis = currentTimeMillis()
                    _state.value = GeminiLiveState.Speaking
                }
                executeToolCallSerialized(event)
            }
            is LiveServerEvent.ToolCallCancellation -> {
                Logger.d("BARGE_IN: Server cancelled tool calls: ${event.ids}", "ARIS_GEMINI")
                platformSynchronized(audioStateLock) {
                    if (event.ids.isEmpty()) {
                        cancelledToolCallIds.addAll(activeToolJobsById.keys)
                        activeToolJobsById.clear()
                        activeToolJobs.forEach { it.cancel() }
                        activeToolJobs.clear()
                    } else {
                        cancelledToolCallIds.addAll(event.ids)
                        event.ids.forEach { cancelledId ->
                            activeToolJobsById.remove(cancelledId)?.let { cancelledJob ->
                                activeToolJobs.remove(cancelledJob)
                                cancelledJob.cancel()
                            }
                        }
                    }
                    if (activeToolJobs.isEmpty() && !isStandbyPending && !hasReceivedAudioForTurn) {
                        _state.value = GeminiLiveState.Listening
                        audioCaptureEngine.resumeRecording()
                        resetSilenceTimeout()
                    }
                }
            }
            is LiveServerEvent.GoAway -> {
                var resumeHandle: String? = null
                var shouldStop = false
                var shouldRefreshWarmSession = false
                platformSynchronized(audioStateLock) {
                    when {
                        isStandbyPending -> shouldStop = true
                        _state.value == GeminiLiveState.Idle -> shouldRefreshWarmSession = true
                        else -> {
                            resumeHandle = validResumptionHandleLocked()
                            if (resumeHandle == null) {
                                shouldStop = true
                            }
                        }
                    }
                }
                when {
                    resumeHandle != null -> {
                        Logger.w("Gemini Live server sent GoAway (timeLeft=${event.timeLeft}). Hot-resuming session.", "ARIS_GEMINI")
                        resumeActiveSession(handle = resumeHandle!!, reason = "GoAway(timeLeft=${event.timeLeft})")
                    }
                    shouldRefreshWarmSession -> {
                        Logger.d("HOT STANDBY: Pre-warmed session received GoAway (timeLeft=${event.timeLeft}). Re-warming fresh session.", "ARIS_GEMINI")
                        stopSession(reWarmup = true)
                    }
                    shouldStop -> {
                        Logger.w("Gemini Live server sent GoAway (timeLeft=${event.timeLeft}) without resumption handle. Closing session.", "ARIS_GEMINI")
                        stopSession()
                    }
                }
            }
            else -> {}
        }
    }

    private fun executeToolCallSerialized(toolCallEvent: LiveServerEvent.ToolCall) {
        val callIds = toolCallEvent.functionCalls.mapNotNull { it.id }
        lateinit var job: Job
        job = scope.launch(ioDispatcher) {
            toolExecutionMutex.withLock {
                val responses = mutableListOf<LiveFunctionResponse>()
                try {
                    for (toolCall in toolCallEvent.functionCalls) {
                        val isCancelled = platformSynchronized(audioStateLock) {
                            val id = toolCall.id
                            id != null && cancelledToolCallIds.remove(id)
                        }
                        if (isCancelled) {
                            Logger.d("BARGE_IN: Skipping cancelled tool call '${toolCall.name}' (id=${toolCall.id}).", "ARIS_GEMINI")
                            continue
                        }

                        var resultData: String? = null
                        if (toolDispatcher != null) {
                            when (val res = toolDispatcher.dispatch(toolCall.name, toolCall.args)) {
                                is ToolExecutionResult.Success -> resultData = res.responsePayload
                                else -> {}
                            }
                        }
                        if (resultData == null) {
                            resultData = fallbackDispatcher.executeFallbackTool(toolCall.name, toolCall.args)
                        }

                        val cancelledDuringExec = platformSynchronized(audioStateLock) {
                            val id = toolCall.id
                            id != null && cancelledToolCallIds.remove(id)
                        }
                        if (!cancelledDuringExec) {
                            responses.add(
                                LiveFunctionResponse(
                                    id = toolCall.id,
                                    name = toolCall.name,
                                    result = resultData
                                )
                            )
                        }
                    }
                    if (responses.isNotEmpty()) {
                        platformSynchronized(audioStateLock) {
                            isServerTurnComplete = false
                            hasReceivedAudioForTurn = false
                            hasPlaybackEnteredActiveForTurn = false
                            speakingEnteredAtMillis = currentTimeMillis()
                        }
                        session?.sendToolResponse(responses)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.e("Tool execution failed", e, "ARIS_GEMINI")
                } finally {
                    platformSynchronized(audioStateLock) {
                        pendingToolExecutions = (pendingToolExecutions - 1).coerceAtLeast(0)
                        awaitingStandbyToolResponseSend = false
                        if (!hasReceivedAudioForTurn) {
                            speakingEnteredAtMillis = currentTimeMillis()
                        }
                    }
                }
            }
        }
        platformSynchronized(audioStateLock) {
            activeToolJobs.add(job)
            callIds.forEach { id -> activeToolJobsById[id] = job }
        }
        job.invokeOnCompletion {
            platformSynchronized(audioStateLock) {
                activeToolJobs.remove(job)
                callIds.forEach { id ->
                    if (activeToolJobsById[id] === job) {
                        activeToolJobsById.remove(id)
                    }
                }
            }
        }
    }

    fun stopSession(reWarmup: Boolean = true, clearResumptionHandle: Boolean = true) {
        val sessionToClose: LiveSessionTransport? = platformSynchronized(audioStateLock) {
            isStandbyPending = false
            awaitingStandbyToolResponseSend = false
            pendingToolExecutions = 0
            hasNudgedStandbySpeech = false
            hasPlaybackEnteredActiveForTurn = false
            isServerTurnComplete = true
            hasReceivedAudioForTurn = false
            isWelcomeGreetingActive = false
            discardAudioUntilTurnReset = false
            isResumingSession = false
            consecutiveReconnectFailures = 0
            if (clearResumptionHandle) {
                resumptionHandle = null
                resumptionHandleSavedAtMillis = 0L
            }
            connectJob?.cancel()
            connectJob = null
            reconnectJob?.cancel()
            reconnectJob = null
            unmuteJob?.cancel()
            unmuteJob = null
            silenceTimeoutJob?.cancel()
            silenceTimeoutJob = null
            activeToolJobs.forEach { it.cancel() }
            activeToolJobs.clear()
            activeToolJobsById.clear()
            cancelledToolCallIds.clear()
            captureJob?.cancel()
            captureJob = null
            speakingWatchdogJob?.cancel()
            speakingWatchdogJob = null
            if (!reWarmup) {
                stateObserverJob?.cancel()
                stateObserverJob = null
            }
            protocolJob?.cancel()
            protocolJob = null
            val existing = session
            session = null
            if (_state.value !is GeminiLiveState.Error) {
                _state.value = GeminiLiveState.Idle
            }
            existing
        }
        // Tear down audio engines outside audioStateLock to prevent cross-lock contention
        audioPlaybackEngine.stopPlayback()
        audioCaptureEngine.stopCapture()
        if (sessionToClose != null) {
            scope.launch(ioDispatcher) {
                sessionToClose.close()
            }
        }
        if (reWarmup && _state.value !is GeminiLiveState.Error) {
            scope.launch(ioDispatcher) {
                delay(1000.milliseconds)
                val skip = platformSynchronized(audioStateLock) {
                    session != null || connectJob?.isActive == true || isResumingSession || _state.value != GeminiLiveState.Idle
                }
                if (skip) return@launch
                warmupSession()
            }
        }
    }

    fun shutdown() {
        stopSession(reWarmup = false, clearResumptionHandle = true)
        speakingWatchdogJob?.cancel()
        speakingWatchdogJob = null
        stateObserverJob?.cancel()
        stateObserverJob = null
        ownedFallbackHttpClient?.close()
        ownedFallbackHttpClient = null
    }
}
