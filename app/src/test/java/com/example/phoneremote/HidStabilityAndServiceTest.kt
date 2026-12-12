package com.example.phoneremote

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HidStabilityAndServiceTest {

    private lateinit var ctx: Context

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        Hid.resetForTests()
    }

    @Test
    fun hidCallback_handlesNullDevicesAndNullDataWithoutCrashing() {
        val hid = Hid.getInstance(ctx)
        hid.invokeCallbackForTestNullSafety()
        assertEquals(ConnectionState.OFFLINE, hid.connectionState)
    }

    @Test
    fun hidService_startFollowedByImmediateStopDoesNotCrash() {
        HidService.setAppInForeground(true)
        val serviceController = Robolectric.buildService(HidService::class.java, Intent(ctx, HidService::class.java).apply {
            putExtra("device_name", "Test PC")
        })
        HidService.markPendingStopForTest()
        serviceController.create().startCommand(0, 0)
        // Should reach here cleanly without ForegroundServiceDidNotStartInTimeException or NPE
    }

    @Test
    fun hidService_disconnectActionRunsSafelyWithoutCrash() {
        val intent = Intent(ctx, HidService::class.java).apply {
            action = "com.example.phoneremote.ACTION_DISCONNECT"
        }
        val controller = Robolectric.buildService(HidService::class.java, intent)
        controller.create().startCommand(0, 0)
    }
}
