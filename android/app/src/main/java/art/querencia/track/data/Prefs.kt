package art.querencia.track.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.edit

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("track", Context.MODE_PRIVATE)
    private val resolver = context.applicationContext.contentResolver

    val serverUrl: String
        get() = sp.getString("server", DEFAULT_SERVER) ?: DEFAULT_SERVER

    val token: String?
        get() = sp.getString("token", null)?.let(SecretStore::decrypt)

    /** Cache and pending edits keep their owner even when its credential is removed. */
    val boundServer: String
        get() = sp.getString("bound_server", null) ?: serverUrl

    /** Called under SyncManager's mutex only after an authenticated, valid snapshot. */
    internal fun saveConnection(connection: TrackConnection) {
        val previous = boundServer
        require(previous.isBlank() || TrackConnection.origin(previous) == connection.origin) {
            "This install's local data belongs to its existing server."
        }
        val encrypted = SecretStore.encrypt(connection.token)
        check(sp.edit().putString("server", connection.origin)
            .putString("bound_server", connection.origin).putString("token", encrypted).commit()) {
            "Couldn't save this connection."
        }
    }

    /** Disconnecting stops uploads; it never reassigns local rows or unsent edits. */
    internal fun disconnect() {
        val previous = boundServer
        val edit = sp.edit().remove("server").remove("token")
        if (previous.isNotBlank()) edit.putString("bound_server", previous)
        check(edit.commit()) { "Couldn't disconnect. Try again." }
    }

    /** Applies to the entire launcher and survives process/activity recreation. */
    var theme: ThemeMode
        get() = ThemeMode.fromStorageKey(sp.getString("theme", null))
        set(value) = sp.edit { putString("theme", value.storageKey) }

    /** Line-style (monochrome) icons instead of the app's coloured ones. */
    var monoIcons: Boolean
        get() = sp.getBoolean("mono", true)
        set(v) = sp.edit { putBoolean("mono", v) }

    /** Intro is optional and does not imply that Track holds Android's Home role. */
    var welcomeSeen: Boolean
        get() = sp.getBoolean("welcome_seen", false)
        set(v) = sp.edit { putBoolean("welcome_seen", v) }

    var hidden: Set<String>
        get() = sp.getStringSet("hidden", emptySet()) ?: emptySet()
        set(v) = sp.edit { putStringSet("hidden", v) }

    /** Ordered package names pinned to the dock. Null until the user customises it. */
    var dock: List<String>?
        get() = sp.getString("dock", null)?.split(',')?.filter { it.isNotBlank() }
        set(v) = sp.edit { if (v == null) remove("dock") else putString("dock", v.joinToString(",")) }

    /** Restore local protection without depending on a server, account, or wall clock. */
    fun loadFocusGuard(nowElapsedMs: Long = SystemClock.elapsedRealtime()): FocusGuard =
        FocusGuardSnapshot(
            packages = sp.getStringSet("focus_packages", emptySet()).orEmpty().toSet(),
            untilElapsedMs = sp.getLong("focus_until_elapsed", 0L),
            bootCount = sp.getInt("focus_boot_count", -1),
        ).restore(nowElapsedMs, bootCount())

    /** Persist selection and deadline atomically before reporting a successful change. */
    fun saveFocusGuard(guard: FocusGuard): Boolean = sp.edit()
        .putStringSet("focus_packages", guard.packages.toSet())
        .putLong("focus_until_elapsed", guard.untilElapsedMs)
        .putInt("focus_boot_count", bootCount())
        .commit()

    private fun bootCount(): Int = runCatching {
        Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    companion object {
        const val DEFAULT_SERVER = ""
    }
}
