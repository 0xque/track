package art.querencia.track.ui.mobile

/** Keeps the aggregate local backlog separate from the limited list shown on Today. */
internal fun prioritySummary(open: UInt, dueToday: UInt, overdue: UInt): String = buildList {
    add("$open open")
    if (dueToday > 0u) add("$dueToday due today")
    if (overdue > 0u) add("$overdue overdue")
}.joinToString(" · ")

internal fun morePriorities(open: UInt, visible: Int): String? {
    val displayed = visible.coerceAtLeast(0).toUInt()
    if (open <= displayed) return null
    val remaining = open - displayed
    return if (remaining == 1u) "1 more open task" else "$remaining more open tasks"
}
