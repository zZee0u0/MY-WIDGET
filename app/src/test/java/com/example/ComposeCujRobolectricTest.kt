package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeCujRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainNavigationAndEditorFlow_workEndToEnd() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("MY WIDGET").assertIsDisplayed()
        composeRule.onNodeWithTag("shortcut_photo").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("shortcut_clock").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("shortcut_calendar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("shortcut_music").performScrollTo().assertIsDisplayed()

        // Navigate across all 4 main tabs
        composeRule.onNodeWithTag("nav_studio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Widget Studio").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_collection").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("My Collection").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()

        // Return Home and open Photo Widget Editor
        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shortcut_photo").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Verify Editor controls & Shape & Border tab
        composeRule.onNodeWithTag("editor_save_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_add_home_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_tab_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shape_option_horizontal_rectangle").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Save design and verify it appears in My Collection
        composeRule.onNodeWithTag("editor_save_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_collection").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithText("Memory Frame").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Memory Frame").assertIsDisplayed()
    }
}
