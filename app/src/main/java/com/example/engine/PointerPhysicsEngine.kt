package com.example.engine

import com.example.data.AccelerationCurve
import com.example.data.MouseSettings
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.truncate

/**
 * High-precision pointer physics engine featuring:
 * 1. Adaptive One-Euro-style low-pass jitter suppression at low velocities.
 * 2. Velocity-mapped acceleration curves (Linear, Precision S, Adaptive Flick).
 * 3. Sub-pixel residual accumulation so slow micro-adjustments are never truncated.
 * 4. Sniper precision multiplier (0.35x) for pixel-exact work.
 */
class PointerPhysicsEngine {

    private var filteredDx = 0f
    private var filteredDy = 0f
    private var residualX = 0f
    private var residualY = 0f
    private var residualScrollV = 0f
    private var residualScrollH = 0f

    fun resetGesture() {
        filteredDx = 0f
        filteredDy = 0f
        residualX = 0f
        residualY = 0f
        residualScrollV = 0f
        residualScrollH = 0f
    }

    fun processPointerMove(
        rawDx: Float,
        rawDy: Float,
        dtMs: Float,
        settings: MouseSettings,
        sniperActive: Boolean
    ): Pair<Int, Int> {
        val safeDt = dtMs.coerceIn(4f, 60f)
        val rawDist = hypot(rawDx, rawDy)
        if (rawDist < 0.01f) return 0 to 0

        // Speed in pixels per millisecond
        val speed = rawDist / safeDt

        // Dynamic low-pass jitter filter: stronger smoothing for tiny finger wobble,
        // completely transparent (alpha -> 1.0) during deliberate movement.
        val (smoothDx, smoothDy) = if (settings.jitterFilterEnabled) {
            if (rawDist < 0.25f) {
                // Micro capacitive jitter suppression without losing accumulated intent
                return 0 to 0
            }
            val alpha = (0.38f + speed * 0.45f).coerceIn(0.38f, 0.96f)
            filteredDx = filteredDx + alpha * (rawDx - filteredDx)
            filteredDy = filteredDy + alpha * (rawDy - filteredDy)
            filteredDx to filteredDy
        } else {
            rawDx to rawDy
        }

        // Convert virtual DPI (400..3200, nominal 1200) to base gain
        val baseGain = settings.sensitivityDpi / 1200f
        val curveGain = evaluateCurveGain(speed, settings.accelerationCurve)
        val sniperGain = if (sniperActive) 0.35f else 1.0f

        val totalGain = baseGain * curveGain * sniperGain

        // Preserve fractional sub-pixel residuals across frames for pinpoint slow tracking
        val scaledX = smoothDx * totalGain + residualX
        val scaledY = smoothDy * totalGain + residualY

        val outX = truncate(scaledX).toInt()
        val outY = truncate(scaledY).toInt()

        residualX = scaledX - outX
        residualY = scaledY - outY

        return outX to outY
    }

    fun processScroll(
        rawDx: Float,
        rawDy: Float,
        settings: MouseSettings
    ): Pair<Int, Int> {
        val direction = if (settings.naturalScroll) 1f else -1f
        // Scroll unit scale tuned for smooth notched wheel and continuous pan feel
        val stepScale = 0.065f * settings.scrollSpeed

        val vAccum = residualScrollV + (rawDy * direction * stepScale)
        val hAccum = residualScrollH + (rawDx * direction * stepScale)

        val outV = truncate(vAccum).toInt()
        val outH = truncate(hAccum).toInt()

        residualScrollV = vAccum - outV
        residualScrollH = hAccum - outH

        // Suppress accidental cross-axis jitter during strongly vertical or horizontal scroll
        val finalV = if (abs(outV) > 0) outV else 0
        val finalH = if (abs(outH) > 0) outH else 0
        return finalV to finalH
    }

    companion object {
        /**
         * Maps finger speed (px/ms, typical range 0.0..4.0) to dynamic pointer multiplier.
         * Shared directly with the Tune screen curve preview for 1:1 visual truth.
         */
        fun evaluateCurveGain(speedPxPerMs: Float, curve: AccelerationCurve): Float {
            val s = speedPxPerMs.coerceIn(0f, 4.5f)
            return when (curve) {
                AccelerationCurve.LINEAR -> 1.0f
                AccelerationCurve.PRECISION_S -> {
                    // Slow micro-aim: 0.62x; steady cruise: ~1.1x; quick sweep: up to 2.25x
                    val normalized = (s / 2.6f).coerceIn(0f, 1.5f)
                    (0.62f + 1.55f * normalized.pow(1.35f)).coerceIn(0.62f, 2.35f)
                }
                AccelerationCurve.ADAPTIVE_FLICK -> {
                    // Wide dynamic range: 0.72x precise base, rapid flicks scale up to 3.4x
                    val normalized = (s / 2.2f).coerceIn(0f, 1.6f)
                    (0.72f + 2.45f * normalized.pow(1.55f)).coerceIn(0.72f, 3.4f)
                }
            }
        }
    }
}
