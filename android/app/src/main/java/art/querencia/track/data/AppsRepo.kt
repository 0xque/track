package art.querencia.track.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext

data class AppEntry(val packageName: String, val activity: String, val label: String)

internal data class AppIconResult(val bitmap: ImageBitmap?)
private data class IconKey(val packageName: String, val monochrome: Boolean)

/** Lists launchable apps and loads their icons on demand, with a small cache. */
class AppsRepo(private val context: Context) {
    private val pm: PackageManager = context.packageManager
    // Raster work is bounded rather than launching one IO worker per grid cell.
    // This scope belongs to the process-wide repository, not an individual cell.
    private val iconScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(2))
    // At most ~10 MiB of 144 px ARGB images across both styles; null results also
    // take an entry, so apps without a themed layer do not cause repeated loads.
    private val icons = IconRequestCache<IconKey, AppIconResult>(128, iconScope)
    var iconGeneration by mutableIntStateOf(0)
        private set

    /** Called for package broadcasts; old in-flight work cannot refill this cache. */
    fun invalidateIcons() {
        icons.clear()
        iconGeneration++
    }

    internal fun cachedIcon(packageName: String, monochrome: Boolean): AppIconResult? =
        icons.peek(IconKey(packageName, monochrome))

    internal suspend fun loadIcon(packageName: String, monochrome: Boolean): AppIconResult =
        icons.get(IconKey(packageName, monochrome)) {
            AppIconResult(runCatching {
                val bitmap = if (monochrome) {
                    if (Build.VERSION.SDK_INT < 33) return@runCatching null
                    val layer = (pm.getApplicationIcon(packageName) as? AdaptiveIconDrawable)?.monochrome
                        ?: return@runCatching null
                    // Crop the adaptive layer's 108 dp bounds to its visible 72 dp.
                    val size = ICON_SIZE_PX
                    layer.mutate().apply {
                        setTint(Color.WHITE)
                        setTintMode(PorterDuff.Mode.SRC_IN)
                        setBounds(-size / 4, -size / 4, size + size / 4, size + size / 4)
                    }
                    Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                        .also { layer.draw(Canvas(it)) }
                } else {
                    pm.getApplicationIcon(packageName).toBitmap(ICON_SIZE_PX, ICON_SIZE_PX)
                }
                // Prepare texture upload while loading, before the next moving
                // drawer frame first asks the renderer to display this bitmap.
                bitmap.prepareToDraw()
                bitmap.asImageBitmap()
            }.getOrNull())
        }

    suspend fun load(): List<AppEntry> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .map { it.toEntry() }
            .sortedBy { it.label.lowercase() }
    }

    private fun ResolveInfo.toEntry() = AppEntry(
        packageName = activityInfo.packageName,
        activity = activityInfo.name,
        label = loadLabel(pm).toString(),
    )

    /**
     * The app's themed-icon layer drawn in white, for the line-icon look. Null when the
     * app doesn't ship one (or below Android 13); the UI then draws an outlined tile.
     */
    suspend fun monoIcon(packageName: String): ImageBitmap? = loadIcon(packageName, true).bitmap

    suspend fun icon(packageName: String): ImageBitmap? = loadIcon(packageName, false).bitmap

    fun launch(app: AppEntry) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(app.packageName, app.activity)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { context.startActivity(intent) }
    }

    fun appInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun uninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /** Sensible dock defaults: dialer, messages, browser, camera, when installed. */
    fun defaultDock(all: List<AppEntry>): List<String> {
        val wanted = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),
        )
        val known = all.map { it.packageName }.toSet()
        return wanted.mapNotNull { pm.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }
            .filter { it in known }
            .distinct()
    }

    private companion object { const val ICON_SIZE_PX = 144 }
}
