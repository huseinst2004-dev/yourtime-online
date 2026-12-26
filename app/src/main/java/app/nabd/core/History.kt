package app.nabd.core

import java.time.LocalDate

enum class Mode(val days: Int) { DAY(1), WEEK(7), MONTH(30) }

data class Stats(val total: Long, val avgPerDay: Long, val peak: Long, val peakIndex: Int)

object History {
    fun keyOf(d: LocalDate) = d.year * 10000 + d.monthValue * 100 + d.dayOfMonth
    fun dateOf(key: Int): LocalDate = LocalDate.of(key / 10000, key / 100 % 100, key % 100)

    /** مفاتيح آخر n يوم تنتهي عند end، من الأقدم إلى الأحدث. */
    fun dayKeys(end: LocalDate, n: Int): List<Int> = (n - 1 downTo 0).map { keyOf(end.minusDays(it.toLong())) }

    /** يملأ الأيام الناقصة بصفر ليبقى ترتيب الأعمدة ثابتاً. */
    fun fill(keys: List<Int>, totals: Map<Int, Long>): List<Long> = keys.map { totals[it] ?: 0L }

    /** دقائق الشاشة لكل ساعة (24 خانة) من خريطة اليوم. */
    fun hourly(map: MinuteMap): List<Int> = (0 until 24).map { h -> (h * 60 until h * 60 + 60).count { map[it] } }

    fun stats(values: List<Long>): Stats {
        if (values.isEmpty()) return Stats(0, 0, 0, -1)
        val total = values.sum(); val peak = values.max()
        return Stats(total, total / values.size, peak, if (peak == 0L) -1 else values.indexOf(peak))
    }

    /** نسبة التغيّر مقابل مرجع؛ null إذا لا مرجع. */
    fun changePct(now: Long, ref: Long): Int? = if (ref <= 0) null else (((now - ref) * 100) / ref).toInt()
}
