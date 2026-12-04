package art.querencia.track.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LauncherIconStyleTest {
    @Test fun matchesKnownStockAndCommonApps() {
        assertEquals(LauncherGlyph.Phone, launcherGlyphFor("com.oneplus.dialer"))
        assertEquals(LauncherGlyph.Camera, launcherGlyphFor("com.oplus.camera"))
        assertEquals(LauncherGlyph.Browser, launcherGlyphFor("com.android.chrome"))
        assertEquals(LauncherGlyph.Video, launcherGlyphFor("com.google.android.youtube"))
        assertEquals(LauncherGlyph.Music, launcherGlyphFor("com.google.android.apps.youtube.music"))
        assertEquals(LauncherGlyph.ChatCall, launcherGlyphFor("com.whatsapp"))
        assertEquals(LauncherGlyph.Social, launcherGlyphFor("com.instagram.android"))
    }

    @Test fun checksWholePackageNameOnly() {
        assertNull(launcherGlyphFor("com.android.chrome.clone"))
        assertNull(launcherGlyphFor("com.fake.com.android.chrome"))
        assertNull(launcherGlyphFor("com.android.Chrome"))
        assertNull(launcherGlyphFor(""))
    }

    @Test fun firstMeaningfulCharacterWorksAcrossScripts() {
        assertEquals("N", launcherIconInitial("  📚 notes"))
        assertEquals("É", launcherIconInitial("… éducation"))
        assertEquals("न", launcherIconInitial("नया"))
        assertEquals("ગુજરાત".substring(0, 1), launcherIconInitial("ગુજરાત"))
        assertEquals("2", launcherIconInitial("  2do"))
        assertEquals("\uD801\uDC00", launcherIconInitial("\uD801\uDC28 app"))
        assertNull(launcherIconInitial("🎵 — "))
        assertNull(launcherIconInitial(""))
    }
}
