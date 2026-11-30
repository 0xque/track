package art.querencia.track.data

/** Local launcher-only voluntary protection. The monotonic clock cannot be extended by wall-clock changes. */
data class FocusGuard(val packages: Set<String> = emptySet(), val untilElapsedMs: Long = 0L) {
    fun active(nowElapsedMs: Long): Boolean = nowElapsedMs >= 0 && untilElapsedMs > nowElapsedMs
    fun blocks(packageName: String, nowElapsedMs: Long): Boolean = active(nowElapsedMs) && packageName in packages
    /** Round up so the countdown never says zero while a protected launch is still blocked. */
    fun remainingSeconds(nowElapsedMs: Long): Long {
        if (!active(nowElapsedMs)) return 0L
        val remaining = untilElapsedMs - nowElapsedMs
        return remaining / 1000L + if (remaining % 1000L == 0L) 0L else 1L
    }
    fun toggle(packageName: String): FocusGuard = copy(
        packages = if (packageName in packages) packages - packageName else packages + packageName
    )
    fun start(minutes: Int, nowElapsedMs: Long): FocusGuard {
        require(minutes in 1..180 && nowElapsedMs >= 0 && nowElapsedMs <= Long.MAX_VALUE - 180 * 60_000L)
        require(packages.isNotEmpty()) { "Choose at least one app." }
        return copy(untilElapsedMs = nowElapsedMs + minutes * 60_000L)
    }
    fun stop(): FocusGuard = copy(untilElapsedMs = 0)
}

/**
 * An elapsed-time deadline can be reused after a process restart, but never after
 * a device reboot. Keep the selected apps even when an expired/unknown lease is
 * discarded. Wall-clock edits cannot lengthen a restored session.
 */
internal data class FocusGuardSnapshot(
    val packages: Set<String>,
    val untilElapsedMs: Long,
    val bootCount: Int,
) {
    fun restore(nowElapsedMs: Long, currentBootCount: Int): FocusGuard {
        val selected = FocusGuard(packages.toSet())
        val sameBoot = bootCount >= 0 && currentBootCount == bootCount
        val validDeadline = nowElapsedMs >= 0L && untilElapsedMs > nowElapsedMs &&
            untilElapsedMs - nowElapsedMs <= 180 * 60_000L
        return if (sameBoot && validDeadline) selected.copy(untilElapsedMs = untilElapsedMs) else selected
    }
}
