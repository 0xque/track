package art.querencia.track

import android.content.BroadcastReceiver
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import art.querencia.track.data.AppEntry
import art.querencia.track.data.FocusGuard
import art.querencia.track.data.StudyStore
import art.querencia.track.data.ThemeMode
import art.querencia.track.ui.ActionSheet
import art.querencia.track.ui.AppDrawer
import art.querencia.track.ui.LauncherPlanTasks
import art.querencia.track.ui.StudyScreen
import art.querencia.track.ui.SettingsScreen
import art.querencia.track.ui.WelcomeScreen
import art.querencia.track.ui.TrackColors
import art.querencia.track.ui.Text
import art.querencia.track.ui.TrackType
import art.querencia.track.ui.TrackTheme
import art.querencia.track.ui.mobile.DrawerAnchor
import art.querencia.track.ui.mobile.DrawerScene
import art.querencia.track.ui.mobile.rememberDrawerMotion
import uniffi.track_core.TaskItem

class MainActivity : ComponentActivity() {
    private val vm: HomeViewModel by viewModels()
    private var packagesVersion by mutableIntStateOf(0)
    private var homePresses by mutableIntStateOf(0)

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            (application as TrackApp).apps.invalidateIcons()
            packagesVersion++
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val theme = (application as TrackApp).prefs.theme
        val systemDark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        setTheme(if (theme.isDark(systemDark)) R.style.Theme_Track else R.style.Theme_Track_Light)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        hideStatusBar()
        setContent { TrackRoot(vm, application as TrackApp, packagesVersion, homePresses) }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        androidx.core.content.ContextCompat.registerReceiver(
            this, packageReceiver, filter, androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
    }

    override fun onStop() {
        unregisterReceiver(packageReceiver)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        hideStatusBar()
        vm.refresh()
        vm.syncSoon()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusBar()
    }

    /** Keep Android navigation available; a deliberate edge swipe can reveal status temporarily. */
    private fun hideStatusBar() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    /** Pressing Home while already here returns to the home screen. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homePresses++
    }
}

@Composable
private fun TrackRoot(vm: HomeViewModel, app: TrackApp, packagesVersion: Int, homePresses: Int) {
    var theme by remember { mutableStateOf(app.prefs.theme) }
    TrackTheme(dark = theme.isDark(isSystemInDarkTheme())) {
        TrackContent(vm, app, packagesVersion, homePresses, theme) {
            app.prefs.theme = it
            theme = it
        }
    }
}

@Composable
private fun TrackContent(
    vm: HomeViewModel,
    app: TrackApp,
    packagesVersion: Int,
    homePresses: Int,
    theme: ThemeMode,
    onTheme: (ThemeMode) -> Unit,
) {
    val today by vm.today.collectAsStateWithLifecycle()
    val syncState by vm.syncState.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var hidden by remember { mutableStateOf(app.prefs.hidden) }
    val studyStore = remember { StudyStore(app) }
    var dockPins by remember { mutableStateOf(studyStore.savedPins() ?: app.prefs.dock) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var welcomeOpen by remember { mutableStateOf(!app.prefs.welcomeSeen) }
    val drawerMotion = rememberDrawerMotion()
    var mono by remember { mutableStateOf(app.prefs.monoIcons) }
    var focusGuard by remember { mutableStateOf(app.prefs.loadFocusGuard()) }
    var focusNow by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    var blockedLaunch by remember { mutableStateOf<AppEntry?>(null) }
    var selectedTask by remember { mutableStateOf<TaskItem?>(null) }
    var persistenceError by remember { mutableStateOf(false) }
    var pinProblem by remember { mutableStateOf<String?>(null) }
    val window = (LocalContext.current as? Activity)?.window
    val activity = LocalContext.current as? Activity
    val view = LocalView.current
    val dark = TrackColors.isDark
    val background = TrackColors.Background
    LaunchedEffect(window, view, dark, background) {
        activity?.setTheme(if (dark) R.style.Theme_Track else R.style.Theme_Track_Light)
        window?.let {
            it.setBackgroundDrawable(ColorDrawable(background.toArgb()))
            if (android.os.Build.VERSION.SDK_INT >= 29) it.isNavigationBarContrastEnforced = false
            WindowCompat.getInsetsController(it, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.statusBars())
            }
        }
    }
    fun saveFocus(guard: FocusGuard): Boolean {
        if (app.prefs.saveFocusGuard(guard)) {
            focusGuard = guard
            focusNow = SystemClock.elapsedRealtime()
            return true
        }
        persistenceError = true
        return false
    }
    fun explore() { app.prefs.welcomeSeen = true; welcomeOpen = false }
    LaunchedEffect(focusGuard.untilElapsedMs) {
        focusNow = SystemClock.elapsedRealtime()
        while (focusGuard.active(focusNow)) {
            kotlinx.coroutines.delay(1000)
            focusNow = SystemClock.elapsedRealtime()
        }
    }
    fun launch(entry: AppEntry) {
        if (focusGuard.blocks(entry.packageName, SystemClock.elapsedRealtime())) blockedLaunch = entry
        else app.apps.launch(entry)
    }

    LaunchedEffect(packagesVersion) { apps = app.apps.load() }
    LaunchedEffect(homePresses) {
        if (homePresses == 0) return@LaunchedEffect
        settingsOpen = false
        blockedLaunch = null
        selectedTask = null
        drawerMotion.settleAt(DrawerAnchor.Closed)
    }
    BackHandler {
        if (welcomeOpen) explore()
        settingsOpen = false
        drawerMotion.settleAt(DrawerAnchor.Closed)
    }

    val visible = remember(apps, hidden) { apps.filter { it.packageName !in hidden } }
    val defaultDock = remember(apps) { if (apps.isEmpty()) emptyList() else app.apps.defaultDock(apps) }
    val dock = dockPins ?: defaultDock
    val hiddenApps = remember(apps, hidden) { apps.filter { it.packageName in hidden } }

    fun saveDock(list: List<String>): Boolean {
        if (list.size > 10 || !studyStore.savePins(list)) return false
        dockPins = list
        return true
    }
    fun toggleDock(entry: AppEntry) {
        val pkg = entry.packageName
        val updated = if (pkg in dock) dock - pkg else dock + pkg
        if (updated.size > 10) pinProblem = "Track Home has room for ten pinned apps."
        else if (!saveDock(updated)) pinProblem = "Your previous pinned apps are still in place."
    }
    fun toggleProtection(entry: AppEntry) {
        saveFocus(focusGuard.toggle(entry.packageName))
    }
    fun hideApp(entry: AppEntry) {
        hidden = hidden + entry.packageName
        app.prefs.hidden = hidden
    }

    // The status bar is hidden. Retain the physical camera cutout inset without
    // moving content whenever Android's transient status strip is revealed.
    val safeTop = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxSize().background(TrackColors.Background)) {
        if (!settingsOpen && !welcomeOpen) DrawerScene(
            motion = drawerMotion,
            enabled = !settingsOpen,
            onOpen = { drawerMotion.settleAt(DrawerAnchor.Open) },
            home = {
                StudyScreen(
                    app = app,
                    apps = visible.distinctBy { it.packageName },
                    pins = dock,
                    syncState = syncState,
                    favorites = {
                        val entries = dock.mapNotNull { pkg -> visible.firstOrNull { it.packageName == pkg } }
                        art.querencia.track.ui.Favorites(
                            entries, app.apps, mono, !drawerMotion.visible, focusGuard.packages,
                            ::launch, ::toggleProtection, ::toggleDock, ::hideApp,
                            onDrop = { original, reordered ->
                                val moved = reordered.iterator()
                                if (!saveDock(dock.map { if (it in original) moved.next() else it }))
                                    pinProblem = "Couldn't reorder favorites."
                            }, compact = true,
                        )
                    },
                    onSavePins = ::saveDock,
                    onLaunchApp = ::launch,
                    onOpenApps = { drawerMotion.settleAt(DrawerAnchor.Open) },
                    onSettings = { settingsOpen = true },
                    homePresses = homePresses,
                    drawerVisible = drawerMotion.visible,
                    planTasks = {
                        LauncherPlanTasks(
                            today = today,
                            syncState = syncState,
                            onToggleTask = { t -> vm.change { e, _ -> e.setTaskStatus(t.id, "Done") } },
                            onAddTask = { title -> vm.change { e, _ -> e.addTask(title, "Medium", null, null) } },
                            onToggleHabit = { h -> vm.change { e, date -> e.toggleHabit(h.id, date) } },
                        )
                    },
                )
                message?.let {
                    LaunchedEffect(it) {
                        kotlinx.coroutines.delay(3500)
                        vm.clearMessage()
                    }
                    Text(
                        it,
                        TrackType.BodyMedium.copy(color = TrackColors.PrimaryForeground),
                        Modifier.align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 8.dp)
                            .background(TrackColors.Destructive, RoundedCornerShape(4.dp))
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            },
            drawer = { positionHandle ->
                AppDrawer(
                    apps = visible,
                    repo = app.apps,
                    dock = dock,
                    taskMatches = vm::searchTasks,
                    active = drawerMotion.target == DrawerAnchor.Open,
                    visible = drawerMotion.visible,
                    onHandlePositioned = positionHandle,
                    onClose = { drawerMotion.settleAt(DrawerAnchor.Closed) },
                    onLaunch = {
                        drawerMotion.settleAt(DrawerAnchor.Closed)
                        launch(it)
                    },
                    onOpenTask = {
                        drawerMotion.settleAt(DrawerAnchor.Closed)
                        selectedTask = it
                    },
                    protectedApps = focusGuard.packages,
                    onToggleProtection = ::toggleProtection,
                    onHide = ::hideApp,
                    onToggleDock = ::toggleDock,
                    mono = mono,
                )
            },
        )
        AnimatedVisibility(
            visible = settingsOpen,
            enter = slideInVertically { it / 3 } + fadeIn(),
            exit = slideOutVertically { it / 3 } + fadeOut(),
        ) {
            SettingsScreen(
                prefs = app.prefs,
                hiddenApps = hiddenApps,
                contentPadding = PaddingValues(top = safeTop + 16.dp, bottom = 24.dp),
                onPairAndSync = vm::pairAndSync,
                onDisconnect = vm::disconnect,
                onUnhide = { a -> hidden = hidden - a.packageName; app.prefs.hidden = hidden },
                mono = mono,
                onMono = { mono = it; app.prefs.monoIcons = it },
                theme = theme,
                onTheme = onTheme,
                protectedApps = focusGuard.packages.size,
                apps = apps,
                protectedPackages = focusGuard.packages,
                onToggleProtection = ::toggleProtection,
                focusActive = focusGuard.active(focusNow),
                onStartProtection = { minutes ->
                    if (saveFocus(focusGuard.start(minutes, SystemClock.elapsedRealtime()))) settingsOpen = false
                },
                onStopProtection = { saveFocus(focusGuard.stop()) },
                onClose = { settingsOpen = false },
            )
        }
        if (welcomeOpen) WelcomeScreen(onExplore = ::explore)
    }

    blockedLaunch?.let { entry ->
        ActionSheet(
            title = entry.label + " can wait.",
            detail = "${(focusGuard.remainingSeconds(focusNow) + 59) / 60} min left. Open once keeps your focus session running.",
            actions = listOf(
                "Return to focus" to {},
                "Open once anyway" to { app.apps.launch(entry) },
                "End protection and open" to { if (saveFocus(focusGuard.stop())) app.apps.launch(entry) },
            ),
            onDismiss = { blockedLaunch = null },
        )
    }
    selectedTask?.let { task ->
        ActionSheet(
            title = task.title,
            detail = listOfNotNull(task.due?.let { "Due $it" }, task.priority).joinToString(" · "),
            actions = listOf(
                "Mark complete" to { vm.change { e, _ -> e.setTaskStatus(task.id, "Done") } },
                "Back to Home" to {},
            ),
            onDismiss = { selectedTask = null },
        )
    }
    pinProblem?.let { issue ->
        ActionSheet(title = "Couldn’t pin app", detail = issue,
            actions = listOf("OK" to {}), onDismiss = { pinProblem = null })
    }
    if (persistenceError) ActionSheet(
        title = "Couldn’t save focus settings",
        detail = "Please try again. Your previous settings are still in place.",
        actions = listOf("OK" to {}),
        onDismiss = { persistenceError = false },
    )
}
