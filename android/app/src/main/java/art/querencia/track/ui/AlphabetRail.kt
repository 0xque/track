package art.querencia.track.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
internal fun AlphabetRail(sections: List<AppSection>, list: LazyListState, modifier: Modifier) {
    if (sections.size < 2) return
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]
    val reduced = scale?.scaleFactor == 0f
    var dragging by remember(sections) { mutableStateOf(false) }
    var position by remember(sections) { mutableFloatStateOf(0f) }
    val amplitude by animateFloatAsState(if (dragging && !reduced) 1f else 0f,
        tween(if (dragging) 65 else 155), label = "Index bend")
    val current by remember(sections, list) {
        derivedStateOf { sections.indexOfLast { it.first <= list.firstVisibleItemIndex }.coerceAtLeast(0) }
    }
    val selected = if (dragging) position.roundToInt() else current
    fun jump(index: Int): Boolean {
        if (index !in sections.indices) return false
        list.requestScrollToItem(sections[index].first)
        return true
    }
    BoxWithConstraints(modifier.width(48.dp), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val cell = 21.dp * density.fontScale
        val height = minOf(maxHeight, maxOf(48.dp, cell * sections.size))
        val stride = kotlin.math.ceil(cell.value * sections.size / height.value.coerceAtLeast(1f)).toInt().coerceAtLeast(1)
        Column(Modifier.fillMaxWidth().height(height)
            .clearAndSetSemantics {
                contentDescription = "App index"
                stateDescription = sections[selected].label
                progressBarRangeInfo = ProgressBarRangeInfo(selected.toFloat(), 0f..sections.lastIndex.toFloat(), sections.size - 2)
                setProgress { jump(it.roundToInt()) }
                customActions = listOf(
                    CustomAccessibilityAction("Previous section") { jump(selected - 1) },
                    CustomAccessibilityAction("Next section") { jump(selected + 1) },
                )
            }
            .onKeyEvent {
                if (it.type != KeyEventType.KeyDown) false else when (it.key) {
                    Key.DirectionDown -> jump(selected + 1)
                    Key.DirectionUp -> jump(selected - 1)
                    else -> false
                }
            }.focusable()
            .pointerInput(sections, list) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var previous = -1
                    fun update(y: Float) {
                        position = railPosition(y, size.height, sections.size)
                        val index = position.roundToInt()
                        if (index != previous) jump(index)
                        previous = index
                    }
                    try {
                        dragging = true
                        down.consume()
                        update(down.position.y)
                        while (true) {
                            val change = awaitPointerEvent().changes.singleOrNull() ?: break
                            if (change.id != down.id || change.isConsumed) break
                            change.consume()
                            if (!change.pressed) break
                            update(change.position.y)
                        }
                    } finally {
                        dragging = false
                    }
                }
            }) {
            sections.forEachIndexed { i, section ->
                val highlight = i == selected
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (highlight || (i % stride == 0 && kotlin.math.abs(i - selected) >= stride)) {
                        Text(section.label, TrackType.Small.copy(fontSize = 12.sp, lineHeight = 15.sp,
                            color = if (highlight) TrackColors.Foreground else TrackColors.MutedForeground,
                            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal),
                            Modifier.wrapContentHeight(unbounded = true).graphicsLayer {
                                translationX = -18.dp.toPx() * amplitude * railBend(position - i)
                            }, maxLines = 1)
                    }
                }
            }
        }
    }
}
