package art.querencia.track.ui.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import art.querencia.track.ui.Text
import art.querencia.track.ui.TrackColors
import art.querencia.track.ui.TrackType
import art.querencia.track.ui.Wordmark

/** An editorial section title with a stable traversal landmark and space to wrap at large type. */
@Composable
internal fun MobileSectionHeading(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            title,
            TrackType.Title.copy(fontFamily = Wordmark, fontSize = 23.sp, lineHeight = 27.sp),
            Modifier.semantics { heading() },
        )
        Text(detail, TrackType.Small)
    }
}

/** A clearly labeled native command, separate from the text or item it affects. */
@Composable
internal fun MobileCommand(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accessibilityLabel: String = label,
    enabled: Boolean = true,
    primary: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)
    val background = if (primary && enabled) TrackColors.Ring else TrackColors.Muted
    val color = when {
        !enabled -> TrackColors.MutedForeground
        primary -> TrackColors.PrimaryForeground
        else -> TrackColors.Foreground
    }
    Box(
        modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, if (primary && enabled) background else TrackColors.Border, shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .drawWithContent {
                drawContent()
                if (focused) {
                    val inset = 4.dp.toPx()
                    drawRoundRect(color, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), CornerRadius(6.dp.toPx()), style = Stroke(2.dp.toPx()))
                }
            }
            .semantics { contentDescription = accessibilityLabel }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            TrackType.Small.copy(color = color, textAlign = TextAlign.Center),
            Modifier.clearAndSetSemantics {},
        )
    }
}


/** Labels a custom editor without re-exposing its decorative hint as a separate node. */
internal fun Modifier.mobileInputLabel(label: String): Modifier = semantics { contentDescription = label }

internal fun Modifier.mobileDecorativeHint(): Modifier = clearAndSetSemantics {}
