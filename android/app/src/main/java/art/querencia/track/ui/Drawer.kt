package art.querencia.track.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import art.querencia.track.data.AppEntry
import art.querencia.track.data.AppsRepo
import art.querencia.track.ui.mobile.ShortcutPopup
import art.querencia.track.ui.mobile.shortcutMenuKey
import uniffi.track_core.TaskItem

private class Loaded(val bitmap: ImageBitmap?)

/**
 * An app icon in the chosen style. In line mode, apps without a themed-icon layer get an
 * outlined tile with their initial, so the list stays visually consistent.
 */
@Composable
fun AppIcon(
    repo: AppsRepo,
    packageName: String,
    size: androidx.compose.ui.unit.Dp = 52.dp,
    mono: Boolean = false,
    label: String = "",
    ink: Color = TrackColors.Foreground,
) {
    val loaded by produceState<Loaded?>(null, packageName, mono) {
        value = Loaded(if (mono) repo.monoIcon(packageName) else repo.icon(packageName))
    }
    Box(Modifier.size(size).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        val bitmap = loaded?.bitmap
        when {
            loaded == null -> {}
            bitmap != null -> Image(
                bitmap,
                contentDescription = null,
                modifier = Modifier.size(size),
                colorFilter = if (mono) ColorFilter.tint(ink) else null,
            )
            mono -> Box(
                Modifier.size(size * 0.86f).border(1.6.dp, ink, RoundedCornerShape(size * 0.28f)),
                contentAlignment = Alignment.Center,
            ) { Text(label.take(1).uppercase(), TrackType.Title.copy(fontSize = (size.value * 0.42f).sp, color = ink)) }
        }
    }
}

@Composable
internal fun AppDrawer(
    apps: List<AppEntry>,
    repo: AppsRepo,
    dock: List<String>,
    taskMatches: suspend (String) -> List<TaskItem>,
    active: Boolean,
    onHandlePositioned: (LayoutCoordinates) -> Unit,
    onClose: () -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onHide: (AppEntry) -> Unit,
    onToggleDock: (AppEntry) -> Unit,
    mono: Boolean,
    protectedApps: Set<String> = emptySet(),
    onToggleProtection: (AppEntry) -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val closeFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val fontScale = LocalDensity.current.fontScale
    fun cancelSearch() {
        query = ""
        focusManager.clearFocus()
        keyboard?.hide()
        onClose()
    }
    LaunchedEffect(active) {
        if (active) {
            closeFocus.requestFocus()
        } else {
            menuFor = null
        }
    }
    val matches = remember(apps, query) {
        if (query.isBlank()) apps
        else apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
            // Names that start with the query come first.
            .sortedByDescending { it.label.startsWith(query.trim(), ignoreCase = true) }
    }
    val tasks by produceState(emptyList<TaskItem>(), query) {
        value = emptyList()
        value = taskMatches(query.trim())
    }

    val accessibility = if (active) Modifier else Modifier.semantics { hideFromAccessibility() }
    Column(
        Modifier.fillMaxSize().then(accessibility)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .imePadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().onGloballyPositioned(onHandlePositioned)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "App drawer",
                TrackType.Title.copy(color = Color.Black),
                Modifier.weight(1f).semantics { heading() },
            )
            Row(
                Modifier.widthIn(max = 152.dp).heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color.Black, CircleShape)
                    .focusRequester(closeFocus)
                    .clickable(role = Role.Button, enabled = active, onClick = ::cancelSearch)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.width(16.dp).height(2.dp).background(Color.Black, CircleShape))
                Text(if (query.isEmpty()) "Close drawer" else "Cancel search", TrackType.Small.copy(color = Color.Black))
            }
        }
        Row(
            Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(TrackShapes.Radius))
                .background(Color(0xFFF0F0EE))
                .border(1.dp, Color(0xFFD9D9D5), RoundedCornerShape(TrackShapes.Radius))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SearchIcon(Color.Black)
            BasicTextField(
                value = query,
                onValueChange = { query = it.take(60) },
                enabled = active,
                singleLine = true,
                textStyle = TrackType.Body.copy(color = Color.Black),
                cursorBrush = SolidColor(Color.Black),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    tasks.firstOrNull()?.let(onOpenTask) ?: matches.firstOrNull()?.let(onLaunch)
                }),
                modifier = Modifier.weight(1f).focusRequester(searchFocus).semantics { contentDescription = "Search apps and tasks" },
                decorationBox = { input ->
                    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                "Search apps and tasks",
                                TrackType.Body.copy(color = Color.Black),
                                Modifier.clearAndSetSemantics {},
                            )
                        }
                        input()
                    }
                },
            )
            if (query.isNotEmpty()) {
                Box(
                    Modifier.size(48.dp).clickable(role = Role.Button, enabled = active) {
                        query = ""
                        searchFocus.requestFocus()
                        keyboard?.show()
                    }.semantics { contentDescription = "Clear search" },
                    contentAlignment = Alignment.Center,
                ) { Text("×", TrackType.Title.copy(color = Color.Black), Modifier.clearAndSetSemantics {}) }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(maxOf(76f, 48f + 20f * fontScale).dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = active,
        ) {
            if (tasks.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("TASKS", TrackType.Label.copy(color = Color.Black), Modifier.semantics { heading() })
                        tasks.forEach { task ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .clickable(enabled = active, role = Role.Button) { onOpenTask(task) }
                                    .padding(vertical = 8.dp),
                            ) { Text(task.title, TrackType.BodyMedium.copy(color = Color.Black)) }
                        }
                    }
                }
            }
            items(matches, key = { it.packageName + it.activity }) { app ->
                val openMenu = {
                    keyboard?.hide()
                    menuFor = app
                }
                val actions = if (active) {
                    Modifier.shortcutMenuKey(openMenu)
                        .pressable(onLongClick = openMenu, onLongClickLabel = "App shortcuts") { onLaunch(app) }
                } else {
                    Modifier
                }
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).then(actions)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box {
                        AppIcon(repo, app.packageName, mono = mono, label = app.label, ink = Color.Black)
                        if (active && menuFor == app) {
                            ShortcutPopup(
                                title = app.label,
                                actions = listOf(
                                    (if (app.packageName in dock) "Remove from favorites" else "Add to favorites") to { onToggleDock(app) },
                                    (if (app.packageName in protectedApps) "Remove from focus protection" else "Add to focus protection") to { onToggleProtection(app) },
                                    "Hide from drawer" to { onHide(app) },
                                    "App info" to { repo.appInfo(app.packageName) },
                                    "Uninstall" to { repo.uninstall(app.packageName) },
                                ),
                                dark = true,
                                onDismiss = { menuFor = null },
                            )
                        }
                    }
                    Text(app.label, TrackType.Small.copy(color = Color.Black, textAlign = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (matches.isEmpty() && tasks.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No matches", TrackType.Title.copy(color = Color.Black, textAlign = TextAlign.Center))
                        Text("Try a different app or task name.", TrackType.Small.copy(color = Color(0xFF595957), textAlign = TextAlign.Center))
                    }
                }
            }
        }
    }
}

@Composable
fun ActionSheet(title: String, actions: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit, detail: String? = null) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PaperSurface {
            val maxSheetHeight = (LocalConfiguration.current.screenHeightDp - 24).coerceAtLeast(120).dp
            Box(Modifier.fillMaxSize().pointerInput(onDismiss) { detectTapGestures { onDismiss() } }, contentAlignment = Alignment.BottomCenter) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = maxSheetHeight).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(TrackColors.Background)
                        .pointerInput(Unit) { detectTapGestures {} }
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(title, TrackType.Display, Modifier.semantics { heading() })
                    detail?.let { Text(it, TrackType.Body) }
                    actions.forEachIndexed { index, (label, action) ->
                        art.querencia.track.ui.mobile.MobileCommand(
                            label, { onDismiss(); action() }, Modifier.fillMaxWidth(), primary = index == 0,
                        )
                    }
                }
            }
        }
    }
}
