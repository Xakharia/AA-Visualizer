package com.example

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import com.example.model.LyricFontSize
import com.example.model.LyricLine
import com.example.model.LyricTransitionEffect
import com.example.model.LyricsUiState
import com.example.model.PlaybackMetadata
import com.example.model.SyncedLyrics
import com.example.model.VisualizerColorScheme
import com.example.model.VisualizerConfig
import com.example.ui.dashboard.ExpandableSeekProgressBar
import com.example.ui.lyrics.LyricsScreen
import com.example.ui.theme.AAVisualizerTheme
import com.example.ui.visualizer.extractAlbumArtPalette
import com.example.ui.visualizer.resolveVisualizerPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SeekProgressBarRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `album art palette extractor picks distinct vibrant colors and applies to default scheme`() {
        val w = 64
        val h = 64
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            if (x < 40) AndroidColor.rgb(220, 40, 60) else AndroidColor.rgb(20, 180, 235)
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)

        val (primary, secondary) = extractAlbumArtPalette(bmp)
        assertNotNull(primary)
        assertNotNull(secondary)
        assertNotEquals(primary, secondary)

        val cfg = VisualizerConfig()
        val resolved = resolveVisualizerPalette(cfg, primary, secondary)
        assertTrue(cfg.colorScheme == VisualizerColorScheme.ALBUM_ART)
        assertNotEquals(resolved.primary, resolved.secondary)
    }

    @Test
    fun `progress bar expands on touch seeks forward and backward and collapses after 5 seconds`() {
        composeRule.mainClock.autoAdvance = false
        var currentPosMs by mutableLongStateOf(60_000L)
        val durationMs = 200_000L

        composeRule.setContent {
            AAVisualizerTheme {
                ExpandableSeekProgressBar(
                    positionMs = currentPosMs,
                    durationMs = durationMs,
                    onSeekTo = { target -> currentPosMs = target }
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)

        // Initially collapsed: thumb is hidden
        composeRule.onNodeWithTag("playback_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("playback_progress_thumb").assertDoesNotExist()

        // Touch & drag right (forward) -> expands & seeks forward
        composeRule.onNodeWithTag("playback_progress_bar").performTouchInput {
            swipeRight(startX = width * 0.3f, endX = width * 0.85f)
        }
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.mainClock.advanceTimeBy(50)
            composeRule.onAllNodesWithTag("playback_progress_thumb").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("playback_progress_thumb").assertIsDisplayed()
        assertTrue("Expected forward seek > 120s, got $currentPosMs", currentPosMs > 120_000L)

        // Touch & drag left (backward) -> stays expanded & seeks backward
        val afterForward = currentPosMs
        composeRule.onNodeWithTag("playback_progress_bar").performTouchInput {
            swipeLeft(startX = width * 0.8f, endX = width * 0.2f)
        }
        composeRule.mainClock.advanceTimeBy(150)
        composeRule.onNodeWithTag("playback_progress_thumb").assertIsDisplayed()
        assertTrue("Expected backward seek < $afterForward, got $currentPosMs", currentPosMs < afterForward)

        // Tap near midpoint -> resets 5s timer and seeks near 50%
        composeRule.onNodeWithTag("playback_progress_bar").performTouchInput {
            click(Offset(width * 0.5f, height * 0.5f))
        }
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.onNodeWithTag("playback_progress_thumb").assertIsDisplayed()

        // After 5 seconds without touch, collapses back to normal size
        composeRule.mainClock.advanceTimeBy(5200)
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.mainClock.advanceTimeBy(100)
            composeRule.onAllNodesWithTag("playback_progress_thumb").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("playback_progress_thumb").assertDoesNotExist()
    }

    @Test
    fun `lyrics tap cycles font size hold cycles transition effect and farsi renders rtl`() {
        composeRule.mainClock.autoAdvance = false
        var fontSize by mutableStateOf(LyricFontSize.NORMAL)
        var effect by mutableStateOf(LyricTransitionEffect.NORMAL)

        fun settle(ms: Long = 100L) {
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(ms)
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        val farsiLyrics = LyricsUiState(
            lyrics = SyncedLyrics(
                trackTitle = "Ghazal",
                artistName = "Artist",
                durationSec = 180,
                lines = listOf(
                    LyricLine(0L, "شب است و سکوت"),
                    LyricLine(5000L, "پروانه به شوق نور")
                ),
                isSynced = true
            ),
            activeLineIndex = 0
        )

        composeRule.setContent {
            AAVisualizerTheme {
                LyricsScreen(
                    playback = PlaybackMetadata(title = "Ghazal", artist = "Artist"),
                    lyricsState = farsiLyrics,
                    autoLyricsEnabled = true,
                    lyricFontSize = fontSize,
                    lyricTransitionEffect = effect,
                    onSetAutoLyrics = {},
                    onRefreshLyrics = { _, _, _ -> },
                    onAdjustOffset = {},
                    onCycleFontSize = { fontSize = fontSize.next() },
                    onCycleTransitionEffect = { effect = effect.next() }
                )
            }
        }
        settle(100)

        // Farsi line uses RTL layout direction
        composeRule.onNodeWithTag("lyric_line_0")
            .assertIsDisplayed()
            .assert(SemanticsMatcher("LayoutDirection is Rtl") { it.layoutInfo.layoutDirection == LayoutDirection.Rtl })

        // Tap lyric line cycles Normal -> Big -> Very Big -> Normal
        composeRule.onNodeWithTag("lyric_line_0").performClick()
        settle(200)
        assertEquals(LyricFontSize.BIG, fontSize)
        composeRule.onNodeWithTag("lyric_font_size_chip").assertTextContains("Font: Big")
        composeRule.onNodeWithTag("lyrics_feedback_pill").assertIsDisplayed()

        composeRule.onNodeWithTag("lyric_line_0").performClick()
        settle(200)
        assertEquals(LyricFontSize.VERY_BIG, fontSize)
        composeRule.onNodeWithTag("lyric_font_size_chip").assertTextContains("Font: Very Big")

        composeRule.onNodeWithTag("lyric_line_0").performClick()
        settle(200)
        assertEquals(LyricFontSize.NORMAL, fontSize)
        composeRule.onNodeWithTag("lyric_font_size_chip").assertTextContains("Font: Normal")

        // Click and hold (long press) lyric line cycles Normal -> Fade -> Slide Right-to-Left -> Flow
        composeRule.onNodeWithTag("lyric_line_0").performTouchInput { longClick() }
        settle(200)
        assertEquals(LyricTransitionEffect.FADE, effect)
        composeRule.onNodeWithTag("lyric_effect_chip").assertTextContains("Effect: Fade")

        composeRule.onNodeWithTag("lyric_line_0").performTouchInput { longClick() }
        settle(200)
        assertEquals(LyricTransitionEffect.SLIDE_RTL, effect)
        composeRule.onNodeWithTag("lyric_effect_chip").assertTextContains("Effect: Slide Right-to-Left")

        composeRule.onNodeWithTag("lyric_line_0").performTouchInput { longClick() }
        settle(200)
        assertEquals(LyricTransitionEffect.FLOW, effect)
        composeRule.onNodeWithTag("lyric_effect_chip").assertTextContains("Effect: Flow")

        composeRule.onNodeWithTag("lyric_line_0").performTouchInput { longClick() }
        settle(200)
        assertEquals(LyricTransitionEffect.NORMAL, effect)
        composeRule.onNodeWithTag("lyric_effect_chip").assertTextContains("Effect: Normal")
    }

    @Test
    fun `animated lyric banner renders arabic rtl and cycles font size and effect`() {
        composeRule.mainClock.autoAdvance = false
        var fontSize by mutableStateOf(LyricFontSize.NORMAL)
        var effect by mutableStateOf(LyricTransitionEffect.NORMAL)
        var line by mutableStateOf("أهواك وأتمنى لو أنساك")

        fun settle(ms: Long = 100L) {
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(ms)
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        composeRule.setContent {
            AAVisualizerTheme {
                com.example.ui.lyrics.AnimatedLyricLineBanner(
                    lyricText = line,
                    fontSize = fontSize,
                    transitionEffect = effect,
                    onCycleFontSize = { fontSize = fontSize.next() },
                    onCycleTransitionEffect = { effect = effect.next() }
                )
            }
        }
        settle(100)

        composeRule.onNodeWithTag("lyric_banner_interactive")
            .assertIsDisplayed()
        composeRule.onNodeWithText("أهواك وأتمنى لو أنساك", useUnmergedTree = true)
            .assertIsDisplayed()
            .assert(SemanticsMatcher("LayoutDirection is Rtl") { it.layoutInfo.layoutDirection == LayoutDirection.Rtl })

        // Tap banner cycles font size and displays feedback
        composeRule.onNodeWithTag("lyric_banner_interactive").performClick()
        settle(200)
        assertEquals(LyricFontSize.BIG, fontSize)
        composeRule.onNodeWithTag("lyric_banner_feedback", useUnmergedTree = true)
            .assertTextContains("Font: Big")

        // Long-press banner cycles transition effect and animates next Arabic lyric line
        composeRule.onNodeWithTag("lyric_banner_interactive").performTouchInput { longClick() }
        settle(200)
        assertEquals(LyricTransitionEffect.FADE, effect)
        composeRule.onNodeWithTag("lyric_banner_feedback", useUnmergedTree = true)
            .assertTextContains("Effect: Fade")

        line = "يا مسافر وحدك"
        settle(450)
        composeRule.onNodeWithText("يا مسافر وحدك", useUnmergedTree = true)
            .assertIsDisplayed()
            .assert(SemanticsMatcher("LayoutDirection is Rtl") { it.layoutInfo.layoutDirection == LayoutDirection.Rtl })
    }
}
