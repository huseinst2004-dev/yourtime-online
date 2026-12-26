package app.nabd.data

import androidx.room.withTransaction
import app.nabd.core.*
import java.time.ZoneId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class Ingest(private val db: NabdDb, private val src: UsageSource, private val zone: () -> ZoneId = { ZoneId.systemDefault() }) {
    private val dao = db.dao()

    // لماذا Mutex: اللوحة (عند الفتح) والعامل الدوري يستدعيان run() في العملية نفسها وقد يتزامنان؛
    // بدون قفل يقرأ كلاهما نقطة الاستئناف ذاتها ويُدخلان الجلسات مرتين فيتضاعف الوقت المعروض.
    // (Ingest نسخة واحدة داخل NabdApp، لذا قفل على مستوى النسخة يكفي.)
    private val lock = Mutex()

    suspend fun run(now: Long = System.currentTimeMillis()) = lock.withLock { runLocked(now) }

    /**
     * يشغّل كتلة (مثل حذف كل البيانات) بشكل حصري مع المزامنة. بدونه قد تُكمل مزامنة جارية فتكتب جلساتها القديمة
     * وتكتب فوق نقطة البداية الجديدة، فتعود البيانات التي حذفها المستخدم. لا تستدعِ run() من داخل الكتلة (القفل غير متداخل).
     */
    suspend fun <T> exclusive(block: suspend () -> T): T = lock.withLock { block() }

    private suspend fun runLocked(now: Long) {
        val cp = dao.checkpoint()
        // لماذا 7 أيام: أندرويد لا يحتفظ بالأحداث الخام أكثر من ~7-10 أيام، فلا فائدة من الرجوع أبعد.
        // ولماذا lastTs + 1: نبدأ بعد آخر حدث عولج حتى لا يُعدّ مرتين (queryEvents تشمل الحد الأدنى).
        val from = if (cp == null) now - 7L * 24 * 3600_000 else cp.lastTs + 1
        val events = src.read(from, now)
        // عمداً لا نحرّك نقطة الاستئناف إلى "الآن" عند غياب الأحداث: أحداث تصل متأخرة من النظام كانت ستضيع.
        if (events.isEmpty() && cp != null) return
        val prior = OpenState(parse(cp?.openApps.orEmpty()), cp?.screenOnAt)
        val r = SessionBuilder.build(events, zone(), prior)
        db.withTransaction {
            val lastEnd = r.appSpans.map { it.pkg }.distinct().mapNotNull { p -> dao.lastEnd(p)?.let { p to it } }.toMap()
            dao.insertApps(Sessionizer.mark(r.appSpans, lastEnd).map { (s, start) ->
                AppSessionE(pkg = s.pkg, startMs = s.startMs, endMs = s.endMs, dayKey = s.dayKey, isStart = start) })
            dao.insertScreens(r.screenSpans.map { ScreenSessionE(it.startMs, it.endMs, it.dayKey) })
            dao.saveCheckpoint(Checkpoint(0, events.maxOfOrNull { it.ts } ?: now, format(r.open.apps), r.open.screenOnAt))
        }
    }

    suspend fun prune(keepDays: Int, now: Long = System.currentTimeMillis()) {
        val cutoff = dayKeyOf(now - keepDays * 86_400_000L, zone())
        dao.pruneApps(cutoff); dao.pruneScreens(cutoff)
    }

    private fun parse(s: String) = if (s.isBlank()) emptyMap() else s.split(';').associate { it.substringBeforeLast('=') to it.substringAfterLast('=').toLong() }
    private fun format(m: Map<String, Long>) = m.entries.joinToString(";") { "${it.key}=${it.value}" }
}
