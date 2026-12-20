package com.nowlsantos.imperial.hardware.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import com.nowlsantos.imperial.platform.AndroidPlatformContext
import com.nowlsantos.imperial.utils.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration.Companion.milliseconds

/**
 * AUDIO PLAYBACK ENGINE (Android)
 * Encapsulates Android AudioTrack (24kHz PCM 16-bit Mono) with initialization guards and AudioFocus.
 */
actual class AudioPlaybackEngine actual constructor(
    private val scope: CoroutineScope,
    private val sampleRate: Int
) {
    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    actual val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    actual val audioQueue: Channel<ByteArray?> = Channel(capacity = 256)

    @Volatile
    private var audioTrack: AudioTrack? = null
    private val trackLock = Any()
    private var playbackJob: Job? = null
    private val totalBytesWritten = AtomicLong(0L)
    private val baseHeadPosition = AtomicLong(0L)
    private val interruptionGeneration = AtomicLong(0L)

    @Volatile
    private var previousAudioMode: Int? = null

    @Volatile
    private var audioFocusRequest: AudioFocusRequest? = null

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                Logger.w("AudioFocus lost permanently; interrupting playback.", "AUDIO_PLAYBACK")
                interruptPlayback()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                Logger.d("AudioFocus lost transiently; pausing playback.", "AUDIO_PLAYBACK")
                synchronized(trackLock) {
                    runCatching {
                        audioTrack?.takeIf { it.playState == AudioTrack.PLAYSTATE_PLAYING }?.pause()
                    }
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                synchronized(trackLock) {
                    runCatching { audioTrack?.setVolume(0.25f) }
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                synchronized(trackLock) {
                    runCatching {
                        audioTrack?.apply {
                            setVolume(1.0f)
                            if (state == AudioTrack.STATE_INITIALIZED &&
                                playState != AudioTrack.PLAYSTATE_PLAYING &&
                                _playbackState.value == PlaybackState.Playing
                            ) {
                                play()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun resolveAudioManager(): AudioManager? {
        return AndroidPlatformContext.applicationContext
            ?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private fun requestAudioFocusLocked(attributes: AudioAttributes): Boolean {
        val manager = resolveAudioManager() ?: return true
        if (audioFocusRequest != null) return true
        return try {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
            val result = manager.requestAudioFocus(request)
            if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                audioFocusRequest = request
                true
            } else {
                Logger.w("AudioFocus request denied (result=$result)", "AUDIO_PLAYBACK")
                false
            }
        } catch (e: Exception) {
            Logger.w("AudioFocus request failed: ${e.message}", "AUDIO_PLAYBACK")
            true
        }
    }

    private fun abandonAudioFocusLocked() {
        val request = audioFocusRequest ?: return
        audioFocusRequest = null
        try {
            resolveAudioManager()?.abandonAudioFocusRequest(request)
        } catch (e: Exception) {
            Logger.w("Failed to abandon AudioFocus: ${e.message}", "AUDIO_PLAYBACK")
        }
    }

    private fun configureFullDuplexVoiceRoutingLocked() {
        val manager = resolveAudioManager() ?: return
        runCatching {
            if (previousAudioMode == null) {
                previousAudioMode = manager.mode
            }
            if (manager.mode != AudioManager.MODE_IN_COMMUNICATION) {
                manager.mode = AudioManager.MODE_IN_COMMUNICATION
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = manager.availableCommunicationDevices
                val hasExternalHeadset = devices.any {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
                if (!hasExternalHeadset) {
                    val speaker = devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    if (speaker != null) {
                        manager.setCommunicationDevice(speaker)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                if (!manager.isWiredHeadsetOn && !manager.isBluetoothScoOn && !manager.isBluetoothA2dpOn) {
                    manager.isSpeakerphoneOn = true
                }
            }
        }.onFailure { e ->
            Logger.w("Full-duplex voice routing fallback: ${e.message}", "AUDIO_PLAYBACK")
        }
    }

    private fun restoreAudioRoutingLocked() {
        val manager = resolveAudioManager() ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                manager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                manager.isSpeakerphoneOn = false
            }
            previousAudioMode?.let { prevMode ->
                manager.mode = prevMode
                previousAudioMode = null
            }
        }.onFailure { e ->
            Logger.w("Failed to restore audio routing: ${e.message}", "AUDIO_PLAYBACK")
        }
    }

    actual fun initAudioTrack() {
        synchronized(trackLock) {
            if (audioTrack != null) return

            configureFullDuplexVoiceRoutingLocked()

            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            requestAudioFocusLocked(attributes)

            val minBufferSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            val bufferSize = if (minBufferSize > 0) {
                (minBufferSize * 4).coerceAtLeast(8192)
            } else {
                8192
            }

            val createdTrack = try {
                AudioTrack(
                    attributes,
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                    bufferSize,
                    AudioTrack.MODE_STREAM,
                    AudioManager.AUDIO_SESSION_ID_GENERATE
                )
            } catch (e: Exception) {
                Logger.e("Failed to construct AudioTrack: ${e.message}", e, "AUDIO_PLAYBACK")
                abandonAudioFocusLocked()
                return
            }

            if (createdTrack.state != AudioTrack.STATE_INITIALIZED) {
                Logger.e("AudioTrack failed to initialize (state=${createdTrack.state})", null, "AUDIO_PLAYBACK")
                runCatching { createdTrack.release() }
                abandonAudioFocusLocked()
                return
            }

            try {
                createdTrack.play()
            } catch (e: IllegalStateException) {
                Logger.e("AudioTrack.play() failed: ${e.message}", e, "AUDIO_PLAYBACK")
                runCatching { createdTrack.release() }
                abandonAudioFocusLocked()
                return
            }

            audioTrack = createdTrack
            totalBytesWritten.set(0L)
            baseHeadPosition.set(0L)
            Logger.d("AudioPlaybackEngine initialized at $sampleRate Hz", "AUDIO_PLAYBACK")
        }
    }

    actual fun clearAudioQueue() {
        var count = 0
        while (audioQueue.tryReceive().isSuccess) {
            count++
        }
        if (count > 0) {
            Logger.d("Purged $count stale audio chunks from playback queue", "AUDIO_PLAYBACK")
        }
    }

    actual fun startConsumer() {
        initAudioTrack()
        clearAudioQueue()
        if (playbackJob?.isActive == true) return

        playbackJob = scope.launch(Dispatchers.IO) {
            try {
                while (isActive) {
                    val chunk = withTimeoutOrNull(3000.milliseconds) {
                        audioQueue.receiveCatching().getOrNull()
                    }

                    if (chunk != null && chunk.isNotEmpty()) {
                        val track = synchronized(trackLock) { audioTrack }
                        if (track != null && track.state == AudioTrack.STATE_INITIALIZED) {
                            if (_playbackState.value != PlaybackState.Playing) {
                                val started = synchronized(trackLock) {
                                    if (audioTrack !== track || track.state != AudioTrack.STATE_INITIALIZED) {
                                        false
                                    } else {
                                        try {
                                            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                                                track.play()
                                            }
                                            baseHeadPosition.set(track.playbackHeadPosition.toLong() and 0xFFFFFFFFL)
                                            totalBytesWritten.set(0L)
                                            true
                                        } catch (e: IllegalStateException) {
                                            Logger.w("AudioTrack resume play() failed: ${e.message}", "AUDIO_PLAYBACK")
                                            false
                                        }
                                    }
                                }
                                if (!started) continue
                                _playbackState.value = PlaybackState.Playing
                            }

                            if (!isActive || audioTrack !== track) break

                            val written = try {
                                track.write(chunk, 0, chunk.size)
                            } catch (e: Exception) {
                                Logger.w("AudioTrack write failed: ${e.message}", "AUDIO_PLAYBACK")
                                0
                            }
                            if (written > 0) {
                                totalBytesWritten.addAndGet(written.toLong())
                            }
                        } else if (_playbackState.value != PlaybackState.Idle) {
                            _playbackState.value = PlaybackState.Idle
                        }
                    } else {
                        if (_playbackState.value == PlaybackState.Playing || _playbackState.value == PlaybackState.Draining) {
                            _playbackState.value = PlaybackState.Draining
                            drainHardwareBuffer()
                            totalBytesWritten.set(0L)
                            _playbackState.value = PlaybackState.Idle
                            Logger.d("AudioPlaybackEngine idle (turn complete or silence timeout)", "AUDIO_PLAYBACK")
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e("Error in audio playback consumer: ${e.message}", e, "AUDIO_PLAYBACK")
                _playbackState.value = PlaybackState.Idle
            }
        }
    }

    private suspend fun drainHardwareBuffer() {
        try {
            val startGen = interruptionGeneration.get()
            val totalFramesWritten: Long = totalBytesWritten.get() / 2L
            val startHead = baseHeadPosition.get()
            var currentHead: Long = synchronized(trackLock) {
                val activeTrack = audioTrack ?: return
                if (activeTrack.playState != AudioTrack.PLAYSTATE_PLAYING) return
                activeTrack.playbackHeadPosition.toLong() and 0xFFFFFFFFL
            }
            var playedFramesThisTurn: Long = (currentHead - startHead) and 0xFFFFFFFFL

            var remainingFrames: Long = totalFramesWritten - playedFramesThisTurn
            if (remainingFrames <= 0L) return

            val calculatedWaitMs = ((remainingFrames * 1000L) / sampleRate.toLong()) + 150L
            val maxWaitMs: Long = calculatedWaitMs.coerceAtMost(5000L)
            val startTime = System.currentTimeMillis()
            var lastHead = currentHead
            var stalledSince = startTime

            while (remainingFrames > 0L &&
                interruptionGeneration.get() == startGen &&
                (System.currentTimeMillis() - startTime) < maxWaitMs
            ) {
                kotlinx.coroutines.delay(15.milliseconds)
                if (interruptionGeneration.get() != startGen) return
                val now = System.currentTimeMillis()
                currentHead = synchronized(trackLock) {
                    val activeTrack = audioTrack
                    if (activeTrack == null || activeTrack.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        return
                    }
                    activeTrack.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                }
                if (currentHead != lastHead) {
                    lastHead = currentHead
                    stalledSince = now
                } else if (now - stalledSince > 250L) {
                    break
                }
                playedFramesThisTurn = (currentHead - startHead) and 0xFFFFFFFFL
                remainingFrames = totalFramesWritten - playedFramesThisTurn
            }
            Logger.d("Hardware buffer drained successfully. Remaining frames: $remainingFrames", "AUDIO_PLAYBACK")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e("Error draining hardware buffer: ${e.message}", e, "AUDIO_PLAYBACK")
        }
    }

    actual fun interruptPlayback() {
        interruptionGeneration.incrementAndGet()
        clearAudioQueue()
        synchronized(trackLock) {
            try {
                audioTrack?.apply {
                    if (state == AudioTrack.STATE_INITIALIZED && playState == AudioTrack.PLAYSTATE_PLAYING) {
                        pause()
                        flush()
                        play()
                    }
                }
                totalBytesWritten.set(0L)
                baseHeadPosition.set(audioTrack?.playbackHeadPosition?.toLong()?.and(0xFFFFFFFFL) ?: 0L)
                _playbackState.value = PlaybackState.Idle
                Logger.d("AudioPlaybackEngine interrupted and flushed", "AUDIO_PLAYBACK")
            } catch (e: Exception) {
                Logger.e("Error flushing AudioTrack: ${e.message}", e, "AUDIO_PLAYBACK")
            }
        }
    }

    actual fun stopPlayback() {
        interruptionGeneration.incrementAndGet()
        playbackJob?.cancel()
        playbackJob = null
        clearAudioQueue()
        synchronized(trackLock) {
            try {
                audioTrack?.apply {
                    if (state == AudioTrack.STATE_INITIALIZED && playState == AudioTrack.PLAYSTATE_PLAYING) {
                        pause()
                        flush()
                        stop()
                    }
                    release()
                }
                audioTrack = null
                abandonAudioFocusLocked()
                restoreAudioRoutingLocked()
                totalBytesWritten.set(0L)
                baseHeadPosition.set(0L)
                _playbackState.value = PlaybackState.Idle
                Logger.d("AudioPlaybackEngine stopped", "AUDIO_PLAYBACK")
            } catch (e: Exception) {
                Logger.e("Error releasing AudioTrack: ${e.message}", e, "AUDIO_PLAYBACK")
            }
        }
    }
}
