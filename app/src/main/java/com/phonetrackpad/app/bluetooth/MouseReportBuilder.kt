package com.phonetrackpad.app.bluetooth

/**
 * Builds relative mouse HID reports (without report ID — supplied by sendReport).
 * Layout: buttons | dx | dy | wheel | pan
 */
object MouseReportBuilder {

    const val BTN_LEFT = 0x01
    const val BTN_RIGHT = 0x02
    const val BTN_MIDDLE = 0x04

    fun build(
        buttons: Int = 0,
        dx: Int = 0,
        dy: Int = 0,
        wheel: Int = 0,
        pan: Int = 0
    ): ByteArray = byteArrayOf(
        (buttons and 0x1F).toByte(),
        clamp(dx).toByte(),
        clamp(dy).toByte(),
        clamp(wheel).toByte(),
        clamp(pan).toByte()
    )

    fun empty(buttons: Int = 0): ByteArray = build(buttons = buttons)

    private fun clamp(v: Int): Int = v.coerceIn(-127, 127)
}
