package art.querencia.track.ui.mobile

import kotlin.math.abs
import kotlin.math.sqrt

internal const val DRAWER_SPRING_STIFFNESS = 600f

/**
 * Preserve release momentum toward the selected stop without crossing it. For a
 * critically damped spring x(t) = (d + (ωd - v)t)e^(-ωt); v ≤ ωd keeps x ≥ 0.
 * A retreat toward the previous stop has no initial velocity into the wrong side.
 */
internal fun drawerSettleVelocity(progress: Float, target: Float, releaseVelocity: Float): Float {
    val distance = target - progress
    if (!distance.isFinite() || !releaseVelocity.isFinite() || distance * releaseVelocity <= 0f) return 0f
    val maximum = sqrt(DRAWER_SPRING_STIFFNESS) * abs(distance)
    return releaseVelocity.coerceIn(-maximum, maximum)
}
