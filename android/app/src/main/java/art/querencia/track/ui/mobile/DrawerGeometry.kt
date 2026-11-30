package art.querencia.track.ui.mobile

import kotlin.math.abs

internal enum class DrawerAnchor(val progress: Float, val dragDirection: Float) {
    Closed(0f, -1f),
    Open(1f, 1f),
}

internal class DrawerGeometry(
    val closedTopPx: Float,
    safeTopPx: Float,
    density: Float,
) {
    val openTopPx = maxOf(safeTopPx, minOf(80f * density, closedTopPx * 0.14f))
        .coerceIn(0f, closedTopPx)
    val travelPx = closedTopPx - openTopPx
    val flingThresholdPx = 720f * density

    fun sheetTopPx(progress: Float): Float = closedTopPx - travelPx * progress
}

internal fun startsDrawerDrag(anchor: DrawerAnchor, dx: Float, dy: Float): Boolean =
    abs(dy) > abs(dx) && dy * anchor.dragDirection > 0f

internal class DrawerDrag(
    val origin: DrawerAnchor,
    initialProgress: Float,
    private val geometry: DrawerGeometry,
) {
    var progress = initialProgress
        private set

    fun move(deltaY: Float) {
        progress = (progress - deltaY / geometry.travelPx).coerceIn(0f, 1f)
    }

    fun release(velocityY: Float): DrawerAnchor = when {
        velocityY <= -geometry.flingThresholdPx -> DrawerAnchor.Open
        velocityY >= geometry.flingThresholdPx -> DrawerAnchor.Closed
        progress >= 0.4f && origin == DrawerAnchor.Closed -> DrawerAnchor.Open
        progress <= 0.6f && origin == DrawerAnchor.Open -> DrawerAnchor.Closed
        else -> origin
    }

    fun progressVelocity(velocityY: Float): Float =
        (-velocityY / geometry.travelPx).coerceIn(-4f, 4f)
}
