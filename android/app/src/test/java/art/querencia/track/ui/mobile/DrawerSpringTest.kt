package art.querencia.track.ui.mobile

import kotlin.math.exp
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerSpringTest {
    @Test fun preservesVelocityTowardDistantAnchors() {
        assertEquals(2f, drawerSettleVelocity(0.25f, 1f, 2f), 0.001f)
        assertEquals(-2f, drawerSettleVelocity(0.75f, 0f, -2f), 0.001f)
    }

    @Test fun doesNotSpringTheWrongWayOnCancelOrReversal() {
        assertEquals(0f, drawerSettleVelocity(0.25f, 0f, 1f), 0f)
        assertEquals(0f, drawerSettleVelocity(0.75f, 1f, -1f), 0f)
        assertEquals(0f, drawerSettleVelocity(1f, 1f, 4f), 0f)
        assertEquals(0f, drawerSettleVelocity(0.5f, 1f, Float.NaN), 0f)
        assertEquals(0f, drawerSettleVelocity(Float.NaN, 1f, 2f), 0f)
    }

    @Test fun aggressiveFlingMonotonicallyApproachesAnchorWithoutOvershoot() {
        val frequency = sqrt(DRAWER_SPRING_STIFFNESS)
        val distance = 0.01f
        val toward = -drawerSettleVelocity(distance, 0f, -4f)
        assertEquals(distance * frequency, toward, 0.001f)
        var previous = distance
        for (frame in 0..60) {
            val t = frame / 120f
            val remaining = (distance + (frequency * distance - toward) * t) * exp(-frequency * t)
            assertTrue(remaining >= 0f && remaining <= previous + 0.000001f)
            previous = remaining
        }
    }
}
