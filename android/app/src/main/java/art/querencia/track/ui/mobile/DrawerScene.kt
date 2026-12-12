package art.querencia.track.ui.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign
import art.querencia.track.ui.TrackColors

private class DrawerHandles {
    var viewport: LayoutCoordinates? = null
    var open: LayoutCoordinates? = null
    var close: LayoutCoordinates? = null

    fun anchorAt(point: Offset, target: DrawerAnchor, visible: Boolean): DrawerAnchor? {
        val handle = if (visible) close else open
        return target.takeIf { handle?.isAttached == true && handle.boundsInRoot().contains(point) }
    }
}

@Composable
internal fun DrawerScene(
    motion: DrawerMotion,
    enabled: Boolean,
    onOpen: () -> Unit,
    home: @Composable BoxScope.() -> Unit,
    drawer: @Composable ((LayoutCoordinates) -> Unit) -> Unit,
) {
    val handles = remember { DrawerHandles() }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val safeTop = WindowInsets.statusBars.union(WindowInsets.displayCutout).getTop(density)
    val systemGestures = WindowInsets.systemGestures
    val visible = motion.visible
    val target = motion.target
    val canvas = TrackColors.Background
    val sheet = TrackColors.Card
    val ink = TrackColors.Foreground
    val sheetShape = remember { RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    var wasOpen by remember { mutableStateOf(false) }
    var wasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(visible, target) {
        // A partial pointer drag is already modal even before its target changes.
        // Clear existing Home focus once on entry, not on the initial closed scene.
        if (visible && !wasVisible) focus.clearFocus(force = true)
        if ((target == DrawerAnchor.Closed && wasOpen) || (!visible && wasVisible)) {
            focus.clearFocus(force = true)
            keyboard?.hide()
        }
        wasOpen = target == DrawerAnchor.Open
        wasVisible = visible
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(if (visible) sheet else canvas).navigationBarsPadding().clipToBounds(),
    ) {
        val geometry = remember(constraints.maxHeight, safeTop, density.density) {
            DrawerGeometry(constraints.maxHeight.toFloat(), safeTop.toFloat(), density.density)
        }
        Box(
            Modifier.fillMaxSize().background(canvas)
                .onGloballyPositioned { handles.viewport = it }
                .drawerDrag(motion, geometry, handles, systemGestures, layoutDirection, enabled),
        ) {
            val homeInput = if (visible) {
                Modifier.semantics { hideFromAccessibility() }
                    .focusProperties { onEnter = { cancelFocusChange() } }
                    .focusGroup()
            } else {
                Modifier.focusGroup()
            }
            Box(
                Modifier.fillMaxSize().then(homeInput).graphicsLayer {
                    val progress = if (motion.reduceMotion) 0f else motion.progress
                    alpha = if (motion.reduceMotion) {
                        if (motion.progress >= 1f) 0f else 1f
                    } else (1f - motion.progress * 1.4f).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    scaleX = 1f - 0.04f * progress
                    scaleY = scaleX
                    translationY = -8.dp.toPx() * progress
                },
                content = home,
            )
            if (enabled && !visible) {
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .width(144.dp).height(56.dp)
                        .onGloballyPositioned { handles.open = it }
                        .clickable(indication = null, interactionSource = null, role = Role.Button, onClick = onOpen)
                        .semantics { contentDescription = "Open app drawer" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.width(40.dp).height(3.dp).background(ink, CircleShape))
                }
            }
            if (visible) {
                // The visible part of Home is display-only while the drawer is modal.
                Box(Modifier.matchParentSize().pointerInput(Unit) {
                    awaitEachGesture { awaitFirstDown(requireUnconsumed = false) }
                })
            }
            if (geometry.travelPx > 0f) {
                // Keep the lazy viewport, text layout and its bounded icon loads
                // warm while closed. Mounting the entire grid at touch slop puts
                // that work on the first moving frame. Only this layer's offset
                // reads progress; the offscreen sheet cannot receive input/focus.
                val hiddenInput = if (visible) Modifier else Modifier
                    .clearAndSetSemantics {}
                    .focusProperties { onEnter = { cancelFocusChange() } }
                    .focusGroup()
                Box(
                    Modifier.fillMaxWidth().height(with(density) { geometry.travelPx.toDp() })
                        .then(hiddenInput)
                        .graphicsLayer {
                            translationY = geometry.sheetTopPx(motion.progress)
                            shape = sheetShape
                            clip = true
                        }
                        .background(sheet),
                ) {
                    drawer { handles.close = it }
                }
            }
        }
    }
}

private fun Modifier.drawerDrag(
    motion: DrawerMotion,
    geometry: DrawerGeometry,
    handles: DrawerHandles,
    systemGestures: WindowInsets,
    layoutDirection: LayoutDirection,
    enabled: Boolean,
): Modifier = pointerInput(motion, geometry, enabled, systemGestures, layoutDirection) {
    if (!enabled || geometry.travelPx <= 0f) return@pointerInput
    // Track the finger in the stationary viewport while the header moves.
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val viewport = handles.viewport?.takeIf { it.isAttached } ?: return@awaitEachGesture
        val point = viewport.localToRoot(down.position)
        val origin = handles.anchorAt(point, motion.target, motion.visible) ?: return@awaitEachGesture
        val rootSize = viewport.findRootCoordinates().size
        if (point.x < systemGestures.getLeft(this@pointerInput, layoutDirection) ||
            point.x >= rootSize.width - systemGestures.getRight(this@pointerInput, layoutDirection) ||
            point.y >= rootSize.height - systemGestures.getBottom(this@pointerInput)
        ) return@awaitEachGesture

        val tracker = VelocityTracker().apply { addPointerInputChange(down) }
        var gesture: DrawerDrag? = null
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.singleOrNull()?.takeIf { it.id == down.id } ?: break
                if (change.isConsumed) break
                tracker.addPointerInputChange(change)
                if (!change.pressed) {
                    gesture?.let {
                        motion.dragBy(it, change.position.y - change.previousPosition.y)
                        motion.release(it, tracker.calculateVelocity().y)
                        change.consume()
                    }
                    break
                }

                val active = gesture
                if (active == null) {
                    val (dx, dy) = change.position - down.position
                    val slop = viewConfiguration.touchSlop
                    if (maxOf(abs(dx), abs(dy)) <= slop) continue
                    // A wrong-way drag on the button should cancel its tap.
                    change.consume()
                    if (!startsDrawerDrag(origin, dx, dy) || motion.target != origin) break
                    gesture = motion.beginDrag(origin, geometry).also {
                        motion.dragBy(it, dy - sign(dy) * slop)
                    }
                } else if (motion.dragBy(active, change.position.y - change.previousPosition.y)) {
                    change.consume()
                } else {
                    break
                }
            }
        } finally {
            gesture?.let(motion::cancel)
        }
    }
}
