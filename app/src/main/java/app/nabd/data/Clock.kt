package app.nabd.data

import app.nabd.core.Midnight
import app.nabd.core.dayKeyOf
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * مفتاح "اليوم" الحالي، ويُعاد إصداره بعد منتصف الليل.
 * لماذا: الـ ViewModel قد يعيش عبر منتصف الليل، فحساب اليوم مرة واحدة يترك الشاشة تعرض أمس باسم اليوم.
 * ولأن الجمع (collect) يتوقف حين تخرج الواجهة من الحالة STARTED ويبدأ من جديد عند العودة، يصدر التدفق مفتاحاً جديداً
 * عند كل عودة حتى لو تأخر `delay` أثناء سكون الجهاز. ثانية إضافية بعد الحد تتفادى الإصدار قبل أن يتغير اليوم فعلاً.
 */
fun todayKeys(zone: ZoneId = ZoneId.systemDefault()): Flow<Int> = flow {
    while (true) {
        val now = System.currentTimeMillis()
        emit(dayKeyOf(now, zone))
        delay(Midnight.msUntilNextDay(now, zone) + 1_000)
    }
}
