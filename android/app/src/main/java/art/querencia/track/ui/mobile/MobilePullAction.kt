package art.querencia.track.ui.mobile

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * A visible, keyboard- and TalkBack-operable button with an optional directional pull.
 * Only the control captures a vertical drag; adjacent scroll surfaces stay native.
 * The action fires on release, not when crossing the threshold, so a pull can be reversed.
 */
@Composable
internal fun MobilePullAction(
    direction: PullDirection,
    indicatorColor: Color,
    borderColor: Color,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit,
) {
    val action by rememberUpdatedState(onAction)
    var pullProgress by remember { mutableFloatStateOf(0f) }
    val fill by animateFloatAsState(
        targetValue = pullProgress,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "pull progress",
    )

    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .border(1.dp, borderColor, CircleShape)
            .pointerInput(direction) {
                val gesture = PullGesture(direction, 32.dp.toPx())
                detectVerticalDragGestures(
                    onDragStart = { gesture.cancel(); pullProgress = 0f },
                    onVerticalDrag = { _, delta -> pullProgress = gesture.move(delta) },
                    onDragCancel = { gesture.cancel(); pullProgress = 0f },
                    onDragEnd = {
                        pullProgress = 0f
                        if (gesture.release()) action()
                    },
                )
            }
            .clickable(role = Role.Button) { action() }
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.width(16.dp).height(3.dp).clip(CircleShape)
                .background(indicatorColor.copy(alpha = 0.52f + fill.coerceIn(0f, 1f) * 0.48f)),
        )
        label()
    }
}
