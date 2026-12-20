@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.concurrent.atomics.ExperimentalAtomicApi::class
)

package com.nowlsantos.imperial.hardware.playback

import com.nowlsantos.imperial.platform.PlatformLock
import com.nowlsantos.imperial.platform.ioDispatcher
import com.nowlsantos.imperial.platform.platformSynchronized
import com.nowlsantos.imperial.utils.Logger
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.get
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioFormat
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVAudioPCMFormatInt16
import platform.AVFAudio.AVAudioPlayerNode
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionAllowBluetooth
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionModeVoiceChat
import platform.AVFAudio.setActive
import platform.posix.memcpy
import kotlin.concurrent.atomics.AtomicInt
import kotlin.time.Duration.Companion.milliseconds

/**
 * AUDIO PLAYBACK ENGINE (iOS)
 * Encapsulates AVAudioEngine + AVAudioPlayerNode for 24kHz PCM 16-bit Mono streaming playback.
 */
actual class AudioPlaybackEngine actual constructor(
    private val scope: CoroutineScope,
    private val sampleRate: Int
) {
    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    actual val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    actual val audioQueue: Channel<ByteArray?> = Channel(capacity = 256)

    private val lock = PlatformLock()
    private var audioEngine: AVAudioEngine? = null
    private var playerNode: AVAudioPlayerNode? = null
    private var pcmFormat: AVAudioFormat? = null
    private var playbackJob: Job? = null
    private val pendingBuffers = AtomicInt(0)

    actual fun initAudioTrack() {
        platformSynchronized(lock) {
            if (audioEngine != null) return@platformSynchronized
            val session = AVAudioSession.sharedInstance()
            session.setCategory(
                AVAudioSessionCategoryPlayAndRecord,
                mode = AVAudioSessionModeVoiceChat,
                options = AVAudioSessionCategoryOptionDefaultToSpeaker or AVAudioSessionCategoryOptionAllowBluetooth,
                error = null
            )
            session.setActive(true, error = null)

            val engine = AVAudioEngine()
            val player = AVAudioPlayerNode()
            val format = AVAudioFormat(
                commonFormat = AVAudioPCMFormatInt16,
                sampleRate = sampleRate.toDouble(),
                channels = 1u,
                interleaved = true
            )
            engine.attachNode(player)
            engine.connect(player, to = engine.mainMixerNode, format = format)
            player.volume = 1.0f
            engine.mainMixerNode.outputVolume = 1.0f
            engine.prepare()
            val started = engine.startAndReturnError(null)
            if (!started) {
                Logger.e("iOS AVAudioEngine failed to start playback", null, "AUDIO_PLAYBACK")
                engine.stop()
                return@platformSynchronized
            }
            player.play()

            audioEngine = engine
            playerNode = player
            pcmFormat = format
            pendingBuffers.store(0)
            Logger.d("iOS AudioPlaybackEngine initialized at $sampleRate Hz", "AUDIO_PLAYBACK")
        }
    }

    actual fun clearAudioQueue() {
        while (audioQueue.tryReceive().isSuccess) {
            // drain queued buffers
        }
    }

    actual fun startConsumer() {
        initAudioTrack()
        clearAudioQueue()
        if (playbackJob?.isActive == true) return

        playbackJob = scope.launch(ioDispatcher) {
            try {
                while (isActive) {
                    val chunk = withTimeoutOrNull(3000.milliseconds) {
                        audioQueue.receiveCatching().getOrNull()
                    }

                    if (chunk != null && chunk.isNotEmpty()) {
                        scheduleChunk(chunk)
                    } else if (_playbackState.value == PlaybackState.Playing || _playbackState.value == PlaybackState.Draining) {
                        _playbackState.value = PlaybackState.Draining
                        var waitedMs = 0
                        while (pendingBuffers.load() > 0 && waitedMs < 5000) {
                            delay(20.milliseconds)
                            waitedMs += 20
                        }
                        _playbackState.value = PlaybackState.Idle
                        Logger.d("iOS AudioPlaybackEngine idle", "AUDIO_PLAYBACK")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e("Error in iOS audio playback consumer: ${e.message}", e, "AUDIO_PLAYBACK")
                _playbackState.value = PlaybackState.Idle
            }
        }
    }

    private fun scheduleChunk(chunk: ByteArray) {
        val (format, player) = platformSynchronized(lock) {
            val activeFormat = pcmFormat ?: return@platformSynchronized null
            val activePlayer = playerNode ?: return@platformSynchronized null
            if (audioEngine == null) return@platformSynchronized null
            activeFormat to activePlayer
        } ?: return

        val frameCount = (chunk.size / 2).toUInt()
        if (frameCount == 0u) return

        val buffer = AVAudioPCMBuffer(pCMFormat = format, frameCapacity = frameCount)
        buffer.frameLength = frameCount
        val dst = buffer.int16ChannelData?.get(0) ?: return
        chunk.usePinned { pinned ->
            memcpy(dst, pinned.addressOf(0), (frameCount.toInt() * 2).toULong())
        }

        platformSynchronized(lock) {
            if (playerNode !== player) return@platformSynchronized
            if (_playbackState.value != PlaybackState.Playing) {
                if (!player.playing) {
                    player.play()
                }
                _playbackState.value = PlaybackState.Playing
            }
            pendingBuffers.fetchAndAdd(1)
            player.scheduleBuffer(buffer) {
                pendingBuffers.fetchAndAdd(-1)
            }
        }
    }

    actual fun interruptPlayback() {
        clearAudioQueue()
        platformSynchronized(lock) {
            playerNode?.stop()
            playerNode?.play()
            pendingBuffers.store(0)
            _playbackState.value = PlaybackState.Idle
            Logger.d("iOS AudioPlaybackEngine interrupted and flushed", "AUDIO_PLAYBACK")
        }
    }

    actual fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        clearAudioQueue()
        platformSynchronized(lock) {
            playerNode?.stop()
            audioEngine?.stop()
            playerNode = null
            audioEngine = null
            pcmFormat = null
            pendingBuffers.store(0)
            _playbackState.value = PlaybackState.Idle
            Logger.d("iOS AudioPlaybackEngine stopped", "AUDIO_PLAYBACK")
        }
    }
}
