package art.querencia.track.ui.mobile

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortcutPositionTest {
    private val position = ShortcutPosition(margin = 8)
    private val window = IntSize(360, 640)
    private val menu = IntSize(240, 220)

    @Test fun popupOpensAboveTheIconAndUsesItsCenterAsThePivot() {
        val anchor = IntRect(140, 480, 188, 528)
        assertEquals(IntOffset(44, 252), position.calculatePosition(anchor, window, LayoutDirection.Ltr, menu))
        assertEquals(0.5f, position.origin.pivotFractionX, 0f)
        assertEquals(1f, position.origin.pivotFractionY, 0f)
    }

    @Test fun popupUsesTheRoomBelowATopRowAndClampsToTheSide() {
        val anchor = IntRect(12, 50, 60, 98)
        assertEquals(IntOffset(8, 106), position.calculatePosition(anchor, window, LayoutDirection.Rtl, menu))
        assertEquals(0f, position.origin.pivotFractionY, 0f)
    }
}
