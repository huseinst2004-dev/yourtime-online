package app.nabd

import android.app.Application
import android.content.Intent
import app.nabd.data.*
import kotlinx.coroutines.launch

/** حاوية تبعيات يدوية بسيطة (بديل مؤقت عن Hilt). */
class NabdApp : Application() {
    val db by lazy { NabdDb.create(this) }
    val ingest by lazy { Ingest(db, UsageSource(this)) }
    val nudger by lazy { app.nabd.data.Nudger(this, db) }
    val keepDays get() = Prefs.keepDays(this)
    val data by lazy { DataManager(this, db, ingest) }

    private val labelCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * اسم التطبيق للعرض؛ إن لم يكن مرئياً لنا نعرض آخر جزء من اسم الحزمة بدل الاسم الكامل.
     * استعلام PackageManager بطيء نسبياً: يُخزَّن، ويجب استدعاؤه من خيط خلفي (flowOn(Default) في الـ ViewModel)
     * لا أثناء رسم الواجهة.
     */
    fun label(pkg: String): String = labelCache.getOrPut(pkg) {
        runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }
            .getOrDefault(app.nabd.core.AppLabels.fallback(pkg))
    }

    override fun onCreate() {
        super.onCreate(); IngestWorker.schedule(this)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            val dao = db.dao()
            // أعد بناء السجل مرة واحدة بالعدّ الجديد للجلسات (أحداث أندرويد لآخر 7 أيام ما زالت متاحة)
            if (!Prefs.rebuiltV2(this@NabdApp)) {
                dao.wipeApps(); dao.wipeScreens(); dao.wipeCheckpoint()
                Prefs.setRebuiltV2(this@NabdApp)
            }
            // جداول افتراضية عند أول تشغيل (قبل الإصدار: الإصدار 1 من القاعدة، لا ترحيل بعد)
            if (dao.scheduleCount() == 0) dao.addSchedules(listOf(
                ScheduleE(name = getString(R.string.sched_sleep), kind = "IDLE", daysMask = 0b1111111, startMin = 23 * 60, endMin = 7 * 60, limitMin = null, enabled = true),
                ScheduleE(name = getString(R.string.sched_work), kind = "ACTIVE", daysMask = 0b0011111, startMin = 9 * 60, endMin = 17 * 60, limitMin = 120, enabled = false)))
            else { // نسخ مثبّتة سابقاً بأسماء إنجليزية: نعرّبها إن لم يغيّرها المستخدم
                dao.renameSchedule("Sleep", getString(R.string.sched_sleep)); dao.renameSchedule("Work", getString(R.string.sched_work))
            }
            // المشغّل (Launcher) ليس استخداماً حقيقياً: نستبعده مرة واحدة، ويبقى للمستخدم تغيير ذلك لاحقاً
            if (!Prefs.homeSeeded(this@NabdApp)) {
                val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                // نتجاهل FallbackHome: تطبيق الإعدادات يعلنه بفئة HOME (شاشة احتياطية أثناء الإقلاع) وليس مشغّلاً حقيقياً.
                packageManager.queryIntentActivities(home, 0)
                    .filterNot { it.activityInfo.name.endsWith("FallbackHome") }
                    .map { it.activityInfo.packageName }.distinct()
                    .forEach { dao.exclude(ExcludedApp(it)) }
                Prefs.setHomeSeeded(this@NabdApp)
            }
        }
    }
}
