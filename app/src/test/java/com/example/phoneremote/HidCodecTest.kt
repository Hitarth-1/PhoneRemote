package com.example.phoneremote

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HidCodecTest {

    @Test
    fun keyboardReport_encodesModifiersAndKeycode() {
        val report = HidCodec.buildKeyboardReport(keyCode = 0x06, modifiers = 1)
        assertEquals(8, report.size)
        assertArrayEquals(byteArrayOf(1, 0, 0x06, 0, 0, 0, 0, 0), report)
    }

    @Test
    fun mouseReport_clampsDeltasAndWheel() {
        val report = HidCodec.buildMouseReport(buttons = 1, dx = 500, dy = -400, wheel = 200)
        assertEquals(4, report.size)
        assertArrayEquals(byteArrayOf(1, 127, -127, 127), report)
    }

    @Test
    fun mediaReport_splits16BitUsageIntoLittleEndian() {
        val report = HidCodec.buildMediaReport(0x02EA)
        assertArrayEquals(byteArrayOf(0xEA.toByte(), 0x02), report)
    }

    @Test
    fun getReportResponse_returnsCorrectLengthsAndNullForInvalidId() {
        assertEquals(8, HidCodec.emptyReportForId(1)?.size)
        assertEquals(4, HidCodec.emptyReportForId(2)?.size)
        assertEquals(2, HidCodec.emptyReportForId(3)?.size)
        assertNull(HidCodec.emptyReportForId(9))
    }

    @Test
    fun charToHid_mapsLettersNumbersSymbolsAndIgnoresEmoji() {
        assertEquals(4 to 0, HidCodec.charToHid('a'))
        assertEquals(4 to 2, HidCodec.charToHid('A'))
        assertEquals(30 to 0, HidCodec.charToHid('1'))
        assertEquals(30 to 2, HidCodec.charToHid('!'))
        assertEquals(40 to 0, HidCodec.charToHid('\n'))
        assertEquals(44 to 0, HidCodec.charToHid(' '))
        assertNull(HidCodec.charToHid('é'))
    }

    @Test
    fun shapeGenerators_produceNonEmptyPaths() {
        val tick = HidCodec.tickPoints()
        val circle = HidCodec.circlePoints()
        assertTrue(tick.size > 10)
        assertTrue(circle.size > 20)
    }

    @Test
    fun safeRun_catchesRuntimeAndSecurityExceptionsWithoutCrashing() {
        var ranFallback = false
        HidCodec.safeRun(onError = { ranFallback = true }) {
            throw IllegalStateException("Binder died")
        }
        assertTrue(ranFallback)
    }
}
