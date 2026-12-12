package com.example.phoneremote

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object HidCodec {

    val DESCRIPTOR: ByteArray = (
        // Report ID 1: Standard Boot/Report Keyboard (8 bytes input, 1 byte LED output)
        "05010906a1018501050719e029e71500250175019508810295017508810105081901290595057501910295017503910105071900296515002565950675088100c0" +
        // Report ID 2: 3-button Mouse + X/Y/Wheel (4 bytes input)
        "05010902a10185020901a1000509190129031500250195037501810295017505810105010930093109381581257f750895038106c0c0" +
        // Report ID 3: Consumer Control for Media & Brightness (2 bytes input)
        "050c0901a1018503150026ff0319002aff03751095018100c0"
    ).chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    fun buildKeyboardReport(keyCode: Int, modifiers: Int): ByteArray = byteArrayOf(
        modifiers.toByte(),
        0,
        keyCode.toByte(),
        0,
        0,
        0,
        0,
        0
    )

    fun buildMouseReport(buttons: Int, dx: Int, dy: Int, wheel: Int): ByteArray = byteArrayOf(
        buttons.toByte(),
        dx.coerceIn(-127, 127).toByte(),
        dy.coerceIn(-127, 127).toByte(),
        wheel.coerceIn(-127, 127).toByte()
    )

    fun buildMediaReport(usage: Int): ByteArray = byteArrayOf(
        (usage and 0xFF).toByte(),
        ((usage shr 8) and 0xFF).toByte()
    )

    fun emptyReportForId(id: Int): ByteArray? = when (id) {
        1 -> ByteArray(8)
        2 -> ByteArray(4)
        3 -> ByteArray(2)
        else -> null
    }

    fun charToHid(c: Char): Pair<Int, Int>? {
        if (c in 'a'..'z') return 4 + (c - 'a') to 0
        if (c in 'A'..'Z') return 4 + (c - 'A') to 2
        val plain = "1234567890\n\t -=[]\\;'`,./"
        val shifted = "!@#$%^&*()_+{}|:\"~<>?"
        val codes = (30..39) + listOf(40, 43, 44, 45, 46, 47, 48, 49, 51, 52, 53, 54, 55, 56)
        val shiftCodes = (30..39) + listOf(45, 46, 47, 48, 49, 51, 52, 53, 54, 55, 56)
        plain.indexOf(c).let { if (it >= 0) return codes[it] to 0 }
        shifted.indexOf(c).let { if (it >= 0) return shiftCodes[it] to 2 }
        return null
    }

    fun tickPoints(): List<Pair<Int, Int>> =
        (0..10).map { it * 3 to it * 3 } + (1..20).map { 30 + it * 3 to 30 - it * 4 }

    fun circlePoints(): List<Pair<Int, Int>> =
        (0..48).map { i ->
            val a = i * 2.0 * PI / 48.0
            (60 * cos(a)).roundToInt() to (40 * sin(a)).roundToInt()
        }

    inline fun safeRun(
        noinline onError: ((Throwable) -> Unit)? = null,
        block: () -> Unit
    ) {
        try {
            block()
        } catch (t: Throwable) {
            onError?.invoke(t)
        }
    }
}
