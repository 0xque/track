package art.querencia.track.ui

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import art.querencia.track.data.AppEntry
import art.querencia.track.data.Prefs
import art.querencia.track.data.ThemeMode
import art.querencia.track.data.PulseStore
import art.querencia.track.data.PulseWorker
import art.querencia.track.data.UsageAccess
import art.querencia.track.data.SyncManager
import art.querencia.track.data.SyncReport
import art.querencia.track.ui.mobile.MobileCommand
import art.querencia.track.ui.mobile.mobileDecorativeHint
import art.querencia.track.ui.mobile.mobileInputLabel
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    prefs: Prefs,
    hiddenApps: List<AppEntry>,
    contentPadding: PaddingValues,
    onPairAndSync: suspend (String, String) -> Result<SyncReport>,
    onDisconnect: suspend () -> Result<Unit>,
    onUnhide: (AppEntry) -> Unit,
    mono: Boolean,
    onMono: (Boolean) -> Unit,
    theme: ThemeMode,
    onTheme: (ThemeMode) -> Unit,
    onClose: () -> Unit,
    protectedApps: Int = 0,
    focusActive: Boolean = false,
    onStartProtection: (Int) -> Unit = {},
    onStopProtection: () -> Unit = {},
    apps: List<AppEntry> = emptyList(),
    protectedPackages: Set<String> = emptySet(),
    onToggleProtection: (AppEntry) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var homeActive by remember { mutableStateOf(isTrackHome(context)) }
    var systemReducedMotion by remember { mutableStateOf(reducedSystemMotion(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                homeActive = isTrackHome(context)
                systemReducedMotion = reducedSystemMotion(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var notice by remember { mutableStateOf<String?>(null) }
    var hiddenExpanded by rememberSaveable { mutableStateOf(false) }
    var focusExpanded by rememberSaveable { mutableStateOf(false) }
    var pairExpanded by rememberSaveable { mutableStateOf(false) }
    var pulseExpanded by rememberSaveable { mutableStateOf(false) }
    var typeExpanded by rememberSaveable { mutableStateOf(false) }
    var duration by rememberSaveable { mutableIntStateOf(25) }
    var server by rememberSaveable { mutableStateOf(prefs.serverUrl) }
    // Credentials are never placed in saved instance state or prefilled in a text field.
    var token by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pulse = remember { PulseStore(context.applicationContext) }
    var pulseStatus by remember { mutableStateOf(pulse.status()) }
    var pulseServer by rememberSaveable { mutableStateOf(pulseStatus.server.ifBlank { prefs.serverUrl }) }
    var pulseToken by remember { mutableStateOf("") }
    var pulseNotice by remember { mutableStateOf<String?>(null) }
    val selectedCount = if (protectedPackages.isNotEmpty()) protectedPackages.size else protectedApps
    val selectableApps = remember(apps) { apps.distinctBy { it.packageName } }
    val backInteraction = remember { MutableInteractionSource() }
    val backFocused by backInteraction.collectIsFocusedAsState()

    LazyColumn(
        Modifier.fillMaxSize().background(TrackColors.Background).imePadding(),
        contentPadding = PaddingValues(
            start = 24.dp, end = 24.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(
                Modifier.size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (backFocused) Modifier.border(2.dp, TrackColors.Foreground, RoundedCornerShape(12.dp)) else Modifier)
                    .clickable(interactionSource = backInteraction, indication = null, role = Role.Button, onClick = onClose)
                    .semantics { contentDescription = "Back to Home" }
                    .padding(start = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) { BackIcon(TrackColors.Foreground) }
            Column(Modifier.padding(top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Settings", TrackType.Display.copy(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold), Modifier.semantics { heading() })
                Text("Make the launcher yours.", TrackType.Small)
            }
            notice?.let { StatusNotice(it) }
        }
        item(key = "appearance") {
            Column(Modifier.selectableGroup()) {
                SectionLabel("APPEARANCE")
                Text("One theme for Home, the drawer and Settings.", TrackType.Small, Modifier.padding(bottom = 8.dp))
                ThemeMode.entries.forEach { mode ->
                    ThemeChoice(mode, selected = theme == mode, onSelect = { onTheme(mode) })
                }
            }
        }
        item {
            SectionLabel("LAUNCHER")
            SettingRow(
                "Default Home app",
                if (homeActive) "Track is active" else "Choose Track or keep your current launcher",
                "Choose",
                onClick = { notice = openHomeSettings(context) },
            )
            Text(
                "To return to your previous launcher, open this same chooser and select it. You can explore Track without changing your Home app.",
                TrackType.Small,
                Modifier.padding(bottom = 12.dp),
            )
            Divider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 72.dp)
                    .toggleable(value = mono, role = Role.Switch, onValueChange = onMono)
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Monochrome app icons", TrackType.BodyMedium)
                    Text("Use one palette on Home and in search", TrackType.Small)
                }
                Text(if (mono) "On" else "Off", TrackType.BodyMedium)
            }
            Divider()
            SettingRow(
                "Hidden apps",
                when (hiddenApps.size) {
                    0 -> "No apps hidden from the drawer"
                    1 -> "1 app hidden from the drawer"
                    else -> "${hiddenApps.size} apps hidden from the drawer"
                },
                if (hiddenExpanded) "Close" else "Show",
                expanded = hiddenExpanded,
                onClick = { hiddenExpanded = !hiddenExpanded },
            )
        }
        if (hiddenExpanded) {
            if (hiddenApps.isEmpty()) item { Text("Long-press an app to hide it. Hidden favorites keep their place when restored.", TrackType.Small) }
            items(hiddenApps.distinctBy { it.packageName }, key = { "hidden-${it.packageName}" }) { app ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(app.label, TrackType.Body, Modifier.weight(1f))
                    MobileCommand("Show", { onUnhide(app) }, accessibilityLabel = "Show ${app.label} in the app drawer")
                }
            }
        }
        item {
            SectionLabel("MOTION AND FOCUS")
            SettingRow(
                "Reduce motion",
                "Follows your Android animation setting",
                if (systemReducedMotion) "Reduced" else "System",
                onClick = {
                    notice = if (runCatching {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }.isSuccess) null else "Open Android Settings, then Accessibility, to change animations."
                },
            )
            Divider()
            SettingRow(
                "Focus protection",
                if (focusActive) "Session active · $selectedCount ${if (selectedCount == 1) "app" else "apps"} selected" else "Choose which apps need a pause",
                if (focusExpanded) "Close" else "Choose",
                expanded = focusExpanded,
                onClick = { focusExpanded = !focusExpanded },
            )
        }
        if (focusExpanded) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Protection pauses selected apps when opened from Track. Android notifications and other launchers can still open them. You can open an app once without ending the session.", TrackType.Small)
                    if (focusActive) {
                        MobileCommand("End protection", onStopProtection, accessibilityLabel = "End the current focus protection session")
                    } else {
                        Text("Session duration", TrackType.BodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 25, 50).forEach { minutes ->
                                MobileCommand(
                                    "$minutes min", { duration = minutes },
                                    Modifier.weight(1f).semantics { selected = duration == minutes },
                                    accessibilityLabel = "$minutes minute focus session",
                                    primary = duration == minutes,
                                )
                            }
                        }
                        MobileCommand(
                            "Start focus", { onStartProtection(duration) },
                            accessibilityLabel = "Start $duration minute focus protection",
                            enabled = selectedCount > 0,
                            primary = true,
                        )
                        if (selectedCount == 0) Text("Choose at least one app below before starting.", TrackType.Small)
                    }
                    Text("Your selected apps and active session stay saved when Track restarts. A phone reboot ends the timer and keeps your selection.", TrackType.Small)
                }
            }
            items(selectableApps, key = { "protect-${it.packageName}" }) { app ->
                val checked = app.packageName in protectedPackages
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggleProtection(app) })
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(app.label, TrackType.Body, Modifier.weight(1f))
                    Text(if (checked) "Selected" else "Select", TrackType.Small)
                }
            }
        }
        item {
            SectionLabel("OPTIONAL")
            SettingRow(
                "Pair Track",
                "Sync with your own HTTPS server. Home works offline.",
                if (pairExpanded) "Close" else "Open",
                expanded = pairExpanded,
                onClick = { pairExpanded = !pairExpanded; if (!pairExpanded) token = "" },
            )
        }
        if (pairExpanded) item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Your local tasks will sync to this server. Use your own Track address and API token.", TrackType.Small)
                Field("Track server address", server, { server = it; status = null }, "https://your-track-server", enabled = !busy)
                Field("Track API token", token, { token = it; status = null }, if (prefs.token.isNullOrBlank()) "Paste your token" else "Saved securely · enter to replace", secret = true, enabled = !busy)
                MobileCommand(if (busy) "Syncing…" else "Save and sync", enabled = !busy, primary = true, onClick = {
                    busy = true
                    status = null
                    scope.launch {
                        try {
                            status = onPairAndSync(server, token).fold(
                                { report ->
                                    server = prefs.serverUrl
                                    token = ""
                                    "Connected. ${report.message}"
                                },
                                { error -> SyncManager.messageFor(error) },
                            )
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            status = "Couldn't save this connection. Try again."
                        } finally {
                            busy = false
                        }
                    }
                })
                MobileCommand("Use Track offline", enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            status = onDisconnect().fold(
                                {
                                    server = ""
                                    token = ""
                                    "Disconnected. Local tasks stay on this phone. Reconnect to the same server to sync them."
                                },
                                { error -> SyncManager.messageFor(error) },
                            )
                        } finally { busy = false }
                    }
                })
                status?.let { StatusNotice(it) }
            }
        }
        item {
            Divider()
            SettingRow("Pulse activity", "Optional Android usage intervals", if (pulseExpanded) "Close" else "Open", expanded = pulseExpanded) {
                pulseExpanded = !pulseExpanded
                if (!pulseExpanded) pulseToken = ""
            }
        }
        if (pulseExpanded) item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Only timestamps are sent; app names stay on this phone. Android may delay background jobs. Pulse uses a separate activity-only token.", TrackType.Small)
                Text(if (pulseStatus.enabled) "Enabled · ${pulseStatus.pending} queued · ${pulseStatus.dropped} dropped" else "Disabled", TrackType.BodyMedium)
                MobileCommand("Manage Android usage access", onClick = {
                    pulseNotice = if (runCatching { UsageAccess.openSettings(context) }.isSuccess) null else "Open Android Settings to manage Track's usage access."
                })
                if (!pulseStatus.enabled) {
                    Field("Pulse server", pulseServer, { pulseServer = it }, "https://your-track-server")
                    Field("Activity-only token", pulseToken, { pulseToken = it }, "Create activity:write token in Track", secret = true)
                    MobileCommand("Enable activity collection", primary = true, onClick = {
                        pulseNotice = when {
                            !UsageAccess.granted(context) -> "Grant usage access in Android Settings first."
                            httpsOrigin(pulseServer) == null -> "Use an HTTPS server address without a path or query."
                            !Regex("^trk_[A-Za-z0-9_-]{43}$").matches(pulseToken.trim()) -> "Use a dedicated activity:write token from Track."
                            else -> runCatching {
                                pulse.enable(pulseServer, pulseToken)
                                PulseWorker.schedule(context)
                                PulseWorker.syncNow(context)
                                pulseToken = ""
                                pulseStatus = pulse.status()
                                "Pulse enabled. Collection starts now."
                            }.getOrElse { "Couldn't enable Pulse. Check the settings and try again." }
                        }
                    })
                } else {
                    MobileCommand("Sync activity now", onClick = { PulseWorker.syncNow(context); pulseNotice = "Sync requested." })
                    MobileCommand("Disable and erase unsent activity", onClick = {
                        if (pulse.disable()) {
                            PulseWorker.cancel(context)
                            pulseStatus = pulse.status()
                            pulseToken = ""
                            pulseNotice = "Collection disabled. Uploaded records remain on your Track server."
                        } else pulseNotice = "Couldn't disable Pulse. Try again."
                    })
                }
                MobileCommand("Refresh Pulse status", onClick = {
                    pulseStatus = pulse.status()
                    pulseNotice = if (pulseStatus.enabled) "Pulse status refreshed." else "Pulse is disabled."
                })
                pulseNotice?.let { StatusNotice(it) }
            }
        }
        item {
            Divider()
            SettingRow("About type", "Inter · SIL Open Font License 1.1", if (typeExpanded) "Close" else "Read", expanded = typeExpanded) {
                typeExpanded = !typeExpanded
            }
            if (typeExpanded) {
                val noticeText = remember {
                    runCatching { context.assets.open("licenses/Inter-OFL.txt").bufferedReader().use { it.readText() } }
                        .getOrDefault("Inter is licensed under the SIL Open Font License 1.1. The full notice is included with Track's source in android/NOTICE.md.")
                }
                Text(noticeText, TrackType.Small, Modifier.padding(vertical = 12.dp))
            }
        }
    }
}

@Composable
private fun ThemeChoice(mode: ThemeMode, selected: Boolean, onSelect: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .selectable(selected = selected, interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onSelect)
            .border(if (focused) 2.dp else 0.dp, if (focused) TrackColors.Foreground else Color.Transparent, shape)
            .semantics { contentDescription = "${mode.name} theme" }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(22.dp).border(1.dp, TrackColors.Foreground, CircleShape).clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(12.dp).background(TrackColors.Foreground, CircleShape))
        }
        Text(mode.name, TrackType.BodyMedium, Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun SectionLabel(label: String) {
    Text(label, TrackType.Label, Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(TrackColors.Border))
}

@Composable
private fun SettingRow(
    title: String,
    detail: String,
    action: String,
    expanded: Boolean? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (expanded != null) stateDescription = if (expanded) "Expanded" else "Collapsed" }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, TrackType.BodyMedium)
            Text(detail, TrackType.Small)
        }
        Text(action, TrackType.Small)
    }
}

@Composable
private fun StatusNotice(message: String) {
    Text(message, TrackType.Small, Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(vertical = 8.dp))
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    secret: Boolean = false,
    enabled: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, TrackType.Small)
        val shape = RoundedCornerShape(12.dp)
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(300)) },
            enabled = enabled,
            singleLine = true,
            textStyle = TrackType.Body,
            cursorBrush = SolidColor(TrackColors.Foreground),
            keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Uri),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().mobileInputLabel(label),
            decorationBox = { input ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .clip(shape).border(1.dp, TrackColors.Border, shape)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) Text(hint, TrackType.Small, Modifier.mobileDecorativeHint())
                    input()
                }
            },
        )
    }
}

/** Uses the platform chooser; it never sets or clears a Home role itself. */
internal fun openHomeSettings(context: Context): String? =
    if (runCatching {
        context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess) null else "Open Android Settings → Apps → Default apps → Home app to choose a launcher."

private fun isTrackHome(context: Context): Boolean = runCatching {
    if (Build.VERSION.SDK_INT >= 29) {
        context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME) == true
    } else {
        context.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY,
        )?.activityInfo?.packageName == context.packageName
    }
}.getOrDefault(false)

private fun reducedSystemMotion(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

/** URL syntax validation only. Authenticated pairing remains the existing sync path. */
private fun httpsOrigin(value: String): String? = runCatching {
    val uri = URI(value.trim())
    if (uri.scheme != "https" || uri.host.isNullOrBlank() || uri.userInfo != null ||
        uri.rawQuery != null || uri.rawFragment != null ||
        !(uri.rawPath.isNullOrEmpty() || uri.rawPath == "/") ||
        uri.port !in -1..65535 || uri.port == 0
    ) null else "https://${uri.rawAuthority}"
}.getOrNull()
