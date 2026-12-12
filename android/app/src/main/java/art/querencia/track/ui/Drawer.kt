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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.AbsoluteAlignment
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import art.querencia.track.data.AppIconResult
import art.querencia.track.data.AppsRepo
import art.querencia.track.ui.mobile.ShortcutPopup
import art.querencia.track.ui.mobile.shortcutMenuKey
import uniffi.track_core.TaskItem

/** Use authored keylines in line mode, with native themed and label fallbacks. */
@Composable
fun AppIcon(
    repo: AppsRepo,
    packageName: String,
    size: androidx.compose.ui.unit.Dp = 52.dp,
    mono: Boolean = false,
    label: String = "",
    ink: Color = TrackColors.Foreground,
    native: Boolean = false,
) {
    if (native) {
        val generation = repo.iconGeneration
        key(repo, packageName, mono, generation) {
            val icon by produceState(repo.cachedIcon(packageName, mono)?.bitmap to mono) {
                val themed = if (mono) repo.monoIcon(packageName) else null
                value = if (themed != null) themed to true else repo.icon(packageName) to false
            }
            Box(Modifier.size(size).clearAndSetSemantics {}) {
                icon.first?.let {
                    Image(it, contentDescription = null, modifier = Modifier.size(size),
                        colorFilter = if (icon.second) androidx.compose.ui.graphics.ColorFilter.tint(ink) else null)
                }
            }
        }
        return
    }
    val glyph = if (mono) launcherGlyphFor(packageName) else null
    if (glyph != null) {
        // A visible keyline needs no PackageManager call, coroutine or bitmap.
        LauncherMonoIcon(size = size, ink = ink, glyph = glyph)
        return
    }
    val generation = repo.iconGeneration
    key(repo, packageName, mono, generation) {
        val loaded by produceState<AppIconResult?>(repo.cachedIcon(packageName, mono)) {
            value = repo.loadIcon(packageName, mono)
        }
        val bitmap = loaded?.bitmap
        if (mono) {
            // Keep the plate stable while a platform-themed icon is loaded.
            LauncherMonoIcon(size = size, ink = ink, bitmap = bitmap, label = label)
        } else {
            Box(Modifier.size(size).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                bitmap?.let { Image(it, contentDescription = null, modifier = Modifier.size(size)) }
            }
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
    visible: Boolean = active,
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
    val locale = LocalConfiguration.current.locales[0]
    val index = remember(apps, locale) { indexApps(apps, locale) }
    val list = rememberLazyListState()
    var searching by remember { mutableStateOf(false) }
    val ink = TrackColors.Foreground
    val mutedInk = TrackColors.MutedForeground
    val fieldColor = TrackColors.Muted
    val borderColor = TrackColors.Border
    val appLabelStyle = TrackType.Body.copy(fontSize = 18.sp, color = ink)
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
    LaunchedEffect(visible) {
        if (!visible) {
            query = ""
            menuFor = null
            if (list.firstVisibleItemIndex != 0 || list.firstVisibleItemScrollOffset != 0) {
                list.scrollToItem(0)
            }
        }
    }
    val matches = remember(index, query) {
        if (query.isBlank()) index.apps
        else apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
            // Names that start with the query come first.
            .sortedByDescending { it.label.startsWith(query.trim(), ignoreCase = true) }
    }
    val tasks by produceState(emptyList<TaskItem>(), query) {
        value = emptyList()
        if (query.isNotBlank()) value = taskMatches(query.trim())
    }

    val accessibility = if (active) Modifier else Modifier.semantics { hideFromAccessibility() }
    Column(
        Modifier.fillMaxSize().then(if (TrackColors.isDark) Modifier.studyWallpaper(false) else Modifier).then(accessibility)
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
                TrackType.Title,
                Modifier.weight(1f).semantics { heading() },
            )
            Row(
                Modifier.widthIn(max = 152.dp).heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .border(1.dp, ink, CircleShape)
                    .focusRequester(closeFocus)
                    .clickable(role = Role.Button, enabled = active, onClick = ::cancelSearch)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.width(16.dp).height(2.dp).background(ink, CircleShape))
                Text(if (query.isEmpty()) "Close drawer" else "Cancel search", TrackType.Small.copy(color = ink))
            }
        }
        Row(
            Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(TrackShapes.Radius))
                .background(fieldColor)
                .border(1.dp, borderColor, RoundedCornerShape(TrackShapes.Radius))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SearchIcon(ink)
            BasicTextField(
                value = query,
                onValueChange = { query = it.take(60); list.requestScrollToItem(0) },
                enabled = active,
                singleLine = true,
                textStyle = TrackType.Body,
                cursorBrush = SolidColor(ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    tasks.firstOrNull()?.let(onOpenTask) ?: matches.firstOrNull()?.let(onLaunch)
                }),
                modifier = Modifier.weight(1f).focusRequester(searchFocus).onFocusChanged { searching = it.isFocused }.semantics { contentDescription = "Search apps and tasks" },
                decorationBox = { input ->
                    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                "Search apps and tasks",
                                TrackType.Body.copy(color = mutedInk),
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
                ) { Text("×", TrackType.Title, Modifier.clearAndSetSemantics {}) }
            }
        }

        fun androidx.compose.foundation.lazy.LazyListScope.appRows(matches: List<AppEntry>) {
            items(matches, key = { "app:${it.packageName}/${it.activity}" }, contentType = { "app" }) { app ->
                val openMenu = {
                    keyboard?.hide()
                    menuFor = app
                }
                val keys = if (active) Modifier.shortcutMenuKey(openMenu) else Modifier
                // Keep the interaction/animation nodes allocated while offscreen;
                // opening only changes their enabled flag, not every cell's tree.
                val actions = keys.pressable(enabled = active, onLongClick = openMenu, onLongClickLabel = "App shortcuts") { onLaunch(app) }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 58.dp).then(actions)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box {
                        AppIcon(repo, app.packageName, 28.dp, mono = mono, label = app.label, ink = ink, native = true)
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
                                onDismiss = { menuFor = null },
                            )
                        }
                    }
                    Text(app.label, appLabelStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val showRail = active && !searching && query.isEmpty() && tasks.isEmpty() && index.sections.size > 1
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tail = (maxHeight - 108.dp).coerceAtLeast(0.dp)
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(start = 24.dp, end = if (showRail) 72.dp else 24.dp, bottom = 16.dp),
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = active,
            ) {
                if (query.isEmpty() && tasks.isEmpty()) {
                    index.sections.forEachIndexed { i, section ->
                        item(key = "section:${section.label}") {
                            Text(section.label, TrackType.Small, Modifier.padding(vertical = 10.dp).semantics { heading() })
                        }
                        val end = index.sections.getOrNull(i + 1)?.first ?: matches.size
                        appRows(matches.subList(section.first, end))
                    }
                    if (matches.isNotEmpty()) item { Spacer(Modifier.height(tail)) }
                }
                if (tasks.isNotEmpty()) {
                    item(key = "task-results", contentType = "task-results") {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("TASKS", TrackType.Label, Modifier.semantics { heading() })
                            tasks.forEach { task ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .clickable(enabled = active, role = Role.Button) { onOpenTask(task) }
                                        .padding(vertical = 8.dp),
                                ) { Text(task.title, TrackType.BodyMedium) }
                            }
                        }
                    }
                }
                if (query.isNotEmpty() || tasks.isNotEmpty()) appRows(matches)
                if (matches.isEmpty() && tasks.isEmpty()) {
                    item(key = "no-results", contentType = "no-results") {
                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("No matches", TrackType.Title.copy(textAlign = TextAlign.Center))
                            Text("Try a different app or task name.", TrackType.Small.copy(textAlign = TextAlign.Center))
                        }
                    }
                }
            }
            if (showRail) AlphabetRail(index.sections.mapIndexed { i, section -> section.copy(first = section.first + i) },
                list, Modifier.align(AbsoluteAlignment.CenterRight)
                    .windowInsetsPadding(WindowInsets.systemGestures.only(WindowInsetsSides.Right)))
        }
    }
}

@Composable
fun ActionSheet(title: String, actions: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit, detail: String? = null) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val maxSheetHeight = (LocalConfiguration.current.screenHeightDp - 24).coerceAtLeast(120).dp
        Box(Modifier.fillMaxSize().pointerInput(onDismiss) { detectTapGestures { onDismiss() } }, contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = maxSheetHeight).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(TrackColors.Card)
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
