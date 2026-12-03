package com.nowlsantos.imperial.hardware.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow

sealed interface PlaybackState {
    data object Idle : PlaybackState
    data object Playing : PlaybackState
    data object Draining : PlaybackState
}

/**
 * AUDIO PLAYBACK ENGINE
 * Cross-platform 24kHz PCM 16-bit Mono streaming audio playback engine.
 */
expect class AudioPlaybackEngine(
    scope: CoroutineScope,
    sampleRate: Int = 24000
) {
    val playbackState: StateFlow<PlaybackState>
    val audioQueue: Channel<ByteArray?>

    fun initAudioTrack()
    fun clearAudioQueue()
    fun startConsumer()
    fun interruptPlayback()
    fun stopPlayback()
}
