package art.querencia.track.ui

internal enum class LauncherGlyph {
    Phone, Message, Camera, Browser, Mail, Calendar, Clock, Photos, Files, Maps,
    Video, Music, ShortVideo, Social, ChatCall, Calculator, Settings, Store, Notes, Generic,
}

// Exact package IDs only. The drawings are Track keylines for app roles, not bundled logos.
// App labels (or substring matches) do not influence glyph selection.
internal fun launcherGlyphFor(packageName: String): LauncherGlyph? = when (packageName) {
    "com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer",
    "com.oneplus.dialer" -> LauncherGlyph.Phone
    "com.google.android.apps.messaging", "com.android.messaging", "com.samsung.android.messaging",
    "org.telegram.messenger", "org.thoughtcrime.securesms", "com.discord" -> LauncherGlyph.Message
    "com.google.android.GoogleCamera", "com.android.camera", "com.android.camera2",
    "com.sec.android.app.camera", "com.oneplus.camera", "com.oplus.camera" -> LauncherGlyph.Camera
    "com.android.chrome", "org.mozilla.firefox", "org.mozilla.fenix", "com.brave.browser",
    "com.microsoft.emmx", "com.sec.android.app.sbrowser", "org.chromium.chrome" -> LauncherGlyph.Browser
    "com.google.android.gm", "com.samsung.android.email.provider", "com.microsoft.office.outlook",
    "com.protonmail.android", "com.fsck.k9" -> LauncherGlyph.Mail
    "com.google.android.calendar", "com.android.calendar", "com.samsung.android.calendar" -> LauncherGlyph.Calendar
    "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
    "com.oneplus.deskclock" -> LauncherGlyph.Clock
    "com.google.android.apps.photos", "com.sec.android.gallery3d", "com.oneplus.gallery",
    "com.coloros.gallery3d" -> LauncherGlyph.Photos
    "com.google.android.apps.nbu.files", "com.android.documentsui", "com.google.android.documentsui",
    "com.sec.android.app.myfiles", "com.oplus.filemanager" -> LauncherGlyph.Files
    "com.google.android.apps.maps", "app.organicmaps", "net.osmand", "com.waze" -> LauncherGlyph.Maps
    "com.google.android.youtube", "com.netflix.mediaclient", "org.videolan.vlc" -> LauncherGlyph.Video
    "com.spotify.music", "com.google.android.apps.youtube.music", "com.apple.android.music",
    "com.soundcloud.android" -> LauncherGlyph.Music
    "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> LauncherGlyph.ShortVideo
    "com.instagram.android" -> LauncherGlyph.Social
    "com.whatsapp", "com.whatsapp.w4b" -> LauncherGlyph.ChatCall
    "com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator",
    "com.oneplus.calculator", "com.coloros.calculator" -> LauncherGlyph.Calculator
    "com.android.settings" -> LauncherGlyph.Settings
    "com.android.vending", "com.sec.android.app.samsungapps", "org.fdroid.fdroid" -> LauncherGlyph.Store
    "com.google.android.keep", "com.samsung.android.app.notes", "com.microsoft.office.onenote",
    "com.oneplus.note", "com.coloros.note" -> LauncherGlyph.Notes
    else -> null
}

internal fun launcherIconInitial(label: String): String? {
    // Skip decorations and punctuation; don't split non-BMP letters into surrogate halves.
    var index = 0
    while (index < label.length) {
        val codePoint = label.codePointAt(index)
        if (Character.isLetterOrDigit(codePoint)) {
            return String(Character.toChars(Character.toUpperCase(codePoint)))
        }
        index += Character.charCount(codePoint)
    }
    return null
}
