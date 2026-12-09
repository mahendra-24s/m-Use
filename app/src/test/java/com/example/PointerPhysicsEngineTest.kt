package com.example

import com.example.data.AccelerationCurve
import com.example.data.MouseSettings
import com.example.engine.PointerPhysicsEngine
import com.example.hid.HidMouseDescriptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PointerPhysicsEngineTest {

    @Test
    fun `sub-pixel residuals accumulate without losing slow precision movement`() {
        val engine = PointerPhysicsEngine()
        val settings = MouseSettings(
            sensitivityDpi = 1200,
            accelerationCurve = AccelerationCurve.LINEAR,
            jitterFilterEnabled = false
        )

        var totalX = 0
        repeat(10) {
            val (dx, _) = engine.processPointerMove(0.4f, 0f, 16f, settings, sniperActive = false)
            totalX += dx
        }
        assertEquals(4, totalX)
    }

    @Test
    fun `sniper mode scales pointer movement down for pinpoint accuracy`() {
        val normalEngine = PointerPhysicsEngine()
        val sniperEngine = PointerPhysicsEngine()
        val settings = MouseSettings(
            sensitivityDpi = 1200,
            accelerationCurve = AccelerationCurve.LINEAR,
            jitterFilterEnabled = false
        )

        val (normalX, _) = normalEngine.processPointerMove(20f, 0f, 16f, settings, sniperActive = false)
        val (sniperX, _) = sniperEngine.processPointerMove(20f, 0f, 16f, settings, sniperActive = true)

        assertEquals(20, normalX)
        assertEquals(7, sniperX)
    }

    @Test
    fun `precision curve damps slow speeds and accelerates fast sweeps`() {
        val slowGain = PointerPhysicsEngine.evaluateCurveGain(0.05f, AccelerationCurve.PRECISION_S)
        val fastGain = PointerPhysicsEngine.evaluateCurveGain(2.8f, AccelerationCurve.PRECISION_S)
        assertTrue(slowGain < 0.8f)
        assertTrue(fastGain > 2.0f)
    }

    @Test
    fun `hid report encodes buttons and clamps deltas safely to signed byte range`() {
        val report = HidMouseDescriptor.encodeReport(
            buttonMask = HidMouseDescriptor.BUTTON_LEFT or HidMouseDescriptor.BUTTON_FORWARD,
            dx = 300,
            dy = -250,
            vScroll = 5,
            hScroll = -3
        )
        assertEquals(5, report.size)
        assertEquals(0x11.toByte(), report[0])
        assertEquals(127.toByte(), report[1])
        assertEquals((-127).toByte(), report[2])
        assertEquals(5.toByte(), report[3])
        assertEquals((-3).toByte(), report[4])
    }
}
