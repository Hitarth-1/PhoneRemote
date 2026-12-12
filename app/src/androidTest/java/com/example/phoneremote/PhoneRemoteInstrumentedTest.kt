package com.example.phoneremote

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhoneRemoteInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun allTabsAndSlidesLayoutWorkOnDevice() {
        composeRule.onNodeWithText("MEDIA").performClick()
        composeRule.onNodeWithText("VOL +").assertIsDisplayed()
        composeRule.onNodeWithText("VOL −").assertIsDisplayed()

        composeRule.onNodeWithText("SLIDES").performClick()
        composeRule.onNodeWithText("← PREV").assertIsDisplayed()
        composeRule.onNodeWithText("NEXT →").assertIsDisplayed()
        composeRule.onAllNodesWithText("START").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("END").assertIsDisplayed()
        composeRule.onNodeWithText("BLACK").assertIsDisplayed()
        composeRule.onNodeWithTag("presenter_trackpad").assertHeightIsAtLeast(240.dp)

        composeRule.onNodeWithText("✓ DRAW TICK").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("○ DRAW CIRCLE").performScrollTo().assertIsDisplayed()
    }
}
