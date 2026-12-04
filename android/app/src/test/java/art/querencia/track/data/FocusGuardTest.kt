package art.querencia.track.data

import org.junit.Assert.*
import org.junit.Test

class FocusGuardTest {
    @Test fun explicitPackageAndBoundedLease() {
        val selected = FocusGuard().toggle("example.social")
        assertFalse(selected.blocks("example.social", 1000))
        val guard = selected.start(25, 1000)
        assertTrue(guard.blocks("example.social", 1001))
        assertFalse(guard.blocks("example.phone", 1001))
        assertFalse(guard.blocks("example.social", 1000 + 25 * 60_000L))
        assertFalse(guard.stop().blocks("example.social", 1001))
        assertFalse(guard.toggle("example.social").blocks("example.social", 1001))
    }
    @Test fun emptySelectionAndOutOfRangeDurationRejected() {
        assertThrows(IllegalArgumentException::class.java) { FocusGuard().start(25, 1000) }
        assertThrows(IllegalArgumentException::class.java) { FocusGuard(setOf("example.social")).start(0, 1000) }
        assertThrows(IllegalArgumentException::class.java) { FocusGuard(setOf("example.social")).start(181, 1000) }
        assertThrows(IllegalArgumentException::class.java) { FocusGuard(setOf("example.social")).start(25, -1) }
        assertThrows(IllegalArgumentException::class.java) { FocusGuard(setOf("example.social")).start(25, Long.MAX_VALUE) }
    }

    @Test fun countdownRoundsUpAndEndsAtTheExactDeadline() {
        val guard = FocusGuard(setOf("example.social")).start(1, 1000)
        assertEquals(60L, guard.remainingSeconds(1000))
        assertEquals(60L, guard.remainingSeconds(1001))
        assertEquals(1L, guard.remainingSeconds(60_999))
        assertTrue(guard.blocks("example.social", 60_999))
        assertEquals(0L, guard.remainingSeconds(61_000))
        assertFalse(guard.blocks("example.social", 61_000))
        assertEquals(0L, guard.remainingSeconds(-1))
    }

    @Test fun processRestartPreservesSelectedAppsAndOriginalDeadline() {
        val guard = FocusGuard(setOf("example.social", "example.games")).start(50, 1000)
        val snapshot = FocusGuardSnapshot(guard.packages, guard.untilElapsedMs, 12)
        val restored = snapshot.restore(nowElapsedMs = 61_000, currentBootCount = 12)
        assertEquals(guard, restored)
        assertEquals(49 * 60L, restored.remainingSeconds(61_000))
        assertTrue(restored.blocks("example.games", 61_000))
        assertFalse(restored.blocks("example.phone", 61_000))
    }

    @Test fun deviceRestartExpiresProtectionAndPreservesAppSelection() {
        val guard = FocusGuard(setOf("example.social")).start(25, 5_000_000)
        val restored = FocusGuardSnapshot(guard.packages, guard.untilElapsedMs, 12)
            .restore(nowElapsedMs = 1000, currentBootCount = 13)
        assertEquals(guard.packages, restored.packages)
        assertFalse(restored.active(1000))
        assertEquals(0L, restored.untilElapsedMs)
    }

    @Test fun expiredUnknownOrMalformedLeaseNeverResumes() {
        val packages = setOf("example.social")
        for (snapshot in listOf(
            FocusGuardSnapshot(packages, 1000, 12),
            FocusGuardSnapshot(packages, 180 * 60_000L + 1001, 12),
            FocusGuardSnapshot(packages, Long.MAX_VALUE, 12),
            FocusGuardSnapshot(packages, -1, 12),
            FocusGuardSnapshot(packages, 25 * 60_000L, -1),
        )) {
            val restored = snapshot.restore(nowElapsedMs = 1000, currentBootCount = 12)
            assertEquals(packages, restored.packages)
            assertFalse(restored.active(1000))
        }
        assertFalse(FocusGuardSnapshot(packages, 60_000, -1).restore(1000, -1).active(1000))
        assertFalse(FocusGuardSnapshot(packages, 60_000, 12).restore(-1, 12).active(0))
    }

    @Test fun stoppingPersistsSelectionWithoutAResumableDeadline() {
        val stopped = FocusGuard(setOf("example.social")).start(180, 1000).stop()
        val restored = FocusGuardSnapshot(stopped.packages, stopped.untilElapsedMs, 12).restore(2000, 12)
        assertEquals(setOf("example.social"), restored.packages)
        assertFalse(restored.active(2000))
        assertEquals(0L, restored.remainingSeconds(2000))
    }

    @Test fun restoreTakesAnImmutableSelectionSnapshot() {
        val selected = mutableSetOf("example.social")
        val restored = FocusGuardSnapshot(selected, 60_000, 12).restore(1000, 12)
        selected.clear()
        assertEquals(setOf("example.social"), restored.packages)
        assertTrue(restored.active(1000))
    }
}
