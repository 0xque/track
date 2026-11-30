package art.querencia.track.ui.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerGeometryTest {
    private val geometry = DrawerGeometry(closedTopPx = 800f, safeTopPx = 24f, density = 1f)

    @Test fun anchorsUseTheViewportAndScaleWithDensity() {
        val dense = DrawerGeometry(closedTopPx = 1600f, safeTopPx = 48f, density = 2f)
        assertEquals(80f, geometry.sheetTopPx(1f), 0f)
        assertEquals(800f, geometry.sheetTopPx(0f), 0f)
        assertEquals(2f * geometry.sheetTopPx(0.5f), dense.sheetTopPx(0.5f), 0f)
        assertEquals(2f * geometry.flingThresholdPx, dense.flingThresholdPx, 0f)
    }

    @Test fun anchorRespectsTheCutoutAndLeavesRoomInAShortWindow() {
        val cutout = DrawerGeometry(closedTopPx = 600f, safeTopPx = 100f, density = 1f)
        assertEquals(100f, cutout.openTopPx, 0f)
        val shortWindow = DrawerGeometry(closedTopPx = 300f, safeTopPx = 20f, density = 1f)
        assertEquals(42f, shortWindow.openTopPx, 0.001f)
        assertEquals(0f, DrawerGeometry(0f, 24f, 1f).travelPx, 0f)
    }

    @Test fun sheetMovesOnePixelPerFingerPixelDuringADrag() {
        val drag = DrawerDrag(DrawerAnchor.Closed, 0f, geometry)
        drag.move(-180f)
        assertEquals(0.25f, drag.progress, 0f)
        assertEquals(620f, geometry.sheetTopPx(drag.progress), 0f)
        drag.move(72f)
        assertEquals(692f, geometry.sheetTopPx(drag.progress), 0.001f)
    }

    @Test fun draggingPastAnAnchorStillReversesImmediately() {
        val drag = DrawerDrag(DrawerAnchor.Closed, 0f, geometry)
        drag.move(-900f)
        assertEquals(1f, drag.progress, 0f)
        drag.move(72f)
        assertEquals(0.9f, drag.progress, 0.001f)
    }

    @Test fun shortAndReversedSlowPullsReturnToTheirOrigin() {
        val opening = DrawerDrag(DrawerAnchor.Closed, 0f, geometry)
        opening.move(-180f)
        assertEquals(DrawerAnchor.Closed, opening.release(0f))
        opening.move(-180f)
        assertEquals(DrawerAnchor.Open, opening.release(0f))
        opening.move(100f)
        assertEquals(DrawerAnchor.Closed, opening.release(0f))

        val closing = DrawerDrag(DrawerAnchor.Open, 1f, geometry)
        closing.move(360f)
        assertEquals(DrawerAnchor.Closed, closing.release(0f))
        closing.move(-100f)
        assertEquals(DrawerAnchor.Open, closing.release(0f))
    }

    @Test fun aFastFlickCanSettleEitherWayWithoutCrossingTheDistanceThreshold() {
        val opening = DrawerDrag(DrawerAnchor.Closed, 0f, geometry)
        opening.move(-40f)
        assertEquals(DrawerAnchor.Closed, opening.release(-719f))
        assertEquals(DrawerAnchor.Open, opening.release(-721f))

        val closing = DrawerDrag(DrawerAnchor.Open, 1f, geometry)
        closing.move(40f)
        assertEquals(DrawerAnchor.Open, closing.release(719f))
        assertEquals(DrawerAnchor.Closed, closing.release(721f))
    }

    @Test fun onlyTheInitialVerticalDragInTheCorrectDirectionClaimsTheHandle() {
        assertTrue(startsDrawerDrag(DrawerAnchor.Closed, dx = 3f, dy = -18f))
        assertTrue(startsDrawerDrag(DrawerAnchor.Open, dx = 3f, dy = 18f))
        assertFalse(startsDrawerDrag(DrawerAnchor.Closed, dx = 3f, dy = 18f))
        assertFalse(startsDrawerDrag(DrawerAnchor.Open, dx = 24f, dy = 18f))
    }
}
