package com.example.model

import androidx.compose.runtime.Immutable

enum class OutputDeviceType(val label: String, val shortLabel: String) {
    PHONE_SPEAKER("Smartphone Speakers", "Phone"),
    HEADPHONES_BLUETOOTH("Headphones & BT Earbuds", "Headphones"),
    EXTERNAL_SPEAKER("External Speakers", "External"),
    USB_DAC("USB DAC", "USB DAC"),
    CAR_AUDIO("Car Audio System", "Car Audio")
}

enum class AudioInputSource(val label: String, val description: String) {
    PLAYBACK_CAPTURE("Internal Audio Capture", "Android 10+ AudioPlaybackCapture via MediaProjection & AudioRecord FFT"),
    MICROPHONE("Microphone Input", "Universal ambient audio capture via AudioRecord FFT"),
    EXTERNAL_SESSION("External Player Session", "Hooks players broadcasting AudioEffect session IDs (e.g., Poweramp)"),
    LOCAL_FILE("Local Audio File", "Play & visualize an audio file from device storage")
}

enum class PlaybackStatus(val label: String) {
    PLAYING("Playing"),
    PAUSED("Paused"),
    STOPPED("Stopped"),
    IDLE("Idle")
}

@Immutable
data class PlaybackMetadata(
    val packageName: String = "",
    val appLabel: String = "No Media App",
    val title: String = "No Track Playing",
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val audioSessionId: Int = 0,
    val artworkUri: String? = null,
    val artworkBytes: ByteArray? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class AudioAnalysisFrame(
    val spectrum: FloatArray = FloatArray(64),
    val waveform: FloatArray = FloatArray(128),
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val rms: Float = 0f,
    val beatIntensity: Float = 0f,
    val isBeat: Boolean = false,
    val peakDb: Float = -60f,
    val timestampMs: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioAnalysisFrame) return false
        return timestampMs == other.timestampMs && rms == other.rms && beatIntensity == other.beatIntensity
    }

    override fun hashCode(): Int = timestampMs.hashCode() * 31 + rms.hashCode()
}
