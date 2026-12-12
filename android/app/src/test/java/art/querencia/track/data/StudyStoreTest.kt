package art.querencia.track.data

import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class StudyStoreTest {
    private val now = ZonedDateTime.parse("2026-12-05T00:00:00+05:30[Asia/Kolkata]")
    private fun slot(id: String, offset: Long, length: Int) = StudySession(
        id, id, now.toLocalDateTime().plusMinutes(offset), length, null,
    )

    @Test fun prefersOngoingAndIgnoresEnded() {
        val entries = listOf(slot("past", -90, 30), slot("soon", 1, 40), slot("now", -8, 15))
        assertEquals("now", studyNext(entries, now)?.id)
        assertEquals("soon", studyNext(entries, now.plusMinutes(7))?.id)
        assertNull(studyNext(entries, now.plusHours(2)))
    }

    @Test fun linkRequiresHttpsHostAndNoCredentials() {
        assertEquals("https://example.org/read?q=a", studyHttps(" https://example.org/read?q=a "))
        assertNull(studyHttps("intent://example.org"))
        assertNull(studyHttps("https://trusted.example@other.example"))
        assertNull(studyHttps("https:missing-host"))
        assertNull(studyHttps("https://example.org/a b"))
    }

    @Test fun timerSurvivesSameBootAndRejectsDifferentBootOrElapsedRollback() {
        val run = StudyRun("Study", 62_000, 7, started = 2000)
        assertEquals(60, run.remainingSeconds(2001, 7))
        assertEquals(1, run.remainingSeconds(61_999, 7))
        assertEquals(0, run.remainingSeconds(62_000, 7))
        assertEquals(0, run.remainingSeconds(61_999, 8))
        assertEquals(0, run.remainingSeconds(1999, 7))
    }
    @Test fun pausedTimerDoesNotLoseTimeAndCanResume() {
        val run = StudyRun("Study", 62_000, 7, started = 2000)
        val paused = run.togglePause(12_000, 7)
        assertEquals(50, paused.remainingSeconds(100_000, 7))
        assertEquals(0, paused.remainingSeconds(100_000, 8))
        val resumed = paused.togglePause(100_000, 7)
        assertNull(resumed.pausedMs)
        assertEquals(43, resumed.remainingSeconds(107_000, 7))
    }


    @Test fun recordsOnlyRunningTimeAndRejectsReboots() {
        val run = StudyRun("Read", 61_000, 3, started = 1000)
        val paused = run.togglePause(11_000, 3)
        assertEquals(10_000L, paused.record(91_000, 3, 5_000)!!.elapsed)
        val resumed = paused.togglePause(91_000, 3)
        assertEquals(20_000L, resumed.record(101_000, 3, 1_000)!!.elapsed)
        assertFalse(resumed.record(101_000, 3, 999_999)!!.completed)
        val recovered = resumed.copy().record(151_000, 3, 900_000)!!
        assertEquals(60_000L, recovered.elapsed)
        assertEquals(890_000L, recovered.ended)
        assertTrue(recovered.completed)
        assertNull(resumed.record(151_000, 4, 900_000))
        assertNull(run.record(900, 3, 900_000))
    }
}
