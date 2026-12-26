package app.nabd.core

import java.time.DayOfWeek

enum class NudgeType { LIMIT, IDLE_USE }

data class Nudge(val schedId: Long, val schedName: String, val type: NudgeType, val minutes: Int) {
    fun key(dayKey: Int) = "$dayKey:$schedId:$type"
}

/** يقرر أي تنبيه يُرسل الآن: مرة واحدة يومياً لكل جدول، وتنبيه واحد فقط في كل جولة. */
object NudgeDecider {
    const val IDLE_TRIGGER_MIN = 3     // تجاهل اللمسات العابرة
    const val RECENT_MIN = 20          // نعتبر المستخدم "يستخدم الآن" إن كانت الشاشة تعمل خلال آخر 20 دقيقة

    fun decide(map: MinuteMap, scheds: List<Sched>, dow: DayOfWeek, nowMin: Int, dayKey: Int, sent: Set<String>): List<Nudge> {
        val out = ArrayList<Nudge>()
        for (s in scheds) {
            if (!s.enabled) continue
            val ranges = ScheduleEval.rangesForDay(s, dow)
            val on = ranges.sumOf { (a, b) -> (a until b).count { map[it] } }
            when (s.kind) {
                Kind.ACTIVE -> if (s.limitMin != null && on > s.limitMin) out += Nudge(s.id, s.name, NudgeType.LIMIT, on)
                Kind.IDLE -> {
                    val inside = ranges.any { nowMin >= it.first && nowMin < it.second }
                    val recent = (maxOf(0, nowMin - RECENT_MIN)..nowMin.coerceAtMost(1439)).any { map[it] }
                    if (inside && recent && on >= IDLE_TRIGGER_MIN) out += Nudge(s.id, s.name, NudgeType.IDLE_USE, on)
                }
            }
        }
        return out.filter { it.key(dayKey) !in sent }.take(1)
    }
}
