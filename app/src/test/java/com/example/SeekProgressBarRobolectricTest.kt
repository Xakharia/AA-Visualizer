package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.example.ui.dashboard.ExpandableSeekProgressBar
import com.example.ui.theme.AAVisualizerTheme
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
        composeRule.mainClock.advanceTimeBy(150)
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
}
