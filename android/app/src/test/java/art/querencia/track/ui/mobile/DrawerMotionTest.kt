package art.querencia.track.ui.mobile

import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerMotionTest {
    private val geometry = DrawerGeometry(800f, 24f, 1f)
    private val reducedMotionContext = object : MotionDurationScale {
        override val scaleFactor = 0f
    }
    private val drawer = DrawerMotion(CoroutineScope(reducedMotionContext))

    @Test fun openAndCloseActionsSnapWithAnimationsDisabled() {
        drawer.settleAt(DrawerAnchor.Open)
        assertTrue(drawer.visible)
        assertEquals(1f, drawer.progress, 0f)

        drawer.settleAt(DrawerAnchor.Closed)
        assertFalse(drawer.visible)
        assertEquals(0f, drawer.progress, 0f)
    }

    @Test fun cancelRestoresTheOpenDrawerEvenBeyondTheCloseThreshold() {
        drawer.settleAt(DrawerAnchor.Open)
        val gesture = drawer.beginDrag(DrawerAnchor.Open, geometry)
        drawer.dragBy(gesture, 400f)
        assertTrue(drawer.progress < 0.6f)
        drawer.cancel(gesture)

        assertEquals(DrawerAnchor.Open, drawer.target)
        assertEquals(1f, drawer.progress, 0f)
        assertFalse(drawer.dragBy(gesture, 100f))
    }

    @Test fun backOrHomeInvalidatesAnOpeningDrag() {
        val gesture = drawer.beginDrag(DrawerAnchor.Closed, geometry)
        drawer.dragBy(gesture, -400f)
        assertTrue(drawer.visible)
        drawer.settleAt(DrawerAnchor.Closed)
        drawer.release(gesture, -1000f)

        assertFalse(drawer.visible)
        assertEquals(DrawerAnchor.Closed, drawer.target)
        assertEquals(0f, drawer.progress, 0f)
    }
}
