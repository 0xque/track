package art.querencia.track.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import art.querencia.track.data.AppEntry
import art.querencia.track.data.AppsRepo
import art.querencia.track.ui.mobile.FavoriteDrag
import art.querencia.track.ui.mobile.FavoritePreview
import art.querencia.track.ui.mobile.FavoriteSlot
import art.querencia.track.ui.mobile.ShortcutPopup
import art.querencia.track.ui.mobile.moveFavorite
import art.querencia.track.ui.mobile.shortcutMenuKey

@Composable
internal fun Favorites(
    entries: List<AppEntry>,
    repo: AppsRepo,
    mono: Boolean,
    enabled: Boolean,
    protectedApps: Set<String>,
    onLaunch: (AppEntry) -> Unit,
    onToggleProtection: (AppEntry) -> Unit,
    onToggleDock: (AppEntry) -> Unit,
    onHide: (AppEntry) -> Unit,
    onDrop: (original: List<String>, reordered: List<String>) -> Unit,
    compact: Boolean = false,
) {
    if (entries.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("FAVORITES", TrackType.Label, Modifier.semantics { heading() })
            Text("Long-press an app in the drawer to pin it here.", TrackType.Small)
        }
        return
    }

    val short = compact && androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 770
    val rowHeight = when {
        short -> 50.dp
        compact -> 58.dp
        else -> 48.dp
    }
    val order = entries.map { it.packageName }
    val heights = remember { mutableStateMapOf<String, Int>() }
    val canReorder = order.size > 1 && order.distinct().size == order.size
    var drag by remember(order, enabled) { mutableStateOf<FavoriteDrag?>(null) }
    var preview by remember(order, enabled) { mutableStateOf<FavoritePreview?>(null) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    val commit by rememberUpdatedState(onDrop)
    LaunchedEffect(order, enabled) {
        if (!enabled || order.none { it == menuFor }) menuFor = null
    }
    fun slots() = order.map { FavoriteSlot(it, heights[it] ?: 0) }

    Column(Modifier.padding(top = if (compact) 0.dp else 8.dp)) {
        if (!compact) Text("FAVORITES", TrackType.Label, Modifier.padding(bottom = 4.dp).semantics { heading() })
        entries.forEach { entry ->
            val pkg = entry.packageName
            key(pkg) {
                val moveActions = if (canReorder) {
                    listOf("Move up" to -1, "Move down" to 1).mapNotNull { (label, step) ->
                        moveFavorite(order, pkg, step)?.let { reordered -> label to { commit(order, reordered) } }
                    }
                } else {
                    emptyList()
                }
                val active = drag
                val current = preview
                val moving = active?.packageName == pkg
                val shift = if (active != null && current != null && !moving) active.neighborOffsetPx(pkg, current.order) else 0f
                val animatedShift by key(order) {
                    animateFloatAsState(
                        shift,
                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                        label = "favorite position",
                    )
                }
                val ink = if (moving) TrackColors.PrimaryForeground else TrackColors.Foreground
                Row(
                    Modifier.fillMaxWidth()
                        .onSizeChanged { heights[pkg] = it.height }
                        .zIndex(if (moving) 1f else 0f)
                        .graphicsLayer { translationY = if (moving) current?.draggedOffsetPx ?: 0f else animatedShift }
                        .background(if (moving) TrackColors.Primary else if (compact) androidx.compose.ui.graphics.Color.Transparent else TrackColors.Background, RoundedCornerShape(12.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val openMenu = { menuFor = pkg }
                    val input = if (enabled && active == null) {
                        Modifier.shortcutMenuKey(openMenu)
                            .pressable(onLongClick = openMenu, onLongClickLabel = "App shortcuts") { onLaunch(entry) }
                            .semantics {
                                customActions = moveActions.map { (label, action) ->
                                    CustomAccessibilityAction(label) {
                                        action()
                                        true
                                    }
                                }
                            }
                    } else {
                        Modifier
                    }
                    Row(
                        Modifier.weight(1f).heightIn(min = rowHeight).then(input)
                            .padding(vertical = if (short) 8.dp else 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 20.dp),
                    ) {
                        Box {
                            AppIcon(repo, pkg, if (compact) 28.dp else 32.dp, mono, entry.label, ink, native = compact)
                            if (enabled && menuFor == pkg) {
                                ShortcutPopup(
                                    title = entry.label,
                                    actions = listOf(
                                        "Remove from favorites" to { onToggleDock(entry) },
                                        (if (pkg in protectedApps) "Remove from focus protection" else "Add to focus protection") to { onToggleProtection(entry) },
                                        "Hide from drawer" to { onHide(entry) },
                                        "App info" to { repo.appInfo(pkg) },
                                        "Uninstall" to { repo.uninstall(pkg) },
                                    ) + moveActions,
                                    onDismiss = { menuFor = null },
                                )
                            }
                        }
                        Text(entry.label, if (compact) TrackType.Body.copy(fontSize = 18.sp) else TrackType.Title.copy(fontSize = 20.sp, color = ink))
                    }
                    if (canReorder && !compact) {
                        val handle = if (!enabled) Modifier else Modifier.pointerInput(order, pkg) {
                            var ownedDrag: FavoriteDrag? = null
                            var originalSlots = emptyList<FavoriteSlot>()
                            fun clearDrag() {
                                val owned = ownedDrag ?: return
                                owned.cancel()
                                if (drag === owned) {
                                    drag = null
                                    preview = null
                                }
                                ownedDrag = null
                            }
                            try {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        originalSlots = slots()
                                        if (drag == null && originalSlots.all { it.heightPx > 0 }) {
                                            ownedDrag = FavoriteDrag(originalSlots, pkg)
                                            drag = ownedDrag
                                        }
                                    },
                                    onVerticalDrag = { _, dy -> preview = ownedDrag?.moveBy(dy) ?: preview },
                                    onDragCancel = ::clearDrag,
                                    onDragEnd = {
                                        val reordered = ownedDrag?.takeIf { slots() == originalSlots }?.drop()
                                        clearDrag()
                                        if (reordered != null) commit(order, reordered)
                                    },
                                )
                            } finally {
                                clearDrag()
                            }
                        }
                        Box(Modifier.size(48.dp).then(handle), contentAlignment = Alignment.Center) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(2) { Box(Modifier.width(18.dp).height(2.dp).background(ink, CircleShape)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
