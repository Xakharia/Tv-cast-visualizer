package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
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
    fun `first run permissions dialog and auto dashboard navigation work cleanly`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.mainClock.advanceTimeBy(50)
            composeRule.onAllNodesWithTag("first_run_permissions_dialog")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // First run asks for Notification, Audio/Visualizer, and Media Access permissions
        composeRule.onNodeWithTag("first_run_permissions_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("grant_first_run_permissions_button").assertIsDisplayed()
        composeRule.onNodeWithTag("open_notification_access_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("dismiss_first_run_permissions_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.mainClock.advanceTimeBy(50)
            composeRule.onAllNodesWithTag("first_run_permissions_dialog")
                .fetchSemanticsNodes().isEmpty()
        }

        // Launches directly onto Fullscreen Auto Visualizer with required controls
        composeRule.onNodeWithTag("play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_favorite_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_favorites_only_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("car_fullscreen_toggle").assertIsDisplayed()
        composeRule.onNodeWithText("\uD83C\uDF1F").assertIsDisplayed()

        // Removed boxes/buttons/labels and main-menu intensity control must not be present
        composeRule.onNodeWithTag("auto_intensity_slider").assertDoesNotExist()
        composeRule.onNodeWithTag("show_intensity_button").assertDoesNotExist()
        composeRule.onNodeWithTag("auto_nav_equalizer").assertDoesNotExist()
        composeRule.onNodeWithTag("change_input_button").assertDoesNotExist()
        composeRule.onNodeWithTag("authorize_capture_button").assertDoesNotExist()
        composeRule.onNodeWithText("Classic Spectrum").assertDoesNotExist()
        composeRule.onNodeWithText("Enable Media Tags").assertDoesNotExist()
        composeRule.onNodeWithText("Audio-reactive automotive dashboard active").assertDoesNotExist()

        // Double-tapping the visualizer cycles from default Song Artwork palette to Cyber Cyan
        composeRule.onNodeWithTag("visualizer_touch_surface").performTouchInput { doubleClick() }
        composeRule.mainClock.advanceTimeBy(150)
        composeRule.onNodeWithText("Palette: Cyber Cyan").assertIsDisplayed()

        // Favorite icon, favorites lock, and fullscreen icon become invisible after 3 seconds
        composeRule.mainClock.advanceTimeBy(3500)
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.mainClock.advanceTimeBy(100)
            composeRule.onAllNodesWithTag("auto_favorite_toggle").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("auto_favorite_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("auto_favorites_only_chip").assertDoesNotExist()
        composeRule.onNodeWithTag("car_fullscreen_toggle").assertDoesNotExist()

        // Tap visualizer twice (hide HUD, then re-show HUD + top bar) to reveal fullscreen toggle
        composeRule.onNodeWithTag("visualizer_touch_surface").performClick()
        composeRule.mainClock.advanceTimeBy(350)
        composeRule.onNodeWithTag("visualizer_touch_surface").performClick()
        composeRule.mainClock.advanceTimeBy(350)
        composeRule.onNodeWithTag("car_fullscreen_toggle").assertIsDisplayed()

        // Toggle out of fullscreen to verify Android Auto presets & 4-tab navigation bar (no EQ tab)
        composeRule.onNodeWithTag("car_fullscreen_toggle").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("car_preset_AA_ULTRAWIDE").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_equalizer").assertDoesNotExist()

        // Navigate across Styles/Favorites, Lyrics, Engine & FPS settings
        composeRule.onNodeWithTag("nav_visualizer").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithText("29 Visualizer Engines").assertIsDisplayed()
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
        // Wallpaper & Media Detection Permissions box are removed from Engine menu
        composeRule.onNodeWithTag("media_detection_permissions_card").assertDoesNotExist()
        composeRule.onNodeWithText("Live Wallpaper").assertDoesNotExist()
        composeRule.onNodeWithText("Audio Analysis Input Source").assertDoesNotExist()

        composeRule.onNodeWithTag("fps_option_15").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fps_option_25").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fps_option_30").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fps_option_60").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fps_option_30").performClick()
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.onNodeWithText("30 FPS").assertIsDisplayed()

        composeRule.onNodeWithTag("match_artwork_palette_switch")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("color_scheme_ALBUM_ART")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("preview_screensaver_button")
            .performScrollTo()
            .assertIsDisplayed()

        // Input card is moved to the bottom of the Engine page
        composeRule.onNodeWithTag("input_section_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("input_source_EXTERNAL_SESSION")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
