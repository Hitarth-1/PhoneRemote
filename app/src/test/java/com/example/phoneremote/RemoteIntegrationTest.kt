package com.example.phoneremote

import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.phoneremote.ui.MediaScreen
import com.example.phoneremote.ui.NothingTheme
import com.example.phoneremote.ui.PresenterScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class RemoteIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var ctx: Context
    private lateinit var hid: Hid

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        Hid.resetForTests()
        hid = Hid.getInstance(ctx)
    }

    @Test
    fun mediaScreen_holdingVolumeUpAndDownRepeatsCommands() {
        val sentUsages = mutableListOf<Int>()
        hid.onMediaDispatchForTest = { usage: Int -> sentUsages.add(usage) }

        composeRule.setContent {
            NothingTheme {
                MediaScreen(hid)
            }
        }

        // Hold Volume + while advancing virtual clock -> should fire initial + multiple repeats
        composeRule.onNodeWithText("VOL +").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(650L)
        composeRule.onNodeWithText("VOL +").performTouchInput { up() }
        composeRule.waitForIdle()
        val volUpCount = sentUsages.count { it == 0xE9 }
        assertTrue("Expected repeated VOL + sends while held, got $volUpCount", volUpCount >= 3)

        sentUsages.clear()

        // Hold Volume - while advancing virtual clock -> should fire initial + multiple repeats
        composeRule.onNodeWithText("VOL −").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(650L)
        composeRule.onNodeWithText("VOL −").performTouchInput { up() }
        composeRule.waitForIdle()
        val volDownCount = sentUsages.count { it == 0xEA }
        assertTrue("Expected repeated VOL − sends while held, got $volDownCount", volDownCount >= 3)
    }

    @Test
    fun presenterScreen_showsSlideControlsAndLargeTrackpadFirst_thenCircleAndTickOnScroll() {
        composeRule.setContent {
            NothingTheme {
                PresenterScreen(hid)
            }
        }

        // First appear: Next, Previous, Start, End, Black and large trackpad
        composeRule.onNodeWithText("← PREV").assertIsDisplayed()
        composeRule.onNodeWithText("NEXT →").assertIsDisplayed()
        composeRule.onAllNodesWithText("START").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("END").assertIsDisplayed()
        composeRule.onNodeWithText("BLACK").assertIsDisplayed()

        val trackpad = composeRule.onNodeWithTag("presenter_trackpad")
        trackpad.assertIsDisplayed()
        trackpad.assertHeightIsAtLeast(240.dp)

        // When scrolled down: Circle and Tick options appear and are clickable
        composeRule.onNodeWithText("✓ DRAW TICK").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithText("○ DRAW CIRCLE").performScrollTo().assertIsDisplayed().performClick()
    }

    @Test
    fun appNavigation_switchesAcrossAllTabsWithoutCrashing() {
        composeRule.setContent {
            NothingTheme {
                PhoneRemoteRoot(
                    hid = hid,
                    onTabChanged = {},
                    onRequestPermissions = {},
                    onRequestDiscoverable = {},
                    onRequestEnableBluetooth = {}
                )
            }
        }

        listOf("MOUSE", "KEYS", "MEDIA", "SLIDES", "LINK").forEach { tab ->
            composeRule.onNodeWithText(tab).performClick()
            composeRule.waitForIdle()
        }
        assertEquals(ConnectionState.OFFLINE, hid.connectionState)
    }
}
