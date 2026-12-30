package com.phonetrackpad.app.bluetooth

/**
 * 1-byte consumer control bitfield matching HidDescriptors consumer collection.
 * bit0 Scan Next · bit1 Scan Prev · bit2 Stop · bit3 Play/Pause
 * bit4 Mute · bit5 Vol+ · bit6 Vol- · bit7 Power
 */
object ConsumerReportBuilder {
    const val NEXT = 0x01
    const val PREV = 0x02
    const val STOP = 0x04
    const val PLAY_PAUSE = 0x08
    const val MUTE = 0x10
    const val VOL_UP = 0x20
    const val VOL_DOWN = 0x40

    fun build(bits: Int): ByteArray = byteArrayOf((bits and 0xFF).toByte())
    fun release(): ByteArray = byteArrayOf(0)
}
