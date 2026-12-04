package art.querencia.track.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import art.querencia.track.data.SyncState
import art.querencia.track.ui.mobile.MobileCommand
import art.querencia.track.ui.mobile.MobileSectionHeading
import art.querencia.track.ui.mobile.mobileDecorativeHint
import art.querencia.track.ui.mobile.mobileInputLabel
import art.querencia.track.ui.mobile.morePriorities
import art.querencia.track.ui.mobile.prioritySummary
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import uniffi.track_core.HabitItem
import uniffi.track_core.TaskItem
import uniffi.track_core.TodayView

/** A launcher first: time and apps do not depend on a server or a loaded snapshot. */
@Composable
fun HomeScreen(
    today: TodayView?,
    syncState: SyncState,
    contentPadding: PaddingValues,
    onSettings: () -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onAddTask: (String) -> Unit,
    onToggleHabit: (HabitItem) -> Unit,
    focusSeconds: Long = 0,
    protectedApps: Int = 0,
    onEndFocus: () -> Unit = {},
    footer: @Composable () -> Unit = {},
) {
    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.padding(horizontal = 24.dp),
    ) {
        item(key = "clock") { HomeClock() }
        item(key = "priorities") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MobileSectionHeading(
                        title = "Today",
                        detail = if (today == null) "Your phone, ready when you are." else
                            prioritySummary(today.openTasks, today.dueToday, today.overdueTasks),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier.size(48.dp).clickable(role = Role.Button, onClick = onSettings)
                            .semantics { contentDescription = "Settings" },
                        contentAlignment = Alignment.Center,
                    ) { SlidersIcon(TrackColors.Foreground) }
                }
                if (focusSeconds > 0) {
                    FocusPanel(focusSeconds, protectedApps, onEndFocus)
                } else if (today == null) {
                    Text("Tasks are loading. Your clock, apps and Favorites are available.", TrackType.Small)
                } else {
                    if (today.topTasks.isEmpty()) Text("A little room to think. Add your next task.", TrackType.Small)
                    today.topTasks.forEach { task ->
                        key(task.id) {
                            TaskRow(task, onToggleTask)
                            Divider()
                        }
                    }
                    morePriorities(today.openTasks, today.topTasks.size)?.let { Text(it, TrackType.Small) }
                    AddTaskField(onAddTask)
                }
            }
        }
        // Always available, even while the local database is loading or reporting an error.
        item(key = "favorites") { footer() }
        if (today != null) {
            if (today.nextExam != null || today.habits.isNotEmpty() || today.studyChapter != null) {
                item(key = "more") { LocalDetails(today, onToggleHabit) }
            }
            item(key = "sync") { SyncLine(today, syncState) }
        }
    }
}

@Composable
private fun HomeClock() {
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now()
            delay(1000)
        }
    }
    val use24Hour = DateFormat.is24HourFormat(context)
    val time = now.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm"))
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(now.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())).uppercase(), TrackType.Label)
        val scale = LocalDensity.current.fontScale
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Clock remains complete at 200% type; all other content can grow and scroll.
            val size = minOf(76f, maxWidth.value / (3.25f * scale)).sp
            Text(
                time,
                TrackType.Number.copy(fontSize = size, lineHeight = size * 1.1f, fontWeight = FontWeight.SemiBold, letterSpacing = (-3).sp),
                Modifier.semantics { contentDescription = "Time $time" },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FocusPanel(seconds: Long, selected: Int, onEnd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(TrackColors.Card, RoundedCornerShape(20.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("FOCUS IS ON", TrackType.Label, Modifier.semantics { heading() })
        Text("${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}", TrackType.Number)
        Text("$selected ${if (selected == 1) "app asks" else "apps ask"} before opening. Open once keeps your timer running.", TrackType.Small)
        MobileCommand("End focus", onEnd)
    }
}

@Composable
private fun SyncLine(today: TodayView, sync: SyncState) {
    val text = when {
        sync is SyncState.Local -> "On this phone · pairing is optional"
        sync is SyncState.Failed -> "Offline · changes stay on this phone"
        sync is SyncState.Running -> "Syncing…"
        sync is SyncState.Waiting -> sync.report.message
        today.lastSync == null -> "On this phone · ready to sync"
        else -> {
            val ago = runCatching { Duration.between(Instant.parse(today.lastSync), Instant.now()).toMinutes() }.getOrDefault(0)
            val relative = when { ago < 1 -> "just now"; ago < 60 -> "${ago}m ago"; ago < 1440 -> "${ago / 60}h ago"; else -> "${ago / 1440}d ago" }
            "Synced $relative" + if (today.pendingOps > 0u) " · ${today.pendingOps} waiting" else ""
        }
    }
    Text(text, TrackType.Small)
}

@Composable
private fun TaskRow(task: TaskItem, onToggle: (TaskItem) -> Unit) {
    var saving by remember(task.id) { mutableStateOf(false) }
    LaunchedEffect(saving) { if (saving) { delay(1200); saving = false } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(48.dp).clickable(enabled = !saving, role = Role.Button) { saving = true; onToggle(task) }
                .semantics { contentDescription = if (saving) "Saving ${task.title}" else "Mark ${task.title} complete" },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(22.dp).border(1.dp, TrackColors.MutedForeground, CircleShape), contentAlignment = Alignment.Center) {
                if (saving) CheckIcon(TrackColors.Foreground)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(task.title, TrackType.BodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(taskMeta(task), TrackType.Small)
        }
    }
}

@Composable
private fun AddTaskField(onAdd: (String) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    if (!expanded) {
        MobileCommand("Add task", { expanded = true })
        return
    }
    val submit = {
        val title = text.trim()
        if (title.isNotEmpty()) { onAdd(title); text = ""; expanded = false }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("New task", TrackType.Small)
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(200) },
            singleLine = true,
            textStyle = TrackType.Body,
            cursorBrush = SolidColor(TrackColors.Ring),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth().mobileInputLabel("New task name"),
            decorationBox = { input ->
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).background(TrackColors.Muted, RoundedCornerShape(12.dp)).padding(12.dp), contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) Text("What needs your attention?", TrackType.Small, Modifier.mobileDecorativeHint())
                    input()
                }
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MobileCommand("Add", submit, accessibilityLabel = "Save new task", enabled = text.isNotBlank(), primary = true)
            MobileCommand("Cancel", { expanded = false }, accessibilityLabel = "Cancel adding task")
        }
    }
}

@Composable
private fun LocalDetails(today: TodayView, onToggleHabit: (HabitItem) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MobileCommand(if (expanded) "Less for today" else "More for today", { expanded = !expanded })
        if (expanded) {
            today.nextExam?.let { Text("${it.daysLeft.coerceAtLeast(0)} days · ${it.name}", TrackType.BodyMedium) }
            today.habits.forEach { habit ->
                MobileCommand((if (habit.doneToday) "✓ " else "") + habit.name, { onToggleHabit(habit) }, accessibilityLabel = "${if (habit.doneToday) "Undo" else "Complete"} habit ${habit.name}")
            }
            today.studyChapter?.let { Text("Next chapter · ${it.name}\n${it.subject} · ${it.mastery.toInt()}% mastery", TrackType.Small) }
            Text("${today.focusMinutes} min recorded today", TrackType.Small)
        }
    }
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(TrackColors.Border))

private val shortDate = DateTimeFormatter.ofPattern("MMM d")
fun formatDate(iso: String): String = runCatching { LocalDate.parse(iso).format(shortDate) }.getOrDefault(iso)
private fun taskMeta(task: TaskItem): String {
    val due = task.due?.let { value ->
        val date = runCatching { LocalDate.parse(value) }.getOrNull()
        val today = LocalDate.now()
        when { date == null -> value; date.isBefore(today) -> "Overdue · ${formatDate(value)}"; date == today -> "Today"; date == today.plusDays(1) -> "Tomorrow"; else -> formatDate(value) }
    }
    return listOfNotNull(due, task.priority, if (task.unsynced) "On this phone" else null).joinToString(" · ")
}

/** Existing synced tasks and habits, placed in Plan without a second launcher surface. */
@Composable
internal fun LauncherPlanTasks(
    today: TodayView?,
    syncState: SyncState,
    onToggleTask: (TaskItem) -> Unit,
    onAddTask: (String) -> Unit,
    onToggleHabit: (HabitItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MobileSectionHeading("Tasks", if (today == null) "Loading your tasks." else
            prioritySummary(today.openTasks, today.dueToday, today.overdueTasks))
        if (today != null) {
            today.topTasks.forEach { item -> key(item.id) { TaskRow(item, onToggleTask); Divider() } }
            morePriorities(today.openTasks, today.topTasks.size)?.let { Text(it, TrackType.Small) }
            AddTaskField(onAddTask)
            if (today.nextExam != null || today.habits.isNotEmpty() || today.studyChapter != null) {
                LocalDetails(today, onToggleHabit)
            }
            SyncLine(today, syncState)
        }
    }
}
