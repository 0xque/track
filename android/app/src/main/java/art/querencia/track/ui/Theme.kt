package art.querencia.track.ui

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import art.querencia.track.R

/** One resolved theme covers Home, the drawer, settings, fields and modal content. */
private val LocalDarkTheme = staticCompositionLocalOf { true }
val LauncherPaper = Color(0xFFFAFAF8)

@Composable
fun TrackTheme(dark: Boolean, content: @Composable () -> Unit) {
    val foreground = if (dark) LauncherPaper else Color.Black
    CompositionLocalProvider(
        LocalDarkTheme provides dark,
        LocalTextSelectionColors provides TextSelectionColors(
            handleColor = foreground,
            backgroundColor = foreground.copy(alpha = if (dark) 0.24f else 0.18f),
        ),
        content = content,
    )
}

object TrackColors {
    val isDark: Boolean @Composable get() = LocalDarkTheme.current
    val Background: Color @Composable get() = if (isDark) Color.Black else LauncherPaper
    val Foreground: Color @Composable get() = if (isDark) LauncherPaper else Color.Black
    val Card: Color @Composable get() = if (isDark) Color(0xFF111111) else LauncherPaper
    val Popover: Color @Composable get() = Card
    val Primary: Color @Composable get() = Foreground
    val PrimaryForeground: Color @Composable get() = Background
    val Secondary: Color @Composable get() = if (isDark) Color(0xFF181818) else Color(0xFFECECE9)
    val Muted: Color @Composable get() = Secondary
    val MutedForeground: Color @Composable get() = if (isDark) Color(0xFFAAAAA7) else Color(0xFF595957)
    val Accent: Color @Composable get() = Secondary
    val Destructive: Color @Composable get() = Foreground
    val Border: Color @Composable get() = if (isDark) Color(0xFF282828) else Color(0xFFD9D9D5)
    val Input: Color @Composable get() = Border
    val Ring: Color @Composable get() = Foreground
}

object TrackShapes { val Radius = 12.dp }

val Sans = FontFamily(listOf(400, 500, 600, 700).map { weight ->
    Font(R.font.inter_variable, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
})
val Wordmark = Sans
val Mono = Sans

object TrackType {
    val Display: TextStyle @Composable get() = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp, color = TrackColors.Foreground)
    val Title: TextStyle @Composable get() = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, color = TrackColors.Foreground)
    val Body: TextStyle @Composable get() = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 22.sp, color = TrackColors.Foreground)
    val BodyMedium: TextStyle @Composable get() = Body.copy(fontWeight = FontWeight.Medium)
    val Small: TextStyle @Composable get() = Body.copy(fontSize = 13.sp, lineHeight = 19.sp, color = TrackColors.MutedForeground)
    val Label: TextStyle @Composable get() = Small.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.2.sp)
    val Number: TextStyle @Composable get() = Display.copy(fontSize = 48.sp, lineHeight = 54.sp, fontFeatureSettings = "tnum")
}
