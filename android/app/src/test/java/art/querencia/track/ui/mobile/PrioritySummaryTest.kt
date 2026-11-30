package art.querencia.track.ui.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PrioritySummaryTest {
    @Test fun summaryIncludesOpenCountWithOrWithoutDeadlines() {
        assertEquals("0 open", prioritySummary(0u, 0u, 0u))
        assertEquals("8 open · 2 due today · 1 overdue", prioritySummary(8u, 2u, 1u))
        assertEquals("4 open · 2 overdue", prioritySummary(4u, 0u, 2u))
    }

    @Test fun reportsOnlyUnshownOpenTasks() {
        assertEquals("1 more open task", morePriorities(6u, 5))
        assertEquals("4 more open tasks", morePriorities(9u, 5))
        assertNull(morePriorities(5u, 5))
        assertNull(morePriorities(4u, 5))
    }
}
