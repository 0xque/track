package art.querencia.track.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import art.querencia.track.R

@DrawableRes
private fun LauncherGlyph.resourceId(): Int = when (this) {
    LauncherGlyph.Phone -> R.drawable.ic_keyline_phone
    LauncherGlyph.Message -> R.drawable.ic_keyline_message
    LauncherGlyph.Camera -> R.drawable.ic_keyline_camera
    LauncherGlyph.Browser -> R.drawable.ic_keyline_browser
    LauncherGlyph.Mail -> R.drawable.ic_keyline_mail
    LauncherGlyph.Calendar -> R.drawable.ic_keyline_calendar
    LauncherGlyph.Clock -> R.drawable.ic_keyline_clock
    LauncherGlyph.Photos -> R.drawable.ic_keyline_photos
    LauncherGlyph.Files -> R.drawable.ic_keyline_files
    LauncherGlyph.Maps -> R.drawable.ic_keyline_maps
    LauncherGlyph.Video -> R.drawable.ic_keyline_video
    LauncherGlyph.Music -> R.drawable.ic_keyline_music
    LauncherGlyph.ShortVideo -> R.drawable.ic_keyline_short_video
    LauncherGlyph.Social -> R.drawable.ic_keyline_social
    LauncherGlyph.ChatCall -> R.drawable.ic_keyline_chat_call
    LauncherGlyph.Calculator -> R.drawable.ic_keyline_calculator
    LauncherGlyph.Settings -> R.drawable.ic_keyline_settings
    LauncherGlyph.Store -> R.drawable.ic_keyline_store
    LauncherGlyph.Notes -> R.drawable.ic_keyline_notes
    LauncherGlyph.Generic -> R.drawable.ic_keyline_generic
}

@Composable
internal fun LauncherMonoIcon(
    size: Dp,
    ink: Color,
    glyph: LauncherGlyph? = null,
    bitmap: ImageBitmap? = null,
    label: String = "",
) {
    val plate = RoundedCornerShape(size * 0.27f)
    val tint = remember(ink) { ColorFilter.tint(ink) }
    val initial = remember(label) { launcherIconInitial(label) }
    Box(Modifier.size(size).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size * 0.88f)
                .background(ink.copy(alpha = 0.045f), plate)
                .border(1.dp, ink.copy(alpha = 0.22f), plate),
            contentAlignment = Alignment.Center,
        ) {
            when {
                glyph != null -> Image(
                    painter = painterResource(glyph.resourceId()),
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.55f),
                    colorFilter = tint,
                )
                bitmap != null -> Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.51f),
                    colorFilter = tint,
                )
                initial != null -> {
                    val textSize = (size.value * 0.35f).sp
                    Text(initial, TrackType.Title.copy(fontSize = textSize, lineHeight = textSize, color = ink), maxLines = 1)
                }
                else -> Image(
                    painter = painterResource(LauncherGlyph.Generic.resourceId()),
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.55f),
                    colorFilter = tint,
                )
            }
        }
    }
}
