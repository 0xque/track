package art.querencia.track.data

import android.content.Context
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZonedDateTime

internal data class StudySession(
    val id: String, val title: String, val start: LocalDateTime, val minutes: Int, val link: String?,
) {
    fun startAt(now: ZonedDateTime) = start.atZone(now.zone)
    fun endAt(now: ZonedDateTime) = startAt(now).plusMinutes(minutes.toLong())
}

internal fun studyNext(entries: List<StudySession>, now: ZonedDateTime): StudySession? =
    entries.filter { it.endAt(now).isAfter(now) }.minWithOrNull(
        compareBy<StudySession> { it.startAt(now).isAfter(now) }
            .thenBy { Duration.between(now, it.startAt(now)).abs() },
    )

internal fun studyHttps(value: String): String? = runCatching {
    val input = value.trim()
    if (input.length > 2000 || input.any { it.isWhitespace() || it.isISOControl() || it.code == 92 }) return null
    val uri = URI(input)
    input.takeIf { uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() && uri.rawUserInfo == null }
}.getOrNull()

internal data class StudyRun(
    val title: String, val deadline: Long, val boot: Int, val link: String? = null, val started: Long = 0, val pausedMs: Long? = null,
    val durationMs: Long = (deadline - started).coerceIn(0L, 3_000_000L),
) {
    fun trusted(now: Long, currentBoot: Int) = boot >= 0 && boot == currentBoot && now >= started

    fun record(now: Long, currentBoot: Int, wallMs: Long): StudyRecord? {
        if (!trusted(now, currentBoot)) return null
        val remaining = remainingMs(now, currentBoot)
        val finished = remaining == 0L
        val ended = if (finished) wallMs - (now - deadline).coerceAtLeast(0) else wallMs
        return StudyRecord(title, ended, (durationMs - remaining).coerceIn(0, durationMs), finished)
    }

    fun remainingMs(now: Long, currentBoot: Int): Long =
        if (!trusted(now, currentBoot)) 0
        else (pausedMs ?: (deadline - now)).coerceIn(0L, 3_000_000L)
    fun remainingSeconds(now: Long, currentBoot: Int): Long = (remainingMs(now, currentBoot) + 999) / 1000
    fun togglePause(now: Long, currentBoot: Int): StudyRun {
        val left = remainingMs(now, currentBoot)
        if (left == 0L) return this
        return if (pausedMs != null) copy(deadline = now + left, pausedMs = null)
        else copy(pausedMs = left)
    }
}

internal data class StudyRecord(val title: String, val ended: Long, val elapsed: Long, val completed: Boolean)

internal class StudyStore(context: Context) {
    private val prefs = context.getSharedPreferences("native_study_v1", Context.MODE_PRIVATE)
    private val resolver = context.applicationContext.contentResolver
    val boot: Int get() = runCatching { Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, -1) }.getOrDefault(-1)
    var reminders: Boolean
        get() = prefs.getBoolean("reminders", false)
        set(value) { prefs.edit().putBoolean("reminders", value).apply() }
    fun markReminder(id: String): Boolean {
        val recent = prefs.getString("seen_reminders", "").orEmpty().split(',').filter(String::isNotBlank)
        if (id in recent) return false
        return prefs.edit().putString("seen_reminders", (recent + id).takeLast(100).joinToString(",")).commit()
    }
    var glass: Boolean
        get() = prefs.getBoolean("glass", false)
        set(value) { prefs.edit().putBoolean("glass", value).apply() }
    var minutes: Int
        get() = if (prefs.getInt("minutes", 25) == 50) 50 else 25
        set(value) { prefs.edit().putInt("minutes", value).apply() }
    // Null means the user has not customised this list; keep their previous launcher dock as a fallback.
    fun savedPins(): List<String>? = prefs.getString("pins", null)?.split(',')?.filter { it.isNotBlank() }?.distinct()?.take(10)
    fun savePins(value: List<String>) = prefs.edit().putString("pins", value.distinct().take(10).joinToString(",")).commit()
    fun sessions(): List<StudySession> = runCatching {
        val array = JSONArray(prefs.getString("sessions", "[]"))
        (0 until array.length().coerceAtMost(500)).mapNotNull { i ->
            runCatching {
                val obj = array.getJSONObject(i)
                StudySession(obj.getString("id"), obj.getString("title").take(100),
                    LocalDateTime.parse(obj.getString("start")), obj.getInt("minutes").coerceIn(5, 240),
                    studyHttps(obj.optString("link")))
            }.getOrNull()
        }
    }.getOrDefault(emptyList())
    fun saveSessions(entries: List<StudySession>) = prefs.edit().putString("sessions", JSONArray().apply {
        entries.take(500).forEach { s -> put(JSONObject().put("id", s.id).put("title", s.title)
            .put("start", s.start.toString()).put("minutes", s.minutes).put("link", s.link.orEmpty())) }
    }.toString()).commit()
    fun run(): StudyRun? = runCatching {
        val obj = JSONObject(prefs.getString("run", "{}") ?: "{}")
        StudyRun(obj.getString("title"), obj.getLong("deadline"), obj.getInt("boot"),
            studyHttps(obj.optString("link")), obj.getLong("started"), obj.optLong("pausedMs").takeIf { it > 0 },
            obj.optLong("durationMs", minutes * 60_000L).coerceIn(1L, 3_000_000L))
    }.getOrNull()
    fun history(): List<StudyRecord> = runCatching {
        val rows = JSONArray(prefs.getString("history", "[]"))
        List(minOf(100, rows.length())) { i ->
            val row = rows.getJSONObject(i)
            StudyRecord(row.getString("title"), row.getLong("ended"), row.getLong("elapsed"), row.getBoolean("completed"))
        }
    }.getOrDefault(emptyList())

    fun saveRun(run: StudyRun?, history: List<StudyRecord>? = null): Boolean {
        val edit = prefs.edit()
        if (history != null) edit.putString("history", JSONArray().apply {
            history.take(100).forEach { record ->
                put(JSONObject().put("title", record.title).put("ended", record.ended)
                    .put("elapsed", record.elapsed).put("completed", record.completed))
            }
        }.toString())
        if (run == null) edit.remove("run")
        else edit.putString("run", JSONObject().put("title", run.title).put("deadline", run.deadline)
            .put("started", run.started).put("boot", run.boot).put("link", run.link.orEmpty())
            .put("durationMs", run.durationMs).put("pausedMs", run.pausedMs ?: 0).toString())
        return edit.commit()
    }
}
internal fun readStudyImport(raw: String): List<StudySession> {
    require(raw.length <= 262144)
    val text = raw.trim()
    val rows = if (text.startsWith("[")) JSONArray(text) else JSONObject(text).getJSONArray("sessions")
    val zone = java.time.ZoneId.of("Asia/Kolkata")
    fun JSONObject.first(vararg keys: String) = keys.firstNotNullOfOrNull { key ->
        (opt(key) as? String)?.takeIf { it.isNotBlank() }
    }.orEmpty()
    fun parse(value: String) = runCatching { java.time.OffsetDateTime.parse(value) }.getOrNull()
    return (0 until rows.length().coerceAtMost(500)).mapNotNull { i ->
        val row = rows.optJSONObject(i) ?: return@mapNotNull null
        val title = row.first("title", "topic").trim().take(100)
        val start = parse(row.first("start", "startAt", "startsAt", "startIso", "dateTime", "datetime"))
        if (title.isBlank() || start == null) return@mapNotNull null
        val end = parse(row.first("end", "endsAt"))
        val minutes = end?.let { Duration.between(start, it).toMinutes() }?.takeIf { it > 0 }?.coerceIn(5, 240)?.toInt() ?: 25
        val link = studyHttps(row.first("url", "lessonUrl", "watchUrl"))
        StudySession(java.util.UUID.randomUUID().toString(), title, start.atZoneSameInstant(zone).toLocalDateTime(), minutes, link)
    }
}
