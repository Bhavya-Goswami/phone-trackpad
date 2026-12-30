package com.phonetrackpad.app.bluetooth

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class KeyboardReportBuilderTest {

    @Test
    fun buildsBootKeyboardReportAndPadsKeys() {
        assertArrayEquals(
            byteArrayOf(
                KeyboardReportBuilder.MOD_LCTRL.toByte(),
                0,
                HidKeyCodes.A.toByte(),
                HidKeyCodes.ENTER.toByte(),
                0, 0, 0, 0
            ),
            KeyboardReportBuilder.build(
                KeyboardReportBuilder.MOD_LCTRL,
                HidKeyCodes.A,
                HidKeyCodes.ENTER
            )
        )
    }

    @Test
    fun limitsBootReportToSixKeys() {
        val report = KeyboardReportBuilder.build(0, *IntArray(8) { HidKeyCodes.A })
        assertArrayEquals(ByteArray(8) { index -> if (index > 1) HidKeyCodes.A.toByte() else 0 }, report)
    }
}
