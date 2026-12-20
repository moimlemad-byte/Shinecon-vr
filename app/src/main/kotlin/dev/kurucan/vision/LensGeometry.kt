package dev.kurucan.vision

import kotlin.math.exp
import kotlin.math.min

/**
 * Cardboard lens model. Lengths in meters, angles as tangents.
 * The image is barrel-distorted to cancel the lenses' pincushion distortion.
 */
class LensGeometry(
    private val screenWidth: Float,
    private val screenHeight: Float,
    private val ipd: Float,
    private val screenToLens: Float,
    strength: Float,
) {
    private val k1 = 0.441f * strength
    private val k2 = 0.156f * strength

    /** Angle at which a point [r] from the center of the screen is seen through the lens. */
    fun distort(r: Float): Float {
        val r2 = r * r
        return r * (1f + k1 * r2 + k2 * r2 * r2)
    }

    val outer = min(MAX_OUTER, distort((screenWidth - ipd) / 2f / screenToLens))
    val inner = min(MAX_TAN, distort(ipd / 2f / screenToLens))
    val vertical = min(MAX_TAN, distort(screenHeight / 2f / screenToLens))

    /** Left eye: which texture coordinate is drawn at point (u,v) of the half screen. */
    fun leftEyeUv(u: Float, v: Float, out: FloatArray) {
        val x = (u * screenWidth / 2f - (screenWidth - ipd) / 2f) / screenToLens
        val y = (v * screenHeight - screenHeight / 2f) / screenToLens
        val r = kotlin.math.hypot(x, y)
        val f = if (r < 1e-6f) 1f else distort(r) / r
        val ax = x * f
        val sx = if (ax < 0) -outer * fill(-ax / outer) else inner * fill(ax / inner)
        val sy = y * f / vertical
        out[0] = (sx + outer) / (outer + inner)
        out[1] = (if (sy < 0) 1f - fill(-sy) else 1f + fill(sy)) / 2f
    }

    /** Keep corners outside the rendered area from going black: the last quarter compresses smoothly toward the edge. */
    private fun fill(t: Float) = if (t <= KNEE) t else KNEE + (1f - KNEE) * (1f - exp(-(t - KNEE) / (1f - KNEE)))

    companion object {
        const val MAX_TAN = 1.2f // ~50 degrees
        const val MAX_OUTER = 1.35f // ~53 degrees; simple headsets don't show more
        private const val KNEE = 0.8f
    }
}
