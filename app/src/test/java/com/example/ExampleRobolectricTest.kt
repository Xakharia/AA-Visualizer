package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read string from context`() {
        composeRule.mainClock.autoAdvance = false
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AA Visualizer", appName)
    }

    @Test
    fun `auto main screen gestures intensity fade fps settings and navigation work cleanly`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(250)

        // Launches directly onto Fullscreen Auto Visualizer with required controls
        composeRule.onNodeWithTag("play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_favorite_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_favorites_only_chip").assertIsDisplayed()
        composeRule.onNodeWithText("\uD83C\uDF1F").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_intensity_slider").assertIsDisplayed()

        // Removed boxes/buttons/labels must not be present
        composeRule.onNodeWithTag("auto_nav_equalizer").assertDoesNotExist()
        composeRule.onNodeWithTag("change_input_button").assertDoesNotExist()
        composeRule.onNodeWithTag("authorize_capture_button").assertDoesNotExist()
        composeRule.onNodeWithText("Classic Spectrum").assertDoesNotExist()
        composeRule.onNodeWithText("Enable Media Tags").assertDoesNotExist()
        composeRule.onNodeWithText("Audio-reactive automotive dashboard active").assertDoesNotExist()

        // Double-tapping the visualizer cycles the color palette
        composeRule.onNodeWithTag("visualizer_touch_surface").performTouchInput { doubleClick() }
        composeRule.mainClock.advanceTimeBy(150)
        composeRule.onNodeWithText("Palette: Neon Violet").assertIsDisplayed()

        // Intensity bar fades out after 3 seconds and returns when tapped via pill
        composeRule.mainClock.advanceTimeBy(3200)
        composeRule.onNodeWithTag("auto_intensity_slider").assertDoesNotExist()
        composeRule.onNodeWithTag("show_intensity_button").performClick()
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.onNodeWithTag("auto_intensity_slider").assertIsDisplayed()

        // Toggle out of fullscreen to verify Android Auto presets & 4-tab navigation bar (no EQ tab)
        composeRule.onNodeWithTag("car_fullscreen_toggle").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("car_preset_AA_ULTRAWIDE").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_equalizer").assertDoesNotExist()

        // Navigate across Styles/Favorites, Lyrics, Engine & FPS settings
        composeRule.onNodeWithTag("nav_visualizer").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("favorites_only_chip")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("favorite_star_0")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("nav_lyrics").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("search_lyrics_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("fps_option_15").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fps_option_25").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fps_option_30").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fps_option_60").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fps_option_30").performClick()
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.onNodeWithText("30 FPS").assertIsDisplayed()

        composeRule.onNodeWithTag("preview_screensaver_button")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
