package art.querencia.track.ui.mobile

internal enum class PullDirection(val axisSign: Float) {
    Up(-1f), Down(1f),
}

/** One signed net pull per pointer gesture, after the platform's touch slop. */
internal class PullGesture(
    private val direction: PullDirection,
    private val thresholdPx: Float,
) {
    private var distancePx = 0f

    fun move(deltaPx: Float): Float {
        distancePx += deltaPx * direction.axisSign
        return (distancePx / thresholdPx).coerceIn(0f, 1f)
    }

    fun release(): Boolean {
        val activate = distancePx >= thresholdPx
        cancel()
        return activate
    }

    fun cancel() {
        distancePx = 0f
    }
}
