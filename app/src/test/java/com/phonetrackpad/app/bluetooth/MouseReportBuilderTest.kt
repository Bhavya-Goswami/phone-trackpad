package com.phonetrackpad.app.bluetooth

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class MouseReportBuilderTest {

    @Test
    fun buildsSignedRelativeReport() {
        assertArrayEquals(
            byteArrayOf(
                MouseReportBuilder.BTN_LEFT.toByte(),
                12,
                (-7).toByte(),
                3,
                (-2).toByte()
            ),
            MouseReportBuilder.build(
                buttons = MouseReportBuilder.BTN_LEFT,
                dx = 12,
                dy = -7,
                wheel = 3,
                pan = -2
            )
        )
    }

    @Test
    fun clampsEachAxisToHidRange() {
        assertArrayEquals(
            byteArrayOf(0, 127, (-127).toByte(), 127, (-127).toByte()),
            MouseReportBuilder.build(dx = 500, dy = -500, wheel = 500, pan = -500)
        )
    }

    @Test
    fun masksUnsupportedButtonBits() {
        assertArrayEquals(
            byteArrayOf(0x1F, 0, 0, 0, 0),
            MouseReportBuilder.empty(buttons = 0xFF)
        )
    }
}
