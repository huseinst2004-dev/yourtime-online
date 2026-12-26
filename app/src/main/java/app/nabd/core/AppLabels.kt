package app.nabd.core

object AppLabels {
    /** اسم مقروء حين لا يتيح لنا النظام اسم التطبيق: آخر جزء من اسم الحزمة بدل الاسم الكامل الطويل. */
    fun fallback(pkg: String): String = pkg.substringAfterLast('.').ifEmpty { pkg }
}
