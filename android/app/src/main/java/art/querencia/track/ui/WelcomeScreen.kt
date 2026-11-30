package art.querencia.track.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import art.querencia.track.R
import art.querencia.track.ui.mobile.MobileCommand

/** Optional introduction. Exploring never requests or changes the Android Home role. */
@Composable
internal fun WelcomeScreen(onExplore: () -> Unit) {
    val context = LocalContext.current
    var notice by remember { mutableStateOf<String?>(null) }
    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            Image(
                painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(88.dp),
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text("TRACK LAUNCHER", TrackType.Label.copy(color = Color.White))
                Text(
                    "Make room\nfor today.",
                    TrackType.Display.copy(fontSize = 52.sp, lineHeight = 56.sp, color = Color.White),
                    Modifier.semantics { heading() },
                )
                Text(
                    "Your clock, tasks and favorite apps. Everything else is one swipe away.",
                    TrackType.Body.copy(color = Color.White),
                )
                Text("No account or server required. Pair with your own Track server whenever you want.", TrackType.Small)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                WelcomeStep("01", "Choose Track as your Home app")
                WelcomeStep("02", "Pin the apps you reach for most")
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MobileCommand(
                    "Set up Track",
                    onClick = {
                        notice = openHomeSettings(context)
                        if (notice == null) onExplore()
                    },
                    modifier = Modifier.fillMaxWidth().clip(CircleShape),
                    accessibilityLabel = "Set up Track using Android's Home app chooser",
                    primary = true,
                )
                MobileCommand(
                    "Explore first", onExplore,
                    modifier = Modifier.fillMaxWidth().clip(CircleShape),
                    accessibilityLabel = "Explore Track without changing your Home app",
                )
                Text("You can switch back in Settings → Default Home app. Android asks you to choose; Track never changes your launcher automatically.", TrackType.Small)
                notice?.let {
                    Text(it, TrackType.Small, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep(number: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(TrackColors.Border))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(number, TrackType.Small)
            Text(description, TrackType.Body.copy(color = Color.White), Modifier.weight(1f))
        }
    }
}
