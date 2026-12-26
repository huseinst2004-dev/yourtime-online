package app.nabd.data

import android.content.Context
import androidx.work.*
import app.nabd.NabdApp
import java.util.concurrent.TimeUnit

class IngestWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val app = applicationContext as NabdApp
        // نُرجع success لا retry عمداً: السبب (الصلاحية) لا يزول بإعادة المحاولة، وإلا استنزفنا البطارية.
        // الدورة التالية تلتقط الصلاحية إن مُنحت لاحقاً، ثم تعوّض ما فات من أحداث النظام.
        if (!UsageAccess.granted(app)) return Result.success()
        return try { app.ingest.run(); app.ingest.prune(app.keepDays); app.nudger.run(); Result.success() } catch (e: Exception) { Result.retry() }
    }
    companion object {
        fun schedule(c: Context) = WorkManager.getInstance(c).enqueueUniquePeriodicWork(
            "ingest", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<IngestWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build()).build())
    }
}
