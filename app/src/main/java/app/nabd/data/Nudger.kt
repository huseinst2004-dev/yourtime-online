package app.nabd.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import app.nabd.R
import app.nabd.core.*
import app.nabd.ui.MainActivity
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("nabd", Context.MODE_PRIVATE)
    fun nudges(c: Context) = p(c).getBoolean("nudges", false)         // معطّلة افتراضياً
    fun setNudges(c: Context, on: Boolean) = p(c).edit().putBoolean("nudges", on).apply()
    fun rebuiltV2(c: Context) = p(c).getBoolean("rebuiltV2", false)
    fun setRebuiltV2(c: Context) = p(c).edit().putBoolean("rebuiltV2", true).apply()
    fun homeSeeded(c: Context) = p(c).getBoolean("homeSeeded", false)
    fun setHomeSeeded(c: Context) = p(c).edit().putBoolean("homeSeeded", true).apply()
    fun keepDays(c: Context) = p(c).getInt("keepDays", 90)
    fun setKeepDays(c: Context, d: Int) = p(c).edit().putInt("keepDays", d).apply()
}

class Nudger(private val c: Context, private val db: NabdDb) {
    private val dao = db.dao()
    private val zone = ZoneId.systemDefault()

    fun canPost() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    suspend fun run(nowMs: Long = System.currentTimeMillis()) {
        if (!Prefs.nudges(c) || !canPost()) return
        val now = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMs), zone)
        val day = dayKeyOf(nowMs, zone)
        val spans = dao.screensForDay(day).first().map { Span("", it.startMs, it.endMs, day) }.toMutableList()
        // جلسة الشاشة المفتوحة حالياً لم تُحفظ بعد: نضيفها حتى لا يتأخر التنبيه
        dao.checkpoint()?.screenOnAt?.let { s -> spans += splitAtMidnight("", s, nowMs, zone).filter { it.dayKey == day } }
        val map = MinuteMap.from(spans, zone)
        val scheds = dao.schedules().first().map { Sched(it.id, it.name, Kind.valueOf(it.kind), it.daysMask, it.startMin, it.endMin, it.limitMin, it.enabled) }
        val nudge = NudgeDecider.decide(map, scheds, now.dayOfWeek, now.hour * 60 + now.minute, day, dao.sentKeys(day).toSet()).firstOrNull() ?: return
        post(nudge)
        dao.markSent(NudgeSent(nudge.key(day), day))
        dao.pruneSent(day)
    }

    private fun post(n: Nudge) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("nudges", c.getString(R.string.ch_name), NotificationManager.IMPORTANCE_LOW))
        val text = when (n.type) {
            NudgeType.LIMIT -> c.getString(R.string.nudge_limit, n.schedName, n.minutes)
            NudgeType.IDLE_USE -> c.getString(R.string.nudge_idle, n.schedName)
        }
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        nm.notify(n.key(0).hashCode(), NotificationCompat.Builder(c, "nudges").setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(c.getString(R.string.app_name)).setContentText(text).setAutoCancel(true).setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW).setSilent(true).build())
    }
}

/** إدارة بيانات المستخدم: حذف كامل وتصدير. */
class DataManager(private val c: Context, private val db: NabdDb, private val ingest: Ingest) {
    private val dao = db.dao()

    /** يمسح كل ما سُجّل. نضبط نقطة الاستئناف على "الآن" حتى لا يعيد التطبيق قراءة أيام أندرويد السابقة. */
    suspend fun deleteAll(alsoSchedules: Boolean, now: Long = System.currentTimeMillis()) {
        // داخل قفل المزامنة: لا تُكمل مزامنة جارية فتعيد كتابة بيانات حُذفت للتو (انظر Ingest.exclusive).
        ingest.exclusive {
            db.withTransaction {
                dao.wipeApps(); dao.wipeScreens(); dao.wipeSent(); dao.wipeCheckpoint()
                if (alsoSchedules) dao.wipeSchedules()
                dao.saveCheckpoint(Checkpoint(0, now, "", null))
            }
        }
    }

    suspend fun csv(): String = Export.csv(dao.exportApps().map { ExportRow(it.dayKey, it.pkg, it.fgMs, it.sessions) })
    suspend fun json(): String = Export.json(dao.exportScreens().map { ScreenTotal(it.dayKey, it.ms) },
        dao.exportApps().map { ExportRow(it.dayKey, it.pkg, it.fgMs, it.sessions) }, java.time.Instant.now().toString())

    fun write(uri: android.net.Uri, text: String) {
        c.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(text) }
            ?: throw java.io.IOException("cannot open output")
    }
}
