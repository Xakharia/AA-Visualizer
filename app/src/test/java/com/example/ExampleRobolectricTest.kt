package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
    fun `fullscreen auto main screen and navigation work cleanly`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(250)

        // Launches directly onto Fullscreen Auto Visualizer with required controls
        composeRule.onNodeWithTag("play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("change_input_button").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_favorite_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_favorites_only_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_intensity_slider").assertIsDisplayed()
        composeRule.onNodeWithText("Audio-reactive automotive dashboard active").assertDoesNotExist()

        // Toggle out of fullscreen to verify Android Auto presets & nav bar
        composeRule.onNodeWithTag("car_fullscreen_toggle").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("car_preset_AA_ULTRAWIDE").assertIsDisplayed()

        // Navigate across Styles/Favorites, Equalizer, Lyrics, Engine
        composeRule.onNodeWithTag("nav_visualizer").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("favorites_only_chip")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("favorite_star_0")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("nav_equalizer").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("master_eq_switch").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_lyrics").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("search_lyrics_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("preview_screensaver_button")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
