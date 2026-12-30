package com.phonetrackpad.app.bluetooth

/**
 * Boot keyboard report (without report ID): modifiers | reserved | key1..key6
 */
object KeyboardReportBuilder {

    const val MOD_LCTRL = 0x01
    const val MOD_LSHIFT = 0x02
    const val MOD_LALT = 0x04
    const val MOD_LGUI = 0x08
    const val MOD_RCTRL = 0x10
    const val MOD_RSHIFT = 0x20
    const val MOD_RALT = 0x40
    const val MOD_RGUI = 0x80

    fun build(modifiers: Int = 0, vararg keys: Int): ByteArray {
        val report = ByteArray(8)
        report[0] = (modifiers and 0xFF).toByte()
        report[1] = 0
        keys.take(6).forEachIndexed { i, k -> report[i + 2] = (k and 0xFF).toByte() }
        return report
    }

    fun release(): ByteArray = ByteArray(8)
}

/** Subset of HID usage IDs for common keys */
object HidKeyCodes {
    const val A = 0x04
    const val H = 0x0B
    const val M = 0x10
    const val MINUS = 0x2D
    const val EQUAL = 0x2E
    const val LEFT_BRACKET = 0x2F
    const val RIGHT_BRACKET = 0x30
    const val ENTER = 0x28
    const val ESC = 0x29
    const val BACKSPACE = 0x2A
    const val TAB = 0x2B
    const val SPACE = 0x2C
    const val RIGHT = 0x4F
    const val LEFT = 0x50
    const val DOWN = 0x51
    const val UP = 0x52
}
