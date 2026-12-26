package app.nabd.core

import java.time.Instant
import java.time.ZoneId

enum class EventType { RESUMED, PAUSED, SCREEN_ON, SCREEN_OFF, SHUTDOWN }

/** حدث خام مستخرج من UsageEvents، مستقل عن واجهات أندرويد ليسهل اختباره. */
data class RawEvent(val ts: Long, val type: EventType, val pkg: String = "")

/** جلسة تطبيق أو شاشة مقصوصة داخل يوم محلي واحد. */
data class Span(val pkg: String, val startMs: Long, val endMs: Long, val dayKey: Int) {
    val durationMs get() = endMs - startMs
}

fun dayKeyOf(ms: Long, zone: ZoneId): Int {
    val d = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    return d.year * 10000 + d.monthValue * 100 + d.dayOfMonth
}

/** يقسم [start,end) عند منتصف الليل المحلي (آمن مع تغيّر التوقيت الصيفي). */
fun splitAtMidnight(pkg: String, start: Long, end: Long, zone: ZoneId): List<Span> {
    if (end <= start) return emptyList()
    val out = ArrayList<Span>()
    var cur = start
    while (cur < end) {
        val date = Instant.ofEpochMilli(cur).atZone(zone).toLocalDate()
        val nextMidnight = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val e = minOf(end, nextMidnight)
        out += Span(pkg, cur, e, dayKeyOf(cur, zone))
        cur = e
    }
    return out
}
