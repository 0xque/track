package art.querencia.track.ui.mobile

internal data class FavoriteSlot(val packageName: String, val heightPx: Int)

internal data class FavoritePreview(val order: List<String>, val draggedOffsetPx: Float)

internal class FavoriteDrag(slots: List<FavoriteSlot>, val packageName: String) {
    val original = slots.map { it.packageName }
    private val heights = slots.associate { it.packageName to it.heightPx }
    private val startTop = topOf(original, packageName)
    private val endTop = heights.values.sum() - heights.getValue(packageName)
    private val neighbors = original - packageName
    private var finished = false
    private var preview = FavoritePreview(original, 0f)

    fun moveBy(deltaPx: Float): FavoritePreview {
        if (finished) return preview
        val top = (startTop + preview.draggedOffsetPx + deltaPx).coerceIn(0f, endTop.toFloat())
        // The moving row takes the slot after the midpoints it has crossed in the packed list.
        var packedTop = 0
        var index = 0
        for (neighbor in neighbors) {
            val height = heights.getValue(neighbor)
            if (top < packedTop + height / 2f) break
            packedTop += height
            index++
        }
        val order = neighbors.toMutableList().apply { add(index, packageName) }
        preview = FavoritePreview(order, top - startTop)
        return preview
    }

    fun neighborOffsetPx(neighbor: String, order: List<String>): Float =
        (topOf(order, neighbor) - topOf(original, neighbor)).toFloat()

    fun drop(): List<String>? {
        if (finished) return null
        finished = true
        return preview.order.takeUnless { it == original }
    }

    fun cancel() {
        finished = true
    }

    private fun topOf(order: List<String>, packageName: String): Int =
        order.takeWhile { it != packageName }.sumOf { heights.getValue(it) }
}

internal fun moveFavorite(order: List<String>, packageName: String, step: Int): List<String>? {
    val index = order.indexOf(packageName)
    val destination = index + step
    if (index < 0 || destination !in order.indices || destination == index) return null
    return order.toMutableList().apply { add(destination, removeAt(index)) }
}

/** Replace visible pins in place and preserve slots for hidden or temporarily missing packages. */
internal fun reorderFavoritePins(
    pins: List<String>,
    original: List<String>,
    reordered: List<String>,
): List<String>? {
    val moving = original.toSet()
    if (original == reordered || original.size != moving.size ||
        reordered.size != original.size || reordered.toSet() != moving ||
        pins.filter { it in moving } != original
    ) return null

    val replacements = reordered.iterator()
    return pins.map { if (it in moving) replacements.next() else it }
}
