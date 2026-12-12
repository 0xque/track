package art.querencia.track.ui

import art.querencia.track.data.AppEntry
import java.text.Collator
import java.util.Locale
import kotlin.math.abs

internal data class AppSection(val label: String, val first: Int)
internal data class AppIndex(val apps: List<AppEntry>, val sections: List<AppSection>)

internal fun indexApps(visible: List<AppEntry>, locale: Locale): AppIndex {
    val collator = Collator.getInstance(locale)
    val grouped = visible.groupBy {
        val name = it.label.trimStart()
        val code = if (name.isEmpty()) 0 else name.codePointAt(0)
        if (Character.isLetter(code)) String(Character.toChars(code)).uppercase(locale) else "#"
    }
    val rows = mutableListOf<AppEntry>()
    val sections = grouped.keys.sortedWith(collator).map { label ->
        val first = rows.size
        rows += grouped.getValue(label).sortedWith { a, b -> collator.compare(a.label, b.label) }
        AppSection(label, first)
    }
    return AppIndex(rows, sections)
}

internal fun railPosition(y: Float, height: Int, count: Int): Float =
    if (height <= 0 || count <= 1) 0f
    else (y / height * count - .5f).coerceIn(0f, count - 1f)

internal fun railBend(distance: Float): Float {
    val t = (1f - abs(distance) / 3.5f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
