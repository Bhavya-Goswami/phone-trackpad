package com.phonetrackpad.app.bluetooth

/**
 * Composite HID report descriptor:
 * Report ID 1 — Mouse (buttons + rel X/Y + wheel + h-scroll)
 * Report ID 2 — Keyboard (boot-style modifiers + 6 keys)
 * Report ID 3 — Consumer Control (media / volume)
 */
object HidDescriptors {

    const val ID_MOUSE: Byte = 0x01
    const val ID_KEYBOARD: Byte = 0x02
    const val ID_CONSUMER: Byte = 0x03

    /** Mouse report: [id][buttons][x][y][wheel][pan] — 6 bytes total with report id */
    const val MOUSE_REPORT_LENGTH = 5 // without report id (Android sendReport adds id separately)

    val COMPOSITE: ByteArray = byteArrayOf(
        // ===== Mouse =====
        0x05, 0x01,             // Usage Page (Generic Desktop)
        0x09, 0x02,             // Usage (Mouse)
        0xA1.toByte(), 0x01,   // Collection (Application)
        0x09, 0x01,             //   Usage (Pointer)
        0xA1.toByte(), 0x00,   //   Collection (Physical)
        0x85.toByte(), ID_MOUSE, //   Report ID (1)
        0x05, 0x09,             //     Usage Page (Button)
        0x19, 0x01,             //     Usage Minimum (1)
        0x29, 0x05,             //     Usage Maximum (5)
        0x15, 0x00,             //     Logical Minimum (0)
        0x25, 0x01,             //     Logical Maximum (1)
        0x95.toByte(), 0x05,   //     Report Count (5)
        0x75, 0x01,             //     Report Size (1)
        0x81.toByte(), 0x02,   //     Input (Data,Var,Abs)
        0x95.toByte(), 0x01,   //     Report Count (1)
        0x75, 0x03,             //     Report Size (3)
        0x81.toByte(), 0x03,   //     Input (Const,Var,Abs) padding
        0x05, 0x01,             //     Usage Page (Generic Desktop)
        0x09, 0x30,             //     Usage (X)
        0x09, 0x31,             //     Usage (Y)
        0x09, 0x38,             //     Usage (Wheel)
        0x15, 0x81.toByte(),   //     Logical Minimum (-127)
        0x25, 0x7F,             //     Logical Maximum (127)
        0x75, 0x08,             //     Report Size (8)
        0x95.toByte(), 0x03,   //     Report Count (3)
        0x81.toByte(), 0x06,   //     Input (Data,Var,Rel)
        0x05, 0x0C,             //     Usage Page (Consumer)
        0x0A, 0x38, 0x02,       //     Usage (AC Pan)
        0x15, 0x81.toByte(),   //     Logical Minimum (-127)
        0x25, 0x7F,             //     Logical Maximum (127)
        0x75, 0x08,             //     Report Size (8)
        0x95.toByte(), 0x01,   //     Report Count (1)
        0x81.toByte(), 0x06,   //     Input (Data,Var,Rel)
        0xC0.toByte(),          //   End Collection
        0xC0.toByte(),          // End Collection

        // ===== Keyboard =====
        0x05, 0x01,             // Usage Page (Generic Desktop)
        0x09, 0x06,             // Usage (Keyboard)
        0xA1.toByte(), 0x01,   // Collection (Application)
        0x85.toByte(), ID_KEYBOARD, // Report ID (2)
        0x05, 0x07,             //   Usage Page (Key Codes)
        0x19, 0xE0.toByte(),   //   Usage Minimum (Left Control)
        0x29, 0xE7.toByte(),   //   Usage Maximum (Right GUI)
        0x15, 0x00,             //   Logical Minimum (0)
        0x25, 0x01,             //   Logical Maximum (1)
        0x75, 0x01,             //   Report Size (1)
        0x95.toByte(), 0x08,   //   Report Count (8)
        0x81.toByte(), 0x02,   //   Input (Data,Var,Abs) modifiers
        0x95.toByte(), 0x01,   //   Report Count (1)
        0x75, 0x08,             //   Report Size (8)
        0x81.toByte(), 0x01,   //   Input (Const) reserved
        0x95.toByte(), 0x06,   //   Report Count (6)
        0x75, 0x08,             //   Report Size (8)
        0x15, 0x00,             //   Logical Minimum (0)
        0x25, 0x65,             //   Logical Maximum (101)
        0x05, 0x07,             //   Usage Page (Key Codes)
        0x19, 0x00,             //   Usage Minimum (0)
        0x29, 0x65,             //   Usage Maximum (101)
        0x81.toByte(), 0x00,   //   Input (Data,Array)
        0xC0.toByte(),          // End Collection

        // ===== Consumer Control =====
        0x05, 0x0C,             // Usage Page (Consumer)
        0x09, 0x01,             // Usage (Consumer Control)
        0xA1.toByte(), 0x01,   // Collection (Application)
        0x85.toByte(), ID_CONSUMER, // Report ID (3)
        0x15, 0x00,             //   Logical Minimum (0)
        0x25, 0x01,             //   Logical Maximum (1)
        0x75, 0x01,             //   Report Size (1)
        0x95.toByte(), 0x08,   //   Report Count (8)
        0x09, 0xB5.toByte(),   //   Usage (Scan Next Track)
        0x09, 0xB6.toByte(),   //   Usage (Scan Previous)
        0x09, 0xB7.toByte(),   //   Usage (Stop)
        0x09, 0xCD.toByte(),   //   Usage (Play/Pause)
        0x09, 0xE2.toByte(),   //   Usage (Mute)
        0x09, 0xE9.toByte(),   //   Usage (Volume Up)
        0x09, 0xEA.toByte(),   //   Usage (Volume Down)
        0x09, 0x30,             //   Usage (Power) placeholder bit
        0x81.toByte(), 0x02,   //   Input (Data,Var,Abs)
        0xC0.toByte()           // End Collection
    )
}
