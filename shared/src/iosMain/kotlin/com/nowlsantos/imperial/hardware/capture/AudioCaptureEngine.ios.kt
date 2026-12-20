@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.concurrent.atomics.ExperimentalAtomicApi::class
)

package com.nowlsantos.imperial.hardware.capture

import com.nowlsantos.imperial.platform.PlatformLock
import com.nowlsantos.imperial.platform.platformSynchronized
import com.nowlsantos.imperial.utils.Logger
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.get
import kotlinx.cinterop.pointed
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.AVFAudio.AVAudioConverter
import platform.AVFAudio.AVAudioConverterInputStatus_HaveData
import platform.AVFAudio.AVAudioConverterInputStatus_NoDataNow
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioFormat
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVAudioPCMFormatInt16
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionAllowBluetooth
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionModeVoiceChat
import platform.AVFAudio.AVAudioSessionRecordPermissionGranted
import platform.AVFAudio.setActive
import platform.posix.memcpy
import kotlin.concurrent.atomics.AtomicBoolean

/**
 * AUDIO CAPTURE ENGINE (iOS)
 * 16kHz 16-bit Mono PCM audio capture using AVAudioEngine + AVAudioConverter.
 */
actual class AudioCaptureEngine {
    companion object {
        const val SAMPLE_RATE = 16000.0
        const val CHUNK_SIZE = 3200
    }

    private val captureLock = PlatformLock()
    private val isCapturing = AtomicBoolean(false)
    private val isMuted = AtomicBoolean(false)
    private var audioEngine: AVAudioEngine? = null

    actual fun hasRecordPermission(): Boolean {
        return AVAudioSession.sharedInstance().recordPermission == AVAudioSessionRecordPermissionGranted
    }

    actual fun startCaptureStream(): Flow<ByteArray> = callbackFlow {
        if (!hasRecordPermission()) {
            Logger.e("iOS RECORD_AUDIO permission missing for capture stream", null, "AUDIO_CAPTURE")
            close()
            return@callbackFlow
        }

        val engine = platformSynchronized(captureLock) {
            if (isCapturing.load() || audioEngine != null) {
                stopCaptureInternal()
            }
            val session = AVAudioSession.sharedInstance()
            session.setCategory(
                AVAudioSessionCategoryPlayAndRecord,
                mode = AVAudioSessionModeVoiceChat,
                options = AVAudioSessionCategoryOptionDefaultToSpeaker or AVAudioSessionCategoryOptionAllowBluetooth,
                error = null
            )
            session.setActive(true, error = null)
            AVAudioEngine().also { audioEngine = it }
        }
        val inputNode = engine.inputNode
        val inputFormat = inputNode.outputFormatForBus(0u)
        val targetFormat = AVAudioFormat(
            commonFormat = AVAudioPCMFormatInt16,
            sampleRate = SAMPLE_RATE,
            channels = 1u,
            interleaved = true
        )

        val converter = AVAudioConverter(fromFormat = inputFormat, toFormat = targetFormat)
        var pcmBuffer = ByteArray(CHUNK_SIZE * 4)
        var pcmLength = 0

        inputNode.installTapOnBus(
            bus = 0u,
            bufferSize = 1600u,
            format = inputFormat
        ) { buffer, _ ->
            if (buffer == null || !isCapturing.load() || isMuted.load()) return@installTapOnBus

            val ratio = SAMPLE_RATE / inputFormat.sampleRate
            val outFrames = ((buffer.frameLength.toDouble() * ratio).toUInt() + 16u).coerceAtLeast(160u)
            val converted = AVAudioPCMBuffer(pCMFormat = targetFormat, frameCapacity = outFrames)

            var fedInput = false
            converter.convertToBuffer(converted, error = null) { _, outStatus ->
                if (!fedInput) {
                    fedInput = true
                    outStatus?.pointed?.value = AVAudioConverterInputStatus_HaveData
                    buffer
                } else {
                    outStatus?.pointed?.value = AVAudioConverterInputStatus_NoDataNow
                    null
                }
            }

            val frames = converted.frameLength.toInt()
            val int16Ptr = converted.int16ChannelData?.get(0)
            if (frames > 0 && int16Ptr != null) {
                val byteCount = frames * 2
                val needed = pcmLength + byteCount
                if (needed > pcmBuffer.size) {
                    pcmBuffer = pcmBuffer.copyOf(maxOf(pcmBuffer.size * 2, needed))
                }
                pcmBuffer.usePinned { pinned ->
                    memcpy(pinned.addressOf(pcmLength), int16Ptr, byteCount.toULong())
                }
                pcmLength += byteCount

                var readOffset = 0
                while (pcmLength - readOffset >= CHUNK_SIZE) {
                    val out = pcmBuffer.copyOfRange(readOffset, readOffset + CHUNK_SIZE)
                    readOffset += CHUNK_SIZE
                    trySend(out)
                }
                if (readOffset > 0) {
                    val remaining = pcmLength - readOffset
                    if (remaining > 0) {
                        pcmBuffer.copyInto(
                            destination = pcmBuffer,
                            destinationOffset = 0,
                            startIndex = readOffset,
                            endIndex = pcmLength
                        )
                    }
                    pcmLength = remaining
                }
            }
        }

        isCapturing.store(true)
        engine.prepare()
        val started = engine.startAndReturnError(null)
        if (!started) {
            Logger.e("iOS AVAudioEngine failed to start capture", null, "AUDIO_CAPTURE")
            stopCapture()
            close()
            return@callbackFlow
        }
        Logger.d("iOS AudioCaptureEngine started recording at 16000 Hz", "AUDIO_CAPTURE")

        awaitClose {
            stopCapture()
        }
    }

    actual fun pauseRecording() {
        isMuted.store(true)
    }

    actual fun resumeRecording() {
        isMuted.store(false)
    }

    private fun stopCaptureInternal() {
        isMuted.store(false)
        if (!isCapturing.compareAndSet(true, false) && audioEngine == null) return
        try {
            audioEngine?.inputNode?.removeTapOnBus(0u)
            audioEngine?.stop()
            audioEngine = null
            Logger.d("iOS AudioCaptureEngine stopped cleanly", "AUDIO_CAPTURE")
        } catch (e: Exception) {
            Logger.e("Error stopping iOS AudioCaptureEngine: ${e.message}", e, "AUDIO_CAPTURE")
        }
    }

    actual fun stopCapture() {
        platformSynchronized(captureLock) {
            stopCaptureInternal()
        }
    }
}
