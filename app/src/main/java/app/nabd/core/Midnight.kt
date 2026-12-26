package app.nabd.core

import java.time.Instant
import java.time.ZoneId

object Midnight {
    /** المدة بالميلي ثانية حتى بداية اليوم المحلي التالي. تستعمل المنطقة الزمنية فيبقى الحساب صحيحاً في يوم التوقيت الصيفي (23 أو 25 ساعة). */
    fun msUntilNextDay(nowMs: Long, zone: ZoneId): Long {
        val next = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return next - nowMs
    }
}
