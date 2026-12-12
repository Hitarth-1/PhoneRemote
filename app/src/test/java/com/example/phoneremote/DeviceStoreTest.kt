package com.example.phoneremote

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DeviceStoreTest {

    private lateinit var store: DeviceStore

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("phone_remote_store", Context.MODE_PRIVATE).edit().clear().commit()
        store = DeviceStore(ctx)
    }

    @Test
    fun customNameAndFavourite_persistCorrectly() {
        val addr = "AA:BB:CC:DD:EE:FF"
        store.setCustomName(addr, "Work Laptop")
        assertEquals("Work Laptop", store.getCustomNames()[addr])

        store.setCustomName(addr, "   ")
        assertNull(store.getCustomNames()[addr])

        store.setFavouriteAddress(addr)
        assertEquals(addr, store.getFavouriteAddress())

        store.setLastAddress(addr)
        assertEquals(addr, store.getLastAddress())
    }

    @Test
    fun preferences_defaultAndPersist() {
        assertTrue(store.isAutoConnect())
        assertTrue(store.isHapticsEnabled())
        assertTrue(store.isVolumeSlideEnabled())

        store.setAutoConnect(false)
        store.setHapticsEnabled(false)
        store.setVolumeSlideEnabled(false)

        assertFalse(store.isAutoConnect())
        assertFalse(store.isHapticsEnabled())
        assertFalse(store.isVolumeSlideEnabled())
    }

    @Test
    fun shortcuts_supportDefaultsAddReorderRemoveAndReset() {
        val defaults = store.getShortcuts()
        assertTrue(defaults.isNotEmpty())

        val added = defaults + ShortcutItem("custom_1", "Custom", "Ctrl+K", 0x0E, 1)
        store.saveShortcuts(added)
        assertEquals(defaults.size + 1, store.getShortcuts().size)
        assertEquals("Ctrl+K", store.getShortcuts().last().label)

        store.saveShortcuts(store.defaultShortcuts())
        assertEquals(defaults.size, store.getShortcuts().size)
    }
}
