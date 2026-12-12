package art.querencia.track.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import art.querencia.track.TrackApp
import art.querencia.track.data.AppEntry
import art.querencia.track.data.StudyRun
import art.querencia.track.data.StudySession
import art.querencia.track.data.StudyStore
import art.querencia.track.data.studyHttps
import art.querencia.track.data.studyNext
import art.querencia.track.ui.mobile.MobileCommand
import art.querencia.track.ui.mobile.mobileInputLabel
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import art.querencia.track.data.SyncState

private val entryFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(java.time.format.ResolverStyle.STRICT)
private val appointmentFormat = DateTimeFormatter.ofPattern("EEE, d MMM · h:mm a")
private val hairline = Color.White.copy(alpha = .12f)

@Composable
internal fun StudyScreen(
    app: TrackApp,
    apps: List<AppEntry>,
    pins: List<String>,
    onSavePins: (List<String>) -> Boolean,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenApps: () -> Unit,
    onSettings: () -> Unit,
    homePresses: Int,
    drawerVisible: Boolean,
    syncState: SyncState,
    favorites: @Composable () -> Unit,
    planTasks: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val store = remember { StudyStore(context) }
    var current by remember { mutableStateOf(ZonedDateTime.now()) }
    var use24 by remember { mutableStateOf(DateFormat.is24HourFormat(context)) }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(emptyList<art.querencia.track.data.StudyRecord>()) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(store) {
        history = withContext(Dispatchers.IO) { store.history() }
        ready = true
    }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var sessions by remember { mutableStateOf(store.sessions()) }
    var running by remember { mutableStateOf(store.run()) }
    var reminders by remember { mutableStateOf(store.reminders) }
    var duration by remember { mutableIntStateOf(store.minutes) }
    var glass by remember { mutableStateOf(store.glass) }
    var test by rememberSaveable { mutableStateOf(false) }
    var refract by rememberSaveable { mutableStateOf(true) }
    var lensOnRight by rememberSaveable { mutableStateOf(false) }
    var edit by rememberSaveable { mutableStateOf<String?>(null) }
    var chooseApps by rememberSaveable { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableStateOf("Home") }
    var importing by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var scene by remember { mutableStateOf(IntSize.Zero) }
    val boot = remember { store.boot }
    val studyZone = java.time.ZoneId.of("Asia/Kolkata")
    val dark = TrackColors.isDark
    val highContrast = if (Build.VERSION.SDK_INT >= 34)
        (context.getSystemService(android.app.UiModeManager::class.java)?.contrast ?: 0f) >= .5f
        else false
    val optical = Build.VERSION.SDK_INT >= 33 && dark && !highContrast
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(homePresses) {
        if (homePresses > 0) { tab = "Home"; chooseApps = false; edit = null; importing = false; test = false }
    }
    BackHandler(enabled = !drawerVisible && (tab != "Home" || test)) {
        if (test) test = false else tab = "Home"
    }
    fun persist(revised: StudyRun?, finish: Boolean = false, after: () -> Unit = {}) {
        if (saving || !ready) return
        saving = true
        val record = if (finish) running?.record(SystemClock.elapsedRealtime(), boot, System.currentTimeMillis()) else null
        val updated = record?.let { (listOf(it) + history).take(100) }
        scope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { store.saveRun(revised, updated) }
                if (saved) {
                    running = revised
                    if (updated != null) history = updated
                    report = when {
                        !finish -> null
                        record == null -> "Timer interrupted by a restart. No time recorded."
                        record.completed -> "Study session complete"
                        else -> "Session ended"
                    }
                    after()
                } else report = "Couldn't save the timer. Try again."
            } finally {
                saving = false
            }
        }
    }
    LaunchedEffect(owner, drawerVisible) {
        if (drawerVisible) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                current = ZonedDateTime.now().withSecond(0).withNano(0)
                use24 = DateFormat.is24HourFormat(context)
                if (running?.remainingSeconds(SystemClock.elapsedRealtime(), boot) == 0L && !saving) {
                    persist(null, finish = true)
                }
                delay(1000)
            }
        }
    }
    val planNow = current.withZoneSameInstant(studyZone)
    val next = remember(sessions, planNow) { studyNext(sessions, planNow) }
    LaunchedEffect(reminders, running, sessions, planNow) {
        if (reminders && running == null) {
            val due = sessions.filter { it.startAt(planNow).isAfter(planNow) }.minByOrNull { it.startAt(planNow) }
            if (due != null && java.time.Duration.between(planNow, due.startAt(planNow)).seconds in 0L..300L &&
                withContext(Dispatchers.IO) { store.markReminder("${due.id}|${due.start}") }) {
                report = "${due.title} starts within five minutes."
            }
        }
    }
    fun openLesson(link: String) {
        // Use normal Android browsing, honor any existing launcher app protection.
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE)
        val packageName = view.resolveActivity(context.packageManager)?.packageName
        if (packageName != null && app.prefs.loadFocusGuard().blocks(packageName, SystemClock.elapsedRealtime())) {
            report = "This app is protected by your Focus settings."
        } else if (runCatching { context.startActivity(view) }.isFailure) report = "No app could open that lesson link."
    }
    fun start() {
        val time = SystemClock.elapsedRealtime()
        if (boot < 0) { report = "Couldn't read this phone's timer state."; return }
        val new = StudyRun(next?.title ?: "Study session", time + duration * 60_000L, boot, next?.link, time)
        persist(new) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            new.link?.let(::openLesson)
        }
    }
    LaunchedEffect(report) {
        if (report == "Study session complete" || report == "Session ended") {
            delay(8000)
            report = null
        }
    }
    val wantsGlass = optical && (glass || test)
    val testing = test && optical
    val wallpaper = if (dark) Modifier.studyWallpaper(testing) else Modifier.background(TrackColors.Background)
    Column(Modifier.fillMaxSize().onSizeChanged { scene = it }.then(wallpaper)
        .windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = 48.dp)) {
        if (tab == "Home") {
            QuietHome(current, use24, next?.title, running, boot,
                history.firstOrNull()?.takeIf { report == "Study session complete" || report == "Session ended" },
                { tab = "Today" }, favorites)
        } else key(tab) {
            Row(Modifier.fillMaxWidth().padding(start = 26.dp, end = 26.dp, top = 10.dp)
                .studySurface(wantsGlass, scene.width.toFloat(), scene.height.toFloat(), testing, refract || !testing)
                .padding(4.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Today", "Plan", "Apps").forEach { label ->
                    val selected = tab == label
                    Box(Modifier.weight(1f).heightIn(min = 48.dp)
                        .background(if (selected) TrackColors.Foreground.copy(alpha = .13f) else Color.Transparent, RoundedCornerShape(25.dp))
                        .selectable(selected, role = Role.Tab) { test = false; tab = label },
                        contentAlignment = Alignment.Center) {
                        Text(label, TrackType.BodyMedium)
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f).imePadding(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (tab == "Apps" && testing) item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = if (lensOnRight) Alignment.CenterEnd else Alignment.CenterStart) {
                            Box(Modifier.fillMaxWidth(.76f).height(77.dp)
                                .studySurface(true, scene.width.toFloat(), scene.height.toFloat(), true, refract),
                                contentAlignment = Alignment.Center) {
                                Text("Refraction test", TrackType.BodyMedium)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MobileCommand(if (lensOnRight) "Move left" else "Move right", { lensOnRight = !lensOnRight })
                            MobileCommand(if (refract) "Refraction on" else "Refraction off", { refract = !refract })
                        }
                    }
                }
                if (tab == "Today") item {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        val session = running
                        if (session != null) {
                            Text(session.title, TrackType.Title)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Session timer · remaining", TrackType.Body, Modifier.weight(1f))
                                Remaining(session, boot)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                MobileCommand(if (session.pausedMs == null) "Pause" else "Resume", {
                                    persist(session.togglePause(SystemClock.elapsedRealtime(), boot))
                                }, enabled = ready && !saving, primary = true)
                                MobileCommand("End session", { persist(null, finish = true) }, enabled = ready && !saving)
                            }
                            running?.link?.let { link -> MobileCommand("Open lesson", { openLesson(link) }) }
                        } else {
                            Text(next?.title ?: "Ready when you are", TrackType.Title)
                            Text(next?.startAt(planNow)?.format(appointmentFormat) ?: "Start a timer or add something to study.", TrackType.Small)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                MobileCommand("Start $duration min", { start() }, enabled = ready && !saving, primary = true)
                                MobileCommand(if (duration == 25) "Switch to 50" else "Switch to 25", {
                                    duration = if (duration == 25) 50 else 25
                                    store.minutes = duration
                                })
                            }
                        }
                    }
                }
                report?.let { message -> item { Text(message, TrackType.Small) } }
                if (tab == "Today") {
                    item { StudyActivity(current.toLocalDate()) }
                    item {
                        Text("Recent sessions", TrackType.BodyMedium, Modifier.semantics { heading() })
                        if (ready && history.isEmpty()) Text("No sessions recorded on this phone.", TrackType.Small)
                    }
                    items(if (expanded) history else history.take(3)) { record ->
                        val date = java.time.Instant.ofEpochMilli(record.ended).atZone(current.zone)
                        val seconds = record.elapsed / 1000
                        Column {
                            Text(record.title, TrackType.Body)
                            val state = if (record.completed) "Completed" else "Ended"
                            Text("${date.format(appointmentFormat)} · $state · ${seconds / 60}m ${seconds % 60}s", TrackType.Small)
                        }
                    }
                    if (history.size > 3) item {
                        MobileCommand(if (expanded) "Show less" else "View history", { expanded = !expanded })
                    }
                    next?.let { planned -> item {
                        Text("Plan · ${planned.minutes} min", TrackType.BodyMedium)
                        Text("${planned.title} · ${planned.start.format(appointmentFormat)} IST", TrackType.Small)
                    } }
                    item {
                        Text(when (syncState) {
                            SyncState.Local -> "Saved on this phone · pairing is optional"
                            is SyncState.Failed -> "Offline · timers and plans stay on this phone"
                            else -> "Timer history stays on this phone"
                        }, TrackType.Small)
                    }
                }
                if (tab == "Apps") {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Pinned apps", TrackType.Title, Modifier.weight(1f).semantics { heading() })
                            MobileCommand("Choose apps", { search = ""; chooseApps = true })
                        }
                    }
                    item { MobileCommand("All apps", onOpenApps) }
                    val chosen = pins.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
                    if (chosen.isEmpty()) item { Text("Choose up to ten apps to keep here.", TrackType.Small) }
                    items(chosen.chunked(4)) { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { entry ->
                                StudyAppTile(app, entry, Modifier.weight(1f)) { onLaunchApp(entry) }
                            }
                            repeat(4 - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                if (tab == "Plan") {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Schedule", TrackType.Title, Modifier.weight(1f).semantics { heading() })
                            MobileCommand("Add session", { edit = "" }, enabled = sessions.size < 500)
                        }
                        Text("All times in India Standard Time.", TrackType.Small, Modifier.padding(vertical = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MobileCommand("Import plan", { importing = true }, enabled = sessions.size < 500)
                            MobileCommand(if (reminders) "Reminders on" else "Reminders off", {
                                reminders = !reminders
                                store.reminders = reminders
                            })
                        }
                        Text("Reminders appear here while Study is open.", TrackType.Small, Modifier.padding(top = 8.dp))
                        if (sessions.isEmpty()) Text("Nothing scheduled yet.", TrackType.Small, Modifier.padding(top = 8.dp))
                    }
                    items(sessions.sortedBy { it.start }, key = { it.id }) { session ->
                        Row(Modifier.fillMaxWidth().border(1.dp, hairline, RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button) { edit = session.id }.padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(session.title, TrackType.BodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${session.start.format(appointmentFormat)} · ${session.minutes} min", TrackType.Small)
                            }
                            Text("Edit", TrackType.Small)
                        }
                    }
                    item { planTasks() }
                }
                if (optical && tab == "Apps") item {
                    MobileCommand(if (test) "Done testing" else "Test the glass", {
                        test = !test
                        refract = true
                    })
                }
                item {
                    MobileCommand("Settings", onSettings)
                    if (optical && tab == "Apps") MobileCommand(if (glass) "Glass on" else "Glass off", {
                        glass = !glass
                        store.glass = glass
                    })
                }
            }
        }
    }
    if (importing) ImportStudyPlan({ importing = false }) { raw ->
        val result = runCatching { art.querencia.track.data.readStudyImport(raw) }.getOrNull()
        if (result.isNullOrEmpty()) "Add at least one title and ISO start time with its timezone."
        else {
            val updated = (sessions + result)
                .distinctBy { it.title.lowercase(java.util.Locale.ROOT) to it.start }.take(500)
            if (store.saveSessions(updated)) {
                report = "Imported ${updated.size - sessions.size} sessions"
                sessions = updated
                importing = false
                null
            } else "Couldn't save the imported plan."
        }
    }
    if (chooseApps) Dialog(onDismissRequest = { chooseApps = false }) {
        Column(Modifier.fillMaxWidth().heightIn(max = 580.dp)
            .background(TrackColors.Card, RoundedCornerShape(22.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Study apps · ${pins.size}/10", TrackType.Title, Modifier.semantics { heading() })
            StudyField("Find an app", search, { search = it.take(100) })
            LazyColumn(Modifier.weight(1f, fill = false)) {
                items(apps.filter { it.label.contains(search, ignoreCase = true) }, key = { it.packageName }) { entry ->
                    val selected = entry.packageName in pins
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(selected,
                        enabled = selected || pins.size < 10, role = Role.Checkbox, onValueChange = { on ->
                            val updated = if (on) pins + entry.packageName else pins - entry.packageName
                            if (!onSavePins(updated)) report = "Couldn't save your pinned apps."
                        }).padding(8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(18.dp).border(1.dp, TrackColors.MutedForeground, CircleShape)
                            .background(if (selected) TrackColors.Foreground else Color.Transparent, CircleShape))
                        Text(entry.label, TrackType.Body)
                    }
                }
            }
            MobileCommand("Done", { chooseApps = false }, primary = true)
        }
    }
    edit?.let { id ->
        Editor(sessions.firstOrNull { it.id == id }, planNow.toLocalDateTime(), { edit = null }, onSave = { session ->
            val updated = sessions.filterNot { it.id == session.id } + session
            if (store.saveSessions(updated)) { sessions = updated; edit = null; true } else false
        }, onDelete = {
            val updated = sessions.filterNot { it.id == id }
            if (store.saveSessions(updated)) { sessions = updated; edit = null; true } else false
        })
    }
}

@Composable
private fun StudyField(label: String, value: String, update: (String) -> Unit, number: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, TrackType.Small)
        BasicTextField(value, update, singleLine = true, textStyle = TrackType.Body.copy(color = TrackColors.Foreground),
            modifier = Modifier.fillMaxWidth().mobileInputLabel(label), cursorBrush = SolidColor(TrackColors.Foreground),
            keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
            decorationBox = { field ->
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).background(TrackColors.Muted, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp), contentAlignment = Alignment.CenterStart) { field() }
            })
    }
}

@Composable
private fun Editor(original: StudySession?, now: LocalDateTime, close: () -> Unit, onSave: (StudySession) -> Boolean, onDelete: () -> Boolean) {
    var title by rememberSaveable(original?.id) { mutableStateOf(original?.title.orEmpty()) }
    var start by rememberSaveable(original?.id) { mutableStateOf(
        (original?.start ?: now.plusMinutes(15)).format(entryFormat)) }
    var minutes by rememberSaveable(original?.id) { mutableStateOf((original?.minutes ?: 50).toString()) }
    var link by rememberSaveable(original?.id) { mutableStateOf(original?.link.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().background(TrackColors.Card, RoundedCornerShape(22.dp)).imePadding()
            .verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (original == null) "Add session" else "Edit session", TrackType.Title, Modifier.semantics { heading() })
            StudyField("Title", title, { title = it.take(100) })
            StudyField("Starts · YYYY-MM-DD HH:mm", start, { start = it.take(16) })
            StudyField("Length in minutes", minutes, { minutes = it.take(3) }, number = true)
            StudyField("Lesson link (optional)", link, { link = it.take(2000) })
            error?.let { Text(it, TrackType.Small) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MobileCommand("Save", {
                    val time = runCatching { LocalDateTime.parse(start.trim(), entryFormat) }.getOrNull()
                    val length = minutes.toIntOrNull()
                    val url = studyHttps(link)
                    error = when {
                        title.isBlank() -> "Add a title first."
                        time == null -> "Use a valid date and 24-hour time."
                        length == null || length !in 5..240 -> "Choose 5 to 240 minutes."
                        link.isNotBlank() && url == null -> "Use a valid HTTPS link."
                        onSave(StudySession(original?.id ?: UUID.randomUUID().toString(), title.trim(), time, length, url)) -> null
                        else -> "Couldn't save. Try again."
                    }
                }, primary = true)
                MobileCommand("Cancel", close)
            }
            if (original != null) MobileCommand("Delete session", { if (!onDelete()) error = "Couldn't delete this session." })
        }
    }
}
@Composable
private fun StudyAppTile(app: TrackApp, entry: AppEntry, modifier: Modifier, open: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .92f else 1f, label = "Study app press")
    Column(modifier = modifier.heightIn(min = 62.dp)
        .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = open)
        .semantics { contentDescription = "Open ${entry.label}" }
        .graphicsLayer { scaleX = scale; scaleY = scale },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppIcon(app.apps, entry.packageName, size = 49.dp, mono = app.prefs.monoIcons, label = entry.label)
        Text(entry.label, TrackType.Small.copy(textAlign = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ImportStudyPlan(close: () -> Unit, import: (String) -> String?) {
    var value by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().background(TrackColors.Card, RoundedCornerShape(22.dp))
            .imePadding().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Import a study plan", TrackType.Title)
            Text("Paste the preview's JSON array, or an object containing sessions.", TrackType.Small)
            BasicTextField(value, { value = it.take(262144) }, textStyle = TrackType.Body.copy(color = TrackColors.Foreground),
                modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 200.dp)
                    .background(TrackColors.Muted, RoundedCornerShape(10.dp)).padding(10.dp).mobileInputLabel("Schedule JSON"),
                cursorBrush = SolidColor(TrackColors.Foreground))
            error?.let { Text(it, TrackType.Small) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MobileCommand("Import", { error = import(value) }, enabled = value.isNotBlank(), primary = true)
                MobileCommand("Cancel", close)
            }
        }
    }
}
