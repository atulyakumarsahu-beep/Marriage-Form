package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class MarriageRegistryUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `dashboard displays all key modules and opens new registration with sample 95 auto age`() {
        composeRule.waitForIdle()

        // Dashboard hero & modules
        composeRule.onNodeWithTag("total_registration_count").assertIsDisplayed()
        composeRule.onNodeWithTag("dash_new_registration").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dash_registered_list").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dash_search").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dash_backup").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dash_settings").performScrollTo().assertIsDisplayed()

        // Navigate to New Registration
        composeRule.onNodeWithTag("dash_new_registration").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Fill sample 95/2026 via top action and verify auto-calculated ages in both form and live preview
        composeRule.onNodeWithTag("fill_sample_95_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("groom_age_display")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("Aged on Date of Marriage - 32 yrs (02.04.1994)")
        composeRule.onAllNodesWithText("Aged on Date of Marriage - 32 yrs (02.04.1994)")
            .assertCountEquals(2)

        composeRule.onNodeWithTag("bride_age_display")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("Aged on Date of Marriage - 19 yrs (05.02.2007)")
        composeRule.onAllNodesWithText("Aged on Date of Marriage - 19 yrs (05.02.2007)")
            .assertCountEquals(2)
    }
}
