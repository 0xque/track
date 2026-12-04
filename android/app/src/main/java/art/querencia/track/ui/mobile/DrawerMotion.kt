package art.querencia.track.ui.mobile

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun rememberDrawerMotion(): DrawerMotion {
    val scope = rememberCoroutineScope()
    return remember(scope) { DrawerMotion(scope) }
}

internal class DrawerMotion(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set
    var target by mutableStateOf(DrawerAnchor.Closed)
        private set

    private var drag by mutableStateOf<DrawerDrag?>(null)
    private var settle: Job? = null
    // Composition and input ownership change only at visibility boundaries;
    // frame-by-frame progress is consumed by graphicsLayer in DrawerScene.
    val visible by derivedStateOf(structuralEqualityPolicy()) {
        target == DrawerAnchor.Open || drag != null || progress > 0f
    }
    val reduceMotion: Boolean
        get() = scope.coroutineContext[MotionDurationScale]?.scaleFactor == 0f

    fun beginDrag(origin: DrawerAnchor, geometry: DrawerGeometry): DrawerDrag {
        settle?.cancel()
        return DrawerDrag(origin, progress, geometry).also { drag = it }
    }

    fun dragBy(gesture: DrawerDrag, deltaY: Float): Boolean {
        if (drag !== gesture) return false
        gesture.move(deltaY)
        progress = gesture.progress
        return true
    }

    fun release(gesture: DrawerDrag, velocityY: Float) {
        if (drag === gesture) settleAt(gesture.release(velocityY), gesture.progressVelocity(velocityY))
    }

    fun cancel(gesture: DrawerDrag) {
        if (drag === gesture) settleAt(gesture.origin)
    }

    fun settleAt(anchor: DrawerAnchor, velocity: Float = 0f) {
        drag = null
        settle?.cancel()
        target = anchor
        if (reduceMotion || progress == anchor.progress) {
            progress = anchor.progress
            return
        }
        settle = scope.launch {
            val start = progress
            AnimationState(
                initialValue = start,
                initialVelocity = drawerSettleVelocity(start, anchor.progress, velocity),
            ).animateTo(
                targetValue = anchor.progress,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = DRAWER_SPRING_STIFFNESS,
                    visibilityThreshold = 0.001f,
                ),
            ) {
                progress = value.coerceIn(0f, 1f)
            }
            progress = anchor.progress
        }
    }
}
