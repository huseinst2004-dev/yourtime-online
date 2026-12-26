package app.nabd.core

enum class ScheduleError { NAME_EMPTY, NO_DAYS, SAME_TIME, BAD_LIMIT }

object ScheduleValidation {
    fun check(s: Sched): List<ScheduleError> = buildList {
        if (s.name.isBlank()) add(ScheduleError.NAME_EMPTY)
        if (s.daysMask and 0b1111111 == 0) add(ScheduleError.NO_DAYS)
        if (s.startMin == s.endMin) add(ScheduleError.SAME_TIME)
        if (s.limitMin != null && (s.kind != Kind.ACTIVE || s.limitMin <= 0 || s.limitMin > 1440)) add(ScheduleError.BAD_LIMIT)
    }
}
