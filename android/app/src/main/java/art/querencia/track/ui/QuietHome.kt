package art.querencia.track.ui

import android.os.SystemClock
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import art.querencia.track.data.StudyRun
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun QuietHome(
    now: ZonedDateTime, use24: Boolean, title: String?, run: StudyRun?, boot: Int, last: art.querencia.track.data.StudyRecord?,
    onStudy: () -> Unit, favorites: @Composable () -> Unit,
) {
    val locale = Locale.getDefault()
    val pattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd") }
    val time = now.format(DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "h:mm", locale))
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        val short = maxHeight < 660.dp
        val clockSize = minOf(if (short) 52f else 60f, maxWidth.value / (3.35f * LocalDensity.current.fontScale)).sp
        val top = (maxHeight * (if (short) .055f else .10f)).coerceAtMost(84.dp)
        val viewport = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = viewport)
            .padding(top = top, bottom = 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(time, TrackType.Number.copy(fontSize = clockSize, lineHeight = clockSize * 1.14f,
                    fontWeight = FontWeight.Normal, letterSpacing = (-2).sp),
                    Modifier.semantics { contentDescription = "Time $time" }, maxLines = 1)
                Text(now.format(DateTimeFormatter.ofPattern(pattern, locale)), TrackType.Body.copy(
                    fontSize = 17.sp, color = TrackColors.MutedForeground))
                Spacer(Modifier.height(if (short) 18.dp else 36.dp))
            }
            Column {
                Row(Modifier.fillMaxWidth().heightIn(min = if (short) 50.dp else 58.dp)
                    .clickable(role = Role.Button, onClickLabel = "Open Study", onClick = onStudy),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val ink = TrackColors.Foreground
                    Canvas(Modifier.size(28.dp)) {
                        val w = size.width
                        val h = size.height
                        val book = Path().apply {
                            moveTo(w * .5f, h * .24f)
                            quadraticTo(w * .28f, h * .10f, w * .06f, h * .19f)
                            lineTo(w * .06f, h * .82f)
                            quadraticTo(w * .28f, h * .74f, w * .5f, h * .88f)
                            quadraticTo(w * .72f, h * .74f, w * .94f, h * .82f)
                            lineTo(w * .94f, h * .19f)
                            quadraticTo(w * .72f, h * .10f, w * .5f, h * .24f)
                            lineTo(w * .5f, h * .88f)
                        }
                        drawPath(book, ink, style = Stroke(1.8.dp.toPx()))
                    }
                    Text(run?.title ?: last?.title ?: title ?: "Study", TrackType.Body.copy(fontSize = 18.sp),
                        Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (run != null) Remaining(run, boot)
                    else Text(when {
                        last?.completed == true -> "Completed"
                        last != null -> "Ended"
                        title == null -> "No plan"
                        else -> "Up next"
                    }, TrackType.Small)
                }
                favorites()
            }
        }
    }
}

@Composable
internal fun Remaining(run: StudyRun, boot: Int) {
    val owner = LocalLifecycleOwner.current
    var left by remember(run) { mutableLongStateOf(run.remainingSeconds(SystemClock.elapsedRealtime(), boot)) }
    LaunchedEffect(run, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val ms = run.remainingMs(SystemClock.elapsedRealtime(), boot)
                left = (ms + 999) / 1000
                if (ms == 0L || run.pausedMs != null) break
                delay((ms - 1) % 1000 + 1)
            }
        }
    }
    val timer = "${left / 60}:${(left % 60).toString().padStart(2, '0')}"
    val paused = run.pausedMs != null
    Text(if (paused) "Paused\n$timer" else timer,
        TrackType.Body.copy(color = TrackColors.MutedForeground, fontFeatureSettings = "tnum"),
        Modifier.semantics { contentDescription = (if (paused) "Paused, " else "") + "$timer remaining" })
}
