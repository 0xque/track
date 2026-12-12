package art.querencia.track

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import art.querencia.track.data.AppEntry
import art.querencia.track.data.FocusGuard
import art.querencia.track.data.PulseStore
import art.querencia.track.data.PulseWorker
import art.querencia.track.data.SyncState
import art.querencia.track.data.ThemeMode
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real MainActivity + Rust/SQLite smoke checks. Run only on a disposable Android
 * installation, with -e trackDisposable true. No test sets a default Home role,
 * enables special access, bypasses system dialogs, or contacts a Track server.
 *
 * Repeat with the emulator at 360 dp, system font scale 2, animations disabled,
 * and light/dark system modes. Evidence PNGs are actual UIAutomation captures
 * under the app's external-files/smoke directory, never mock renderings.
 */
@RunWith(AndroidJUnit4::class)
class LauncherSmokeTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var app: TrackApp
    private lateinit var fixture: AppEntry
    private var scenario: ActivityScenario<MainActivity>? = null
    private val taskPrefix = "Launcher smoke ${SystemClock.uptimeMillis()}"

    @Before fun prepareDisposableInstallation() {
        check(InstrumentationRegistry.getArguments().getString("trackDisposable") == "true") {
            "These tests reset launcher preferences. Use only a disposable installation and pass -e trackDisposable true."
        }
        app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as TrackApp
        // Only this explicitly disposable installation is reset. Production
        // credentials can be changed only by the verified sync manager.
        check(app.getSharedPreferences("track", Context.MODE_PRIVATE).edit().clear().commit())
        app.prefs.welcomeSeen = false
        app.prefs.hidden = emptySet()
        app.prefs.dock = emptyList()
        app.prefs.monoIcons = true
        assertTrue(PulseStore(app).disable())
        PulseWorker.cancel(app)
        assertTrue(app.prefs.saveFocusGuard(FocusGuard()))
        val apps = runBlocking { app.apps.load() }
        fixture = apps.firstOrNull { it.packageName == "com.android.settings" }
            ?: apps.firstOrNull { candidate -> apps.count { it.label == candidate.label } == 1 }
            ?: error("Install a launchable fixture app before running launcher smoke checks.")
    }

    @After fun cleanup() {
        scenario?.close()
        if (::app.isInitialized) {
            app.engine.tasks(LocalDate.now().toString(), true)
                .filter { it.title.contains(taskPrefix) }
                .forEach { app.engine.deleteTask(it.id) }
        }
    }

    private fun launchAndExplore() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Explore Track without changing your Home app"))
        compose.onNodeWithContentDescription("Explore Track without changing your Home app").performClick()
        waitForHome()
    }

    private fun waitForHome() {
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasContentDescription("Open app drawer")).fetchSemanticsNodes().isNotEmpty()
        }
        // A real Activity recreation may restore the prior lazy-list scroll position.
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Time ", substring = true))
        compose.onNode(hasContentDescription("Time ", substring = true)).assertIsDisplayed()
    }

    private fun openDrawer() {
        compose.onNodeWithContentDescription("Open app drawer").performClick()
        compose.onNodeWithContentDescription("Search apps and tasks").assertIsDisplayed()
    }

    private fun search(text: String) {
        compose.onNodeWithContentDescription("Search apps and tasks").performTextReplacement(text)
    }

    private fun waitForTasks() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("TASKS").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForApp() {
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText(fixture.label) and hasClickAction() and !hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun back() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            ?: error("Android could not capture its rendered screen.")
        val label = InstrumentationRegistry.getArguments().getString("evidenceLabel", "default")
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
        val directory = File(app.getExternalFilesDir(null), "smoke/$label").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    @Test fun quietHomeAndTravelingIndex() {
        val prefs = app.getSharedPreferences("native_study_v1", Context.MODE_PRIVATE)
        val apps = runBlocking { app.apps.load() }.filter { !it.packageName.endsWith(".test") }
        val pins = apps.map { it.packageName }.distinct().take(6)
        val start = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata")).plusMinutes(15)
        val sample = """[{"id":"demo","title":"Reading","minutes":40,"start":"$start"}]"""
        check(prefs.edit().clear().putString("pins", pins.joinToString(",")).putString("sessions", sample).commit())
        app.prefs.welcomeSeen = true
        app.prefs.monoIcons = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText("Reading").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasContentDescription("Time ", substring = true)).assertIsDisplayed()
        compose.onNodeWithText("Reading").performScrollTo().assertIsDisplayed()
        SystemClock.sleep(800)
        capture("favorites")
        compose.onNodeWithText("Reading").performClick()
        compose.onNodeWithContentDescription("Start 25 min").performClick()
        compose.waitUntil(5000) { compose.onAllNodes(hasContentDescription("Pause")).fetchSemanticsNodes().isNotEmpty() }
        SystemClock.sleep(500)
        capture("study-detail")
        back()
        compose.onNode(hasContentDescription("Time ", substring = true)).assertIsDisplayed()
        compose.onNode(hasContentDescription("remaining", substring = true)).assertIsDisplayed()
        SystemClock.sleep(650)
        capture("running")
        val compact = InstrumentationRegistry.getArguments().getString("compact") == "true"

        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val recording = if (compact) null else automation.executeShellCommand("screenrecord --size 720x1280 --time-limit 14 /sdcard/rail.mp4")
        SystemClock.sleep(1100)
        openDrawer()
        val rail = compose.onNodeWithContentDescription("App index")
        rail.assertIsDisplayed()
        SystemClock.sleep(1400)
        capture("all-apps")
        val bounds = rail.fetchSemanticsNode().boundsInRoot
        val sections = art.querencia.track.ui.indexApps(runBlocking { app.apps.load() },
            app.resources.configuration.locales[0]).sections
        fun y(letter: String): Float {
            val i = sections.indexOfFirst { it.label == letter }
            check(i >= 0) { "Missing fixture $letter" }
            return bounds.top + bounds.height * (i + .5f) / sections.size
        }
        val startTime = SystemClock.uptimeMillis()
        fun touch(action: Int, y: Float) {
            val event = android.view.MotionEvent.obtain(startTime, SystemClock.uptimeMillis(), action,
                bounds.center.x, y, 0)
            event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
            check(automation.injectInputEvent(event, true))
            event.recycle()
        }
        val h = y("H")
        val t = y("T")
        touch(android.view.MotionEvent.ACTION_DOWN, h)
        SystemClock.sleep(400)
        for ((from, to) in listOf(h to t, t to h)) {
            for (step in 1..25) {
                touch(android.view.MotionEvent.ACTION_MOVE, from + (to - from) * step / 25f)
                SystemClock.sleep(24)
            }
            SystemClock.sleep(300)
            compose.onNodeWithText(if (to == t) "Timer fixture" else "Home fixture").assertIsDisplayed()
        }
        touch(android.view.MotionEvent.ACTION_UP, h)
        SystemClock.sleep(650)
        back()
        SystemClock.sleep(600)
        compose.onNodeWithText("Reading").performClick()
        compose.onNodeWithContentDescription("Pause").performClick()
        compose.waitUntil(5000) { compose.onAllNodes(hasContentDescription("Resume")).fetchSemanticsNodes().isNotEmpty() }
        scenario!!.recreate()
        compose.waitUntil(5000) { compose.onAllNodes(hasContentDescription("Resume")).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Resume").performClick()
        compose.waitUntil(5000) { compose.onAllNodes(hasContentDescription("Pause")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("End session").performClick()
        compose.waitUntil(5000) { prefs.contains("history") && !prefs.contains("run") }
        recording?.let { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use { pipe -> pipe.readBytes() } }
    }

    @Test fun firstRunStaysUnpairedAndDoesNotChangeHomeRole() {
        val homeBefore = holdsHomeRole(app)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        capture("welcome")
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Explore Track without changing your Home app"))
        compose.onNodeWithContentDescription("Explore Track without changing your Home app").performClick()
        waitForHome()
        capture("unpaired-home")
        compose.onNodeWithText("FAVORITES").performScrollTo().assertIsDisplayed()
        assertEquals(homeBefore, holdsHomeRole(app))
        assertEquals("", app.prefs.serverUrl)
        assertNull(app.prefs.token)
        assertTrue(runBlocking { app.sync.sync().isSuccess })
        assertEquals(SyncState.Local, app.sync.state.value)
        scenario!!.recreate()
        waitForHome()
        compose.onNodeWithText("Make room\nfor today.").assertDoesNotExist()
        openDrawer()
        capture("unpaired-drawer")
        compose.onNodeWithText("Close drawer").performClick()
        compose.onNodeWithContentDescription("Open app drawer").assertIsDisplayed()
        assertEquals(homeBefore, holdsHomeRole(app))
    }

    @Test fun selectedThemeCoversEverySurfaceAndSurvivesRecreationWithStatusHidden() {
        launchAndExplore()
        assertEquals("An existing or fresh installation starts dark", ThemeMode.Dark, app.prefs.theme)
        for (mode in listOf(ThemeMode.Dark, ThemeMode.Light, ThemeMode.System)) {
            compose.onNodeWithContentDescription("Settings").performScrollTo().performClick()
            val choice = "${mode.name} theme"
            compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription(choice))
            compose.onNodeWithContentDescription(choice).performClick().assertIsSelected()
            assertEquals(mode, app.prefs.theme)
            val systemDark = app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            val dark = mode == ThemeMode.Dark || (mode == ThemeMode.System && systemDark)
            val background = if (dark) 0x000000 else 0xFAFAF8
            val sheet = if (dark) 0x111111 else 0xFAFAF8
            assertRenderedSurface("${mode.name} Settings", background)
            assertStatusBarHidden()

            scenario!!.recreate()
            compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription(choice))
            compose.onNodeWithContentDescription(choice).assertIsSelected()
            assertEquals("The selected mode must survive Activity recreation", mode, app.prefs.theme)
            assertRenderedSurface("${mode.name} restored Settings", background)
            assertStatusBarHidden()
            capture("theme-${mode.storageKey}-settings")

            compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Back to Home"))
            compose.onNodeWithContentDescription("Back to Home").performClick()
            waitForHome()
            assertRenderedSurface("${mode.name} Home", background)
            assertStatusBarHidden()
            capture("theme-${mode.storageKey}-home")
            openDrawer()
            assertRenderedSurface("${mode.name} drawer", sheet)
            assertStatusBarHidden()
            capture("theme-${mode.storageKey}-drawer")
            compose.onNodeWithText("Close drawer").performClick()
            waitForHome()
        }
    }

    /** Sample rendered pixels in the blank side gutter, away from text, corners and system UI. */
    private fun assertRenderedSurface(surface: String, expectedRgb: Int) {
        var samples = emptyList<Int>()
        var matchingFrames = 0
        runCatching {
            compose.waitUntil(5_000) {
                // captureToImage waits for a real redraw; require two matching frames
                // so a just-selected theme cannot pass on an earlier compositor frame.
                val pixels = compose.onRoot().captureToImage().toPixelMap()
                val x = (pixels.width - 8f * app.resources.displayMetrics.density).toInt()
                    .coerceIn(0, pixels.width - 1)
                samples = listOf(0.4f, 0.55f, 0.7f).map { fraction ->
                    pixels[x, (pixels.height * fraction).toInt()].toArgb() and 0xFFFFFF
                }
                matchingFrames = if (samples.all { it == expectedRgb }) matchingFrames + 1 else 0
                matchingFrames >= 2
            }
        }.getOrElse {
            throw AssertionError("$surface should use #${expectedRgb.toString(16).padStart(6, '0')}; rendered samples were ${samples.map { color -> color.toString(16).padStart(6, '0') }}", it)
        }
    }

    private fun assertStatusBarHidden() {
        compose.waitForIdle()
        compose.waitUntil(5_000) {
            var hidden = false
            scenario!!.onActivity { activity ->
                hidden = ViewCompat.getRootWindowInsets(activity.window.decorView)
                    ?.isVisible(WindowInsetsCompat.Type.statusBars()) == false
            }
            hidden
        }
    }

    @Test fun offlineTaskSearchClearsAndCancelsSeparatelyAndGoChoosesTask() {
        launchAndExplore()
        val title = "${fixture.label} $taskPrefix"
        compose.onNodeWithContentDescription("Add task").performScrollTo().performClick()
        compose.onNodeWithContentDescription("New task name").performScrollTo().performTextInput(title)
        compose.onNodeWithContentDescription("Save new task").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            app.engine.tasks(LocalDate.now().toString(), false).any { it.title == title }
        }
        openDrawer()
        search(fixture.label)
        waitForTasks()
        capture("task-search")
        compose.onNodeWithContentDescription("Search apps and tasks").performImeAction()
        compose.onNodeWithContentDescription("Mark complete").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back to Home").performScrollTo().performClick()
        assertTrue(app.engine.tasks(LocalDate.now().toString(), false).any { it.title == title })

        openDrawer()
        search("no-result-$taskPrefix")
        compose.waitUntil(10_000) { compose.onAllNodesWithText("No matches").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("No matches").assertIsDisplayed()
        capture("no-results")
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithContentDescription("Search apps and tasks").assertTextEquals("").assertIsFocused()
        search(fixture.label)
        compose.onNodeWithText("Cancel search").performClick()
        compose.onNodeWithContentDescription("Search apps and tasks").assertDoesNotExist()
        openDrawer()
        compose.onNodeWithContentDescription("Search apps and tasks").assertTextEquals("")
        search(title)
        waitForTasks()
        compose.onNode(hasText(title) and hasClickAction() and !hasSetTextAction()).performClick()
        compose.onNodeWithContentDescription("Mark complete").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            app.engine.tasks(LocalDate.now().toString(), false).none { it.title == title }
        }
    }

    @Test fun appMenuBackAndHiddenFavoriteRestorationSurviveRecreation() {
        launchAndExplore()
        openDrawer()
        search(fixture.label)
        waitForApp()
        compose.onNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction()).performTouchInput { longClick() }
        compose.onNodeWithText("App info").assertIsDisplayed()
        capture("anchored-app-menu")
        back()
        compose.onNodeWithText("App info").assertDoesNotExist()
        compose.onNodeWithContentDescription("Search apps and tasks").assertIsDisplayed()
        compose.onNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction()).performTouchInput { longClick() }
        compose.onNodeWithText("Add to favorites").performScrollTo().performClick()
        assertTrue(fixture.packageName in app.prefs.dock.orEmpty())
        compose.onNodeWithText("Cancel search").performClick()
        scenario!!.recreate()
        waitForHome()
        waitForApp()
        compose.onNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction()).performScrollTo().performTouchInput { longClick() }
        compose.onNodeWithText("Hide from drawer").performScrollTo().performClick()
        assertTrue(fixture.packageName in app.prefs.hidden)
        scenario!!.recreate()
        waitForHome()
        compose.onNodeWithContentDescription("Settings").performScrollTo().performClick()
        compose.onNodeWithText("Hidden apps").performScrollTo().performClick()
        // At 200% text the preceding launcher-settings item is taller than the
        // viewport. Scroll the LazyColumn to the distinct restoration row.
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Show ${fixture.label} in the app drawer"))
        compose.onNodeWithContentDescription("Show ${fixture.label} in the app drawer").assertIsDisplayed()
        capture("settings-hidden-app")
        compose.onNodeWithContentDescription("Show ${fixture.label} in the app drawer").performClick()
        assertFalse(fixture.packageName in app.prefs.hidden)
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Back to Home"))
        compose.onNodeWithContentDescription("Back to Home").performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction())
        compose.onNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction()).assertIsDisplayed()
        assertEquals(listOf(fixture.packageName), app.prefs.dock)
    }

    @Test fun focusDurationRestoresAndOneTimeBypassKeepsItsDeadline() {
        launchAndExplore()
        compose.onNodeWithContentDescription("Settings").performScrollTo().performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Focus protection"))
        compose.onNodeWithText("Focus protection").performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction())
        compose.onNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction()).performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("15 minute focus session"))
        compose.onNodeWithContentDescription("15 minute focus session").performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Start 15 minute focus protection"))
        compose.onNodeWithContentDescription("Start 15 minute focus protection").performClick()
        compose.onNodeWithText("FOCUS IS ON").assertIsDisplayed()
        val initial = app.prefs.loadFocusGuard()
        assertTrue(initial.blocks(fixture.packageName, SystemClock.elapsedRealtime()))
        assertTrue(initial.remainingSeconds(SystemClock.elapsedRealtime()) in 1L..900L)
        scenario!!.recreate()
        waitForHome()
        assertEquals(initial.untilElapsedMs, app.prefs.loadFocusGuard().untilElapsedMs)
        capture("focus-session")
        openDrawer()
        search(fixture.label)
        waitForApp()
        compose.onNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction()).performClick()
        compose.onNodeWithContentDescription("Open once anyway").performScrollTo().assertIsDisplayed()
        capture("protected-app-confirmation")
        compose.onNodeWithContentDescription("Open once anyway").performClick()
        // Bring the same real launcher back; this does not request a Home role.
        app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        waitForHome()
        assertEquals(initial.untilElapsedMs, app.prefs.loadFocusGuard().untilElapsedMs)
        openDrawer()
        search(fixture.label)
        waitForApp()
        compose.onNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction()).performClick()
        compose.onNodeWithContentDescription("Open once anyway").assertIsDisplayed()
        compose.onNodeWithContentDescription("Return to focus").performScrollTo().performClick()
        compose.onNodeWithContentDescription("End focus").performScrollTo().performClick()
        assertFalse(app.prefs.loadFocusGuard().active(SystemClock.elapsedRealtime()))
        assertTrue(fixture.packageName in app.prefs.loadFocusGuard().packages)
    }

    @Test fun drawerFollowsTheHeldPointerAndCancellationReturnsHome() {
        launchAndExplore()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_TAB)
        compose.waitForIdle()
        assertTrue("A real keyboard event should focus a Home control", compose.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty())
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val handle = compose.onNodeWithContentDescription("Open app drawer").fetchSemanticsNode().boundsInRoot
        val start = handle.center - root.topLeft
        val firstDistance = root.height * 0.22f
        val additionalDistance = root.height * 0.12f

        // Leave this pointer down between calls so we can inspect a real partial gesture.
        compose.onRoot().performTouchInput {
            down(start)
            moveTo(start + Offset(0f, -firstDistance), delayMillis = 160)
        }
        val firstTop = compose.onNodeWithText("App drawer").fetchSemanticsNode().boundsInRoot.top
        assertTrue("A partial modal drawer must clear the previous Home focus", compose.onAllNodes(isFocused()).fetchSemanticsNodes().isEmpty())
        assertTrue("The drawer must still be partially open while held", firstTop > root.center.y)
        capture("drawer-partial-drag")
        compose.onRoot().performTouchInput {
            moveTo(start + Offset(0f, -firstDistance - additionalDistance), delayMillis = 160)
        }
        val secondTop = compose.onNodeWithText("App drawer").fetchSemanticsNode().boundsInRoot.top
        assertEquals("The sheet should move with the finger, before release", additionalDistance, firstTop - secondTop, 3f)
        compose.onRoot().performTouchInput { cancel() }
        compose.onNodeWithContentDescription("Open app drawer").assertIsDisplayed()
        compose.onNodeWithText("App drawer").assertDoesNotExist()
        capture("drawer-cancelled")
    }

    @Test fun favoritePointerCancelRollsBackAndDropAndMenuReorderPersist() {
        val installed = runBlocking { app.apps.load() }
        val second = installed.firstOrNull { candidate ->
            candidate.packageName != fixture.packageName && candidate.label != fixture.label &&
                installed.count { it.label == candidate.label } == 1
        } ?: error("Install two distinct launchable fixture apps for pointer reorder checks.")
        val original = listOf(fixture.packageName, second.packageName)
        app.prefs.dock = original
        launchAndExplore()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("FAVORITES"))
        waitForApp()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(second.label) and hasClickAction() and !hasSetTextAction())
        compose.onNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction()).assertIsDisplayed()
        compose.onNode(hasText(second.label) and hasClickAction() and !hasSetTextAction()).assertIsDisplayed()

        val density = app.resources.displayMetrics.density
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        // The warmed drawer remains in the unmerged implementation tree while
        // offscreen. Measure the visible Favorite, not its offscreen app label.
        fun favoriteLabel(label: String) = compose.onNode(
            hasText(label) and SemanticsMatcher("inside the Home viewport") { it.boundsInRoot.overlaps(root) },
            useUnmergedTree = true,
        )
        val firstRow = compose.onNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction()).fetchSemanticsNode().boundsInRoot
        val secondRow = compose.onNode(hasText(second.label) and hasClickAction() and !hasSetTextAction()).fetchSemanticsNode().boundsInRoot
        val firstTextTop = favoriteLabel(fixture.label).fetchSemanticsNode().boundsInRoot.top
        // The native grip is the 48 dp trailing sibling of this measured activation row.
        val start = Offset(firstRow.right + 24f * density, firstRow.center.y) - root.topLeft
        val touchSlop = android.view.ViewConfiguration.get(app).scaledTouchSlop.toFloat()
        val travel = secondRow.height * 0.85f + touchSlop
        val end = start + Offset(0f, travel)
        assertTrue("The measured grip must be inside the viewport", start.x < root.width && end.y < root.height)

        compose.onRoot().performTouchInput {
            down(start)
            moveTo(start + Offset(0f, travel / 2), delayMillis = 120)
            moveTo(end, delayMillis = 120)
        }
        val previewTop = favoriteLabel(fixture.label).fetchSemanticsNode().boundsInRoot.top
        assertTrue("The favorite row must follow the held grip", previewTop > firstTextTop + secondRow.height / 2)
        assertEquals("A preview must not write the saved order", original, app.prefs.dock)
        capture("favorites-drag-preview")
        compose.onRoot().performTouchInput { cancel() }
        assertEquals(original, app.prefs.dock)
        val restoredTop = favoriteLabel(fixture.label).fetchSemanticsNode().boundsInRoot.top
        assertEquals("Cancellation must restore the original row position", firstTextTop, restoredTop, 3f)
        capture("favorites-drag-cancelled")

        compose.onRoot().performTouchInput {
            down(start)
            moveTo(start + Offset(0f, travel / 2), delayMillis = 120)
            moveTo(end, delayMillis = 120)
            up()
        }
        assertEquals(original.reversed(), app.prefs.dock)
        scenario!!.recreate()
        waitForHome()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("FAVORITES"))
        waitForApp()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(fixture.label) and hasClickAction() and !hasSetTextAction())
        val secondAfter = favoriteLabel(second.label).fetchSemanticsNode().boundsInRoot.top
        val firstAfter = favoriteLabel(fixture.label).fetchSemanticsNode().boundsInRoot.top
        assertTrue("The dropped order must survive recreation", secondAfter < firstAfter)
        capture("favorites-drop-restored")

        // Exercise the existing accessible alternative through the real native popup.
        compose.onNode(hasText(second.label) and hasClickAction() and !hasSetTextAction()).performTouchInput { longClick() }
        compose.onNodeWithText("Move down").performScrollTo().performClick()
        assertEquals(original, app.prefs.dock)
    }

    private fun holdsHomeRole(context: Context): Boolean = if (Build.VERSION.SDK_INT >= 29) {
        context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME) == true
    } else {
        context.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY,
        )?.activityInfo?.packageName == context.packageName
    }
}
