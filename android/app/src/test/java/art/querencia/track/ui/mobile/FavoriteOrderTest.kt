package art.querencia.track.ui.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteOrderTest {
    private val slots = listOf(FavoriteSlot("a", 50), FavoriteSlot("b", 80), FavoriteSlot("c", 50))

    @Test fun draggingPastUnevenRowsMovesNeighborsAndDropsOnce() {
        val drag = FavoriteDrag(slots, "a")
        assertEquals(listOf("a", "b", "c"), drag.moveBy(39f).order)
        val middle = drag.moveBy(2f)
        assertEquals(listOf("b", "a", "c"), middle.order)
        assertEquals(-50f, drag.neighborOffsetPx("b", middle.order), 0f)
        val bottom = drag.moveBy(160f)
        assertEquals(listOf("b", "c", "a"), bottom.order)
        assertEquals(130f, bottom.draggedOffsetPx, 0f)
        assertEquals(bottom.order, drag.drop())
        assertNull(drag.drop())
    }

    @Test fun reversingBackOrCancellingProducesNoCommit() {
        val reversed = FavoriteDrag(slots, "c")
        assertEquals(listOf("c", "a", "b"), reversed.moveBy(-130f).order)
        assertEquals(listOf("a", "b", "c"), reversed.moveBy(130f).order)
        assertNull(reversed.drop())

        val cancelled = FavoriteDrag(slots, "c")
        cancelled.moveBy(-130f)
        cancelled.cancel()
        assertNull(cancelled.drop())
    }

    @Test fun movingViaAnActionUsesTheSameVisibleOrderAndPreservesOtherPins() {
        val visible = listOf("a", "b", "c")
        val pins = listOf("a", "hidden", "b", "uninstalled", "c")
        val moved = moveFavorite(visible, "b", -1)!!
        assertEquals(listOf("b", "a", "c"), moved)
        assertEquals(listOf("b", "hidden", "a", "uninstalled", "c"), reorderFavoritePins(pins, visible, moved))
        assertNull(moveFavorite(visible, "a", -1))
        assertNull(moveFavorite(visible, "c", 1))
    }

    @Test fun changedOrInvalidPinsCannotBeOverwrittenByAnOldDrop() {
        val previous = listOf("a", "b", "c")
        assertNull(reorderFavoritePins(listOf("b", "a", "c"), previous, listOf("b", "c", "a")))
        assertNull(reorderFavoritePins(previous, previous, listOf("a", "b", "b")))
        assertNull(reorderFavoritePins(previous, previous, previous))
    }
}
