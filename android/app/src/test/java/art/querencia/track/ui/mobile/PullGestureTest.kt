package art.querencia.track.ui.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PullGestureTest {
    @Test fun shortOrWrongDirectionPullDoesNotActivate() {
        val pull = PullGesture(PullDirection.Down, 32f)
        assertEquals(0f, pull.move(-100f), 0f)
        assertFalse(pull.release())
        assertEquals(0.5f, pull.move(16f), 0f)
        assertFalse(pull.release())
    }

    @Test fun onlyOneReleaseActivatesAfterACompletePull() {
        val pull = PullGesture(PullDirection.Down, 32f)
        assertEquals(1f, pull.move(32f), 0f)
        assertTrue(pull.release())
        assertFalse(pull.release())
    }

    @Test fun reversingAfterCrossingThresholdPreventsActivation() {
        val pull = PullGesture(PullDirection.Down, 32f)
        assertEquals(1f, pull.move(39f), 0f)
        assertEquals(0.75f, pull.move(-15f), 0f)
        assertFalse(pull.release())
    }

    @Test fun cancelledDragCannotLeakIntoNextGesture() {
        val pull = PullGesture(PullDirection.Down, 32f)
        pull.move(84f)
        pull.cancel()
        pull.move(2f)
        assertFalse(pull.release())
    }

    @Test fun directionCanBeInvertedWithoutChangingFeedback() {
        val pull = PullGesture(PullDirection.Up, 32f)
        assertEquals(0.5f, pull.move(-16f), 0f)
        assertEquals(1f, pull.move(-16f), 0f)
        assertTrue(pull.release())
    }
}
