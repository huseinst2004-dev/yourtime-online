package app.nabd.core

/**
 * "جلسة" = فتح جديد للتطبيق، لا كل انتقال بين شاشاته الداخلية.
 * الفترة تبدأ جلسة جديدة إذا مرّ أكثر من GAP_MS على آخر استخدام للتطبيق نفسه.
 * مدة الاستخدام لا تتأثر: نعلّم البداية فقط ولا نمدّد الفترات.
 */
object Sessionizer {
    const val GAP_MS = 60_000L

    fun mark(spans: List<Span>, lastEnd: Map<String, Long>): List<Pair<Span, Boolean>> {
        val last = HashMap(lastEnd)
        return spans.sortedBy { it.startMs }.map { s ->
            val prev = last[s.pkg]
            last[s.pkg] = maxOf(prev ?: Long.MIN_VALUE, s.endMs)
            s to (prev == null || s.startMs - prev > GAP_MS)
        }
    }
}
