package com.nowlsantos.imperial.di

import com.nowlsantos.imperial.AppConfig
import com.nowlsantos.imperial.data.remote.GeminiTextClient
import com.nowlsantos.imperial.data.remote.KtorGeminiTextClient
import com.nowlsantos.imperial.domain.intent.ActionIntentProcessor
import com.nowlsantos.imperial.domain.navigation.NodeNavigationEngine
import com.nowlsantos.imperial.domain.sync.BrainConnectionWatchdog
import com.nowlsantos.imperial.domain.tool.ConciergeToolHandler
import com.nowlsantos.imperial.domain.tool.ToolCallDispatcher
import com.nowlsantos.imperial.domain.tool.ToolExecutionResult
import com.nowlsantos.imperial.hardware.playback.AudioPlaybackEngine
import com.nowlsantos.imperial.platform.PlatformLock
import com.nowlsantos.imperial.platform.createPlatformHttpClientEngine
import com.nowlsantos.imperial.platform.ioDispatcher
import com.nowlsantos.imperial.platform.platformSynchronized
import com.nowlsantos.imperial.presentation.ConciergeViewModel
import com.nowlsantos.imperial.presentation.coordinator.GeminiLiveActionCoordinator
import com.nowlsantos.imperial.repository.ConciergeRepository
import com.nowlsantos.imperial.speech.GeminiLiveManager
import com.nowlsantos.imperial.speech.live.GeminiLiveClient
import com.nowlsantos.imperial.speech.live.KtorGeminiLiveClient
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

/**
 * SHARED JSON CONFIGURATION - Standard across all modules
 */
val networkJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
    encodeDefaults = true
}

private val LIVE_HTTP_CLIENT = named("liveHttpClient")
private val koinInitLock = PlatformLock()
private var isKoinStarted = false

fun initKoin(appDeclaration: KoinAppDeclaration = {}) {
    platformSynchronized(koinInitLock) {
        if (isKoinStarted) return@platformSynchronized
        startKoin {
            appDeclaration()
            modules(platformModule(), appModule)
        }
        isKoinStarted = true
    }
}

val appModule = module {
    single {
        HttpClient(createPlatformHttpClientEngine()) {
            install(SSE)
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000L
                connectTimeoutMillis = 1500L // Fast-fail 1.5s connect timeout for local offline fallback
                socketTimeoutMillis = 15_000L
            }
            install(ContentNegotiation) {
                json(networkJson)
            }
        }
    }

    single(LIVE_HTTP_CLIENT) {
        HttpClient(createPlatformHttpClientEngine()) {
            install(WebSockets) {
                pingIntervalMillis = 20_000L
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000L
            }
        }
    }

    single<GeminiTextClient> {
        KtorGeminiTextClient(
            httpClient = get(),
            apiKey = AppConfig.GEMINI_API_KEY
        )
    }

    single<GeminiLiveClient> {
        KtorGeminiLiveClient(
            httpClient = get(LIVE_HTTP_CLIENT),
            apiKey = AppConfig.GEMINI_API_KEY
        )
    }

    single {
        AudioPlaybackEngine(
            scope = CoroutineScope(SupervisorJob() + ioDispatcher),
            sampleRate = 24000
        )
    }

    single {
        val handlers = mapOf<String, ConciergeToolHandler>(
            "get_live_weather" to ConciergeToolHandler {
                ToolExecutionResult.Success("London weather: 18°C, Partly Cloudy with mild breeze.")
            }
        )
        ToolCallDispatcher(handlers = handlers)
    }

    single {
        GeminiLiveManager(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
            audioCaptureEngine = get(),
            audioPlaybackEngine = get(),
            toolDispatcher = get(),
            liveClient = get()
        )
    }

    single {
        ConciergeRepository(
            geminiTextClient = get()
        )
    }

    single { NodeNavigationEngine() }
    single { ActionIntentProcessor(navigationEngine = get()) }
    single { BrainConnectionWatchdog(repository = get(), navigationEngine = get()) }
    single {
        GeminiLiveActionCoordinator(
            geminiLiveManager = get(),
            intentProcessor = get(),
            navigationEngine = get(),
            repository = get()
        )
    }

    viewModel {
        ConciergeViewModel(
            geminiLiveManager = get(),
            repository = get(),
            navigationEngine = get(),
            intentProcessor = get(),
            watchdog = get(),
            actionCoordinator = get()
        )
    }
}
