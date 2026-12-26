package app.nabd.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import app.nabd.core.EventType
import app.nabd.core.RawEvent

object UsageAccess {
    @Suppress("DEPRECATION")
    fun granted(c: Context): Boolean {
        val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
    }
}

/** يقرأ الأحداث الخام فقط (متى فُتح تطبيق)، ولا يقرأ أي محتوى. */
class UsageSource(private val c: Context) {
    fun read(fromMs: Long, toMs: Long): List<RawEvent> {
        val m = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val it = m.queryEvents(fromMs, toMs)
        val e = UsageEvents.Event()
        val out = ArrayList<RawEvent>()
        while (it.hasNextEvent()) {
            it.getNextEvent(e)
            val t = when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> EventType.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED -> EventType.PAUSED
                UsageEvents.Event.SCREEN_INTERACTIVE -> EventType.SCREEN_ON
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> EventType.SCREEN_OFF
                UsageEvents.Event.DEVICE_SHUTDOWN -> EventType.SHUTDOWN
                else -> continue
            }
            out += RawEvent(e.timeStamp, t, e.packageName ?: "")
        }
        return out
    }
}
