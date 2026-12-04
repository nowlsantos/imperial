package com.nowlsantos.imperial.hardware.capture

import kotlinx.coroutines.flow.Flow

/**
 * AUDIO CAPTURE ENGINE
 * High-performance 16kHz 16-bit Mono PCM audio capture with 100ms chunking (3200 bytes).
 */
expect class AudioCaptureEngine {
    fun hasRecordPermission(): Boolean
    fun startCaptureStream(): Flow<ByteArray>
    fun pauseRecording()
    fun resumeRecording()
    fun stopCapture()
}
