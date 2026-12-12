package art.querencia.track.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import art.querencia.track.data.PulseStore
import art.querencia.track.data.UsageAccess
import art.querencia.track.data.usageIntervals
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun StudyActivity(day: LocalDate) {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    val activity by produceState("Checking…", day, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            value = withContext(Dispatchers.IO) {
                runCatching { measuredActivity(context, day) }.getOrDefault("Unavailable")
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Phone activity today", TrackType.BodyMedium)
        Text(activity, TrackType.Body)
        Text("Pulse counts closed app intervals. Phone use doesn't establish study time.", TrackType.Small)
    }
}

private fun measuredActivity(context: Context, day: LocalDate): String {
    if (!UsageAccess.granted(context)) return "Usage access is off · optional in Settings"
    val pulse = PulseStore(context)
    val config = pulse.config() ?: return "Pulse is off"
    val from = maxOf(config.since, day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
    val until = System.currentTimeMillis()
    if (from >= until) return "No measured intervals yet"
    val intervals = usageIntervals(UsageAccess.query(context, from, until), from, until)
    if (intervals.isEmpty() || pulse.config()?.generation != config.generation) return "No measured intervals yet"
    val elapsed = intervals.sumOf { it.endMs - it.startMs }
    return if (elapsed < 60_000) "Under a minute" else "${elapsed / 60_000} min"
}
