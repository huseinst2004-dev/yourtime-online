package app.nabd.core

import java.time.DayOfWeek

enum class Kind { ACTIVE, IDLE }

/** daysMask: الاثنين = البت 0 ... الأحد = البت 6. النافذة الليلية تنتمي ليوم بدايتها. */
data class Sched(val id: Long, val name: String, val kind: Kind, val daysMask: Int,
                 val startMin: Int, val endMin: Int, val limitMin: Int?, val enabled: Boolean)

data class Report(val idleOnMin: Int, val activeOnMin: Int, val limitExceeded: Boolean)

object ScheduleEval {
    private fun has(mask: Int, d: DayOfWeek) = mask and (1 shl (d.value - 1)) != 0

    /** نطاقات [a,b) داخل هذا اليوم فقط. */
    fun rangesForDay(s: Sched, dow: DayOfWeek): List<Pair<Int, Int>> {
        if (!s.enabled || s.startMin == s.endMin) return emptyList()
        val today = has(s.daysMask, dow)
        val prev = has(s.daysMask, dow.minus(1))
        return if (s.startMin < s.endMin) {
            if (today) listOf(s.startMin to s.endMin) else emptyList()
        } else buildList {
            if (today) add(s.startMin to 1440)
            if (prev) add(0 to s.endMin)
        }
    }

    private fun mask(list: List<Sched>, kind: Kind, dow: DayOfWeek): BooleanArray {
        val m = BooleanArray(1440)
        list.filter { it.kind == kind }.forEach { s -> rangesForDay(s, dow).forEach { (a, b) -> for (i in a until b) m[i] = true } }
        return m
    }

    fun evaluate(day: MinuteMap, list: List<Sched>, dow: DayOfWeek): Report {
        val idle = mask(list, Kind.IDLE, dow); val active = mask(list, Kind.ACTIVE, dow)
        var idleOn = 0; var activeOn = 0
        for (i in 0 until 1440) if (day[i]) { if (idle[i]) idleOn++; if (active[i]) activeOn++ }
        val exceeded = list.any { s ->
            s.kind == Kind.ACTIVE && s.limitMin != null &&
                rangesForDay(s, dow).sumOf { (a, b) -> (a until b).count { day[it] } } > s.limitMin
        }
        return Report(idleOn, activeOn, exceeded)
    }
}
