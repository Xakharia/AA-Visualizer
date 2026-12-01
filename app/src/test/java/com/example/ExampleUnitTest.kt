package com.example

import android.media.session.PlaybackState
import com.example.audio.FftProcessor
import com.example.data.remote.LrcParser
import com.example.model.ALLOWED_FPS_OPTIONS
import com.example.model.AudioInputSource
import com.example.model.PlaybackStatus
import com.example.model.VisualizerColorScheme
import com.example.model.VisualizerConfig
import com.example.model.VisualizerStyle
import com.example.service.MediaSessionBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class ExampleUnitTest {

    @Test
    fun visualizerCollectionHas27UniqueStylesAndFavoritesFilteringWorks() {
        val styles = VisualizerStyle.entries
        assertEquals(27, styles.size)
        assertEquals(27, styles.map { it.index }.distinct().size)
        assertEquals(VisualizerStyle.STEREO_LED_VERTICAL, styles[24])
        assertEquals(VisualizerStyle.STEREO_LED_HORIZONTAL, styles[25])
        assertEquals(VisualizerStyle.ANALOG_STEREO_VU, styles[26])

        val cfgAll = VisualizerConfig(favoriteStyleIndices = setOf(2, 5, 26), favoritesOnlyMode = false)
        assertEquals(27, cfgAll.displayableStyles().size)

        val cfgFavOnly = cfgAll.copy(favoritesOnlyMode = true)
        assertEquals(listOf(2, 5, 26), cfgFavOnly.displayableStyles().map { it.index })

        val cfgEmptyFavFallback = VisualizerConfig(favoriteStyleIndices = emptySet(), favoritesOnlyMode = true)
        assertEquals(27, cfgEmptyFavFallback.displayableStyles().size)
    }

    @Test
    fun fpsOptionsAndColorSchemesAreValid() {
        assertEquals(listOf(15, 25, 30, 60), ALLOWED_FPS_OPTIONS)
        assertEquals(60, VisualizerConfig().targetFps)
        assertTrue(VisualizerConfig().glowBlur > 0.5f)
        assertTrue(VisualizerColorScheme.entries.size >= 2)
    }

    @Test
    fun mediaSessionPlaybackStatesMapAccurately() {
        assertEquals(PlaybackStatus.PLAYING, MediaSessionBridge.mapPlaybackState(PlaybackState.STATE_PLAYING))
        assertEquals(PlaybackStatus.PLAYING, MediaSessionBridge.mapPlaybackState(PlaybackState.STATE_FAST_FORWARDING))
        assertEquals(PlaybackStatus.PLAYING, MediaSessionBridge.mapPlaybackState(PlaybackState.STATE_REWINDING))
        assertEquals(PlaybackStatus.PAUSED, MediaSessionBridge.mapPlaybackState(PlaybackState.STATE_PAUSED))
        assertEquals(PlaybackStatus.PAUSED, MediaSessionBridge.mapPlaybackState(PlaybackState.STATE_BUFFERING))
        assertEquals(PlaybackStatus.STOPPED, MediaSessionBridge.mapPlaybackState(PlaybackState.STATE_STOPPED))
        assertEquals(PlaybackStatus.STOPPED, MediaSessionBridge.mapPlaybackState(PlaybackState.STATE_NONE))
        assertEquals(PlaybackStatus.IDLE, MediaSessionBridge.mapPlaybackState(null))
    }

    @Test
    fun defaultInputSourceIsExternalPlayerSessionAndNoSampleSourceExists() {
        assertEquals(AudioInputSource.EXTERNAL_SESSION, AudioInputSource.entries.first())
        assertTrue(AudioInputSource.entries.none { it.name.contains("BUILTIN") })
    }

    @Test
    fun lrcParserExtractsSyncedLinesInOrder() {
        val sampleLrc = """
            [00:12.50]First line here
            [00:05.20]Intro line
            [01:02.00]Chorus begins
        """.trimIndent()
        val parsed = LrcParser.parse(sampleLrc, null, 180)
        assertEquals(3, parsed.size)
        assertEquals(5_200L, parsed[0].timeMs)
        assertEquals("Intro line", parsed[0].text)
        assertEquals(12_500L, parsed[1].timeMs)
        assertEquals(62_000L, parsed[2].timeMs)
    }

    @Test
    fun fftProcessorDetectsAudioEnergy() {
        val fft = FftProcessor(1024, 44100)
        val pcm = ShortArray(1024) { i ->
            (sin(2.0 * PI * 440.0 * i / 44100.0) * 16000.0).toInt().toShort()
        }
        val frame = fft.processPcm16(pcm, pcm.size)
        assertTrue(frame.rms > 0.1f)
        assertTrue(frame.spectrum.any { it > 0.1f })
    }
}
