package art.querencia.track.ui

import art.querencia.track.data.AppEntry
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class AppIndexTest {
    @Test fun followsTheFingerThroughReversal() {
        val positions = listOf(75f, 195f, 75f).map { railPosition(it, 260, 26) }
        assertEquals(listOf(7f, 19f, 7f), positions)
        assertEquals(0f, railPosition(-4f, 260, 26), 0f)
        assertEquals(25f, railPosition(280f, 260, 26), 0f)
        assertEquals(0f, railPosition(10f, 0, 0), 0f)
        assertEquals(0f, railPosition(55f, 110, 1), 0f)
        assertEquals(1f, railBend(0f), 0f)
        assertTrue(railBend(1f) > railBend(2f))
        assertEquals(railBend(-2f), railBend(2f), 0f)
        assertEquals(0f, railBend(3.5f), 0f)
    }

    @Test fun onlyIndexesSuppliedComponents() {
        val apps = listOf("Timer", "Home", "Home", "7", "istanbul", "𐐀").mapIndexed { i, name ->
            AppEntry("pkg", "activity$i", name)
        }
        val index = indexApps(apps, Locale.forLanguageTag("tr"))
        assertEquals(apps.toSet(), index.apps.toSet())
        assertEquals(setOf("H", "T", "#", "İ", "𐐀"), index.sections.map { it.label }.toSet())
        assertEquals("Timer", index.apps[index.sections.single { it.label == "T" }.first].label)
        assertTrue(indexApps(emptyList(), Locale.US).sections.isEmpty())
    }
}
