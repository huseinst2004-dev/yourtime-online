package app.nabd.core

data class AppItem(val pkg: String, val label: String, val excluded: Boolean)

object Exclusions {
    /**
     * يبني قائمة شاشة الاستبعاد: كل التطبيقات المعروفة + المستبعَدة (حتى لو لم يعد لها سجل)،
     * المستبعَدة أولاً ثم الباقي أبجدياً دون اعتبار حالة الأحرف. الترتيب الثالث بالحزمة يجعله ثابتاً عند تساوي الأسماء.
     */
    fun items(known: Collection<String>, excluded: Set<String>, label: (String) -> String): List<AppItem> =
        (known + excluded).distinct()
            .map { AppItem(it, label(it), it in excluded) }
            .sortedWith(compareBy<AppItem> { !it.excluded }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }.thenBy { it.pkg })
}
