package app.nabd.core

import java.time.ZoneId

/** حالة الجلسات المفتوحة بين دفعتين من الأحداث (تُحفظ في نقطة الاستئناف). */
data class OpenState(val apps: Map<String, Long> = emptyMap(), val screenOnAt: Long? = null)

data class BuildResult(val appSpans: List<Span>, val screenSpans: List<Span>, val open: OpenState)

object SessionBuilder {
    /** أقصى مدة نقبلها لجلسة تطبيق بلا إغلاق (حماية من أحداث ناقصة). */
    const val MAX_DANGLING_MS = 4L * 60 * 60 * 1000

    fun build(events: List<RawEvent>, zone: ZoneId, prior: OpenState = OpenState()): BuildResult {
        val apps = LinkedHashMap(prior.apps)
        var screenOn = prior.screenOnAt
        val appSpans = ArrayList<Span>()
        val screenSpans = ArrayList<Span>()

        fun closeAll(at: Long) {
            apps.forEach { (p, s) -> appSpans += splitAtMidnight(p, s, minOf(at, s + MAX_DANGLING_MS), zone) }
            apps.clear()
        }
        fun closeScreen(at: Long) {
            screenOn?.let { screenSpans += splitAtMidnight("", it, at, zone) }
            screenOn = null
        }

        for (e in events.sortedBy { it.ts }) when (e.type) {
            EventType.RESUMED -> apps.putIfAbsent(e.pkg, e.ts)
            EventType.PAUSED -> apps.remove(e.pkg)?.let {
                appSpans += splitAtMidnight(e.pkg, it, minOf(e.ts, it + MAX_DANGLING_MS), zone)
            }
            EventType.SCREEN_ON -> if (screenOn == null) screenOn = e.ts
            EventType.SCREEN_OFF -> { closeAll(e.ts); closeScreen(e.ts) }
            EventType.SHUTDOWN -> { closeAll(e.ts); closeScreen(e.ts) }
        }
        return BuildResult(appSpans, screenSpans, OpenState(apps, screenOn))
    }
}
