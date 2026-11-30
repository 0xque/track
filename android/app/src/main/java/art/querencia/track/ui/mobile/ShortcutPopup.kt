package art.querencia.track.ui.mobile

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import art.querencia.track.ui.Text
import art.querencia.track.ui.TrackType

internal fun Modifier.shortcutMenuKey(open: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val isShortcut = event.key == Key.Menu || (event.key == Key.F10 && event.isShiftPressed)
    if (isShortcut && event.type == KeyEventType.KeyUp) open()
    isShortcut
}

/** Place this in the same Box as the icon so the popup is anchored to that icon. */
@Composable
internal fun ShortcutPopup(
    title: String,
    actions: List<Pair<String, () -> Unit>>,
    dark: Boolean = false,
    onDismiss: () -> Unit,
) {
    val margin = with(LocalDensity.current) { 8.dp.roundToPx() }
    val position = remember(margin) { ShortcutPosition(margin) }
    val maxHeight = minOf(400.dp, (LocalConfiguration.current.screenHeightDp.dp - 16.dp).coerceAtLeast(1.dp))
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, excludeFromSystemGesture = false),
    ) {
        var entered by remember { mutableStateOf(false) }
        val firstAction = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            entered = true
            if (actions.isNotEmpty()) firstAction.requestFocus()
        }
        val progress by animateFloatAsState(
            targetValue = if (entered) 1f else 0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
            label = "app shortcuts",
        )
        val ink = if (dark) Color.White else Color.Black
        val paper = if (dark) Color.Black else Color.White
        val shape = RoundedCornerShape(20.dp)
        Column(
            Modifier.widthIn(min = 224.dp, max = 312.dp).heightIn(max = maxHeight)
                .graphicsLayer {
                    transformOrigin = position.origin
                    scaleX = 0.78f + 0.22f * progress
                    scaleY = 0.56f + 0.44f * progress
                    this.shape = shape
                    clip = true
                }
                .background(paper)
                .border(1.dp, ink, shape)
                .semantics { paneTitle = "$title shortcuts" }
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            Text(
                title,
                TrackType.Title.copy(color = ink),
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            )
            actions.forEachIndexed { index, (label, action) ->
                val interaction = remember { MutableInteractionSource() }
                val focused by interaction.collectIsFocusedAsState()
                Text(
                    label,
                    TrackType.Body.copy(color = if (focused) paper else ink),
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .then(if (index == 0) Modifier.focusRequester(firstAction) else Modifier)
                        .background(if (focused) ink else paper)
                        .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                            onDismiss()
                            action()
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

internal class ShortcutPosition(private val margin: Int) : PopupPositionProvider {
    var origin by mutableStateOf(TransformOrigin.Center)
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val width = popupContentSize.width
        val height = popupContentSize.height
        val maxX = (windowSize.width - margin - width).coerceAtLeast(0)
        val maxY = (windowSize.height - margin - height).coerceAtLeast(0)
        val x = (anchorBounds.center.x - width / 2).coerceIn(minOf(margin, maxX), maxX)
        val above = anchorBounds.top - margin - height
        val below = anchorBounds.bottom + margin
        val showAbove = above >= margin || (below > maxY && anchorBounds.top > windowSize.height - anchorBounds.bottom)
        val y = (if (showAbove) above else below).coerceIn(minOf(margin, maxY), maxY)
        val pivotY = if (showAbove) anchorBounds.top else anchorBounds.bottom
        origin = TransformOrigin(
            pivotFractionX = ((anchorBounds.center.x - x).toFloat() / width.coerceAtLeast(1)).coerceIn(0f, 1f),
            pivotFractionY = ((pivotY - y).toFloat() / height.coerceAtLeast(1)).coerceIn(0f, 1f),
        )
        return IntOffset(x, y)
    }
}
