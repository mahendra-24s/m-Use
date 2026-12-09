package com.example.hid

/**
 * Standard USB/Bluetooth HID Report Descriptor for a 5-button precision mouse
 * supporting relative X/Y tracking, vertical wheel, and horizontal AC Pan scrolling.
 *
 * Report ID 1 payload (5 bytes):
 * - Byte 0: Buttons bitmask (bit 0 = Left, 1 = Right, 2 = Middle, 3 = Back, 4 = Forward)
 * - Byte 1: Relative X delta (-127..127)
 * - Byte 2: Relative Y delta (-127..127)
 * - Byte 3: Vertical Wheel delta (-127..127)
 * - Byte 4: Horizontal AC Pan delta (-127..127)
 */
object HidMouseDescriptor {

    const val REPORT_ID_MOUSE: Int = 1

    const val BUTTON_LEFT: Int = 1 shl 0
    const val BUTTON_RIGHT: Int = 1 shl 1
    const val BUTTON_MIDDLE: Int = 1 shl 2
    const val BUTTON_BACK: Int = 1 shl 3
    const val BUTTON_FORWARD: Int = 1 shl 4

    val DESCRIPTOR: ByteArray = byteArrayOf(
        0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
        0x09.toByte(), 0x02.toByte(),       // Usage (Mouse)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x85.toByte(), REPORT_ID_MOUSE.toByte(), // Report ID (1)
        0x09.toByte(), 0x01.toByte(),       //   Usage (Pointer)
        0xA1.toByte(), 0x00.toByte(),       //   Collection (Physical)

        // 5 Mouse Buttons (Left, Right, Middle, Back, Forward)
        0x05.toByte(), 0x09.toByte(),       //     Usage Page (Button)
        0x19.toByte(), 0x01.toByte(),       //     Usage Minimum (Button 1)
        0x29.toByte(), 0x05.toByte(),       //     Usage Maximum (Button 5)
        0x15.toByte(), 0x00.toByte(),       //     Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),       //     Logical Maximum (1)
        0x95.toByte(), 0x05.toByte(),       //     Report Count (5)
        0x75.toByte(), 0x01.toByte(),       //     Report Size (1)
        0x81.toByte(), 0x02.toByte(),       //     Input (Data, Var, Abs)

        // 3 Padding bits to complete byte 0
        0x95.toByte(), 0x01.toByte(),       //     Report Count (1)
        0x75.toByte(), 0x03.toByte(),       //     Report Size (3)
        0x81.toByte(), 0x01.toByte(),       //     Input (Const, Array, Abs)

        // Relative X, Y, Vertical Wheel
        0x05.toByte(), 0x01.toByte(),       //     Usage Page (Generic Desktop)
        0x09.toByte(), 0x30.toByte(),       //     Usage (X)
        0x09.toByte(), 0x31.toByte(),       //     Usage (Y)
        0x09.toByte(), 0x38.toByte(),       //     Usage (Wheel)
        0x15.toByte(), 0x81.toByte(),       //     Logical Minimum (-127)
        0x25.toByte(), 0x7F.toByte(),       //     Logical Maximum (127)
        0x75.toByte(), 0x08.toByte(),       //     Report Size (8)
        0x95.toByte(), 0x03.toByte(),       //     Report Count (3)
        0x81.toByte(), 0x06.toByte(),       //     Input (Data, Var, Rel)

        // Horizontal Scroll (Consumer Page -> AC Pan)
        0x05.toByte(), 0x0C.toByte(),       //     Usage Page (Consumer)
        0x0A.toByte(), 0x38.toByte(), 0x02.toByte(), // Usage (AC Pan)
        0x15.toByte(), 0x81.toByte(),       //     Logical Minimum (-127)
        0x25.toByte(), 0x7F.toByte(),       //     Logical Maximum (127)
        0x75.toByte(), 0x08.toByte(),       //     Report Size (8)
        0x95.toByte(), 0x01.toByte(),       //     Report Count (1)
        0x81.toByte(), 0x06.toByte(),       //     Input (Data, Var, Rel)

        0xC0.toByte(),                      //   End Collection (Physical)
        0xC0.toByte()                       // End Collection (Application)
    )

    fun encodeReport(
        buttonMask: Int,
        dx: Int,
        dy: Int,
        vScroll: Int,
        hScroll: Int,
        buffer: ByteArray = ByteArray(5)
    ): ByteArray {
        buffer[0] = (buttonMask and 0x1F).toByte()
        buffer[1] = dx.coerceIn(-127, 127).toByte()
        buffer[2] = dy.coerceIn(-127, 127).toByte()
        buffer[3] = vScroll.coerceIn(-127, 127).toByte()
        buffer[4] = hScroll.coerceIn(-127, 127).toByte()
        return buffer
    }
}
