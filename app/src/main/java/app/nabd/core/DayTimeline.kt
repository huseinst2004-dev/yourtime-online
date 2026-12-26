package app.nabd.core

import java.time.ZoneId

/** يوم واحد = 1440 دقيقة. تعتمد المقارنة بالجدول على هذه الخريطة. */
class MinuteMap(private val bits: BooleanArray = BooleanArray(1440)) {
    fun set(from: Int, toExclusive: Int) { for (i in from.coerceAtLeast(0) until toExclusive.coerceAtMost(1440)) bits[i] = true }
    operator fun get(i: Int) = bits[i]
    val onMinutes get() = bits.count { it }

    /** عدد دقائق الشاشة داخل نافذة جدول (تدعم الليلي مثل 23:00→07:00). */
    fun onMinutesIn(startMin: Int, endMin: Int): Int {
        var n = 0
        forEachMinute(startMin, endMin) { if (bits[it]) n++ }
        return n
    }

    /** أطول فترة خمول متصلة داخل اليوم بالدقائق. */
    fun longestOffStreak(): Int {
        var best = 0; var cur = 0
        for (b in bits) { if (!b) { cur++; if (cur > best) best = cur } else cur = 0 }
        return best
    }

    companion object {
        fun forEachMinute(startMin: Int, endMin: Int, f: (Int) -> Unit) {
            if (startMin == endMin) return
            if (startMin < endMin) for (i in startMin until endMin) f(i)
            else { for (i in startMin until 1440) f(i); for (i in 0 until endMin) f(i) }
        }

        fun from(spans: List<Span>, zone: ZoneId): MinuteMap {
            val m = MinuteMap()
            for (s in spans) {
                val day = java.time.Instant.ofEpochMilli(s.startMs).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
                val a = ((s.startMs - day) / 60_000).toInt()
                val b = (((s.endMs - day) + 59_999) / 60_000).toInt()   // نُقرّب لأعلى: أي لمسة تحسب دقيقة
                m.set(a, b)
            }
            return m
        }
    }
}
