package app.nabd.core

import java.time.LocalDate

data class ExportRow(val dayKey: Int, val pkg: String, val fgMs: Long, val sessions: Int)
data class ScreenTotal(val dayKey: Int, val ms: Long)

object Export {
    private fun date(key: Int): LocalDate = History.dateOf(key)

    /** CSV لكل تطبيق في كل يوم. نحيط الحقل بعلامات اقتباس عند الحاجة، ونمنع حقن الصيغ في Excel. */
    fun csv(rows: List<ExportRow>): String = buildString {
        append("date,package,foreground_seconds,sessions\r\n")
        rows.forEach { append(date(it.dayKey)).append(',').append(field(it.pkg)).append(',').append(it.fgMs / 1000).append(',').append(it.sessions).append("\r\n") }
    }

    fun field(s: String): String {
        val safe = if (s.isNotEmpty() && s[0] in "=+-@\t\r") "'$s" else s
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    fun json(screen: List<ScreenTotal>, rows: List<ExportRow>, exportedAt: String): String = buildString {
        append("{\"schema\":1,\"exportedAt\":\"").append(esc(exportedAt)).append("\",\"screenTotals\":[")
        screen.joinTo(this, ",") { "{\"date\":\"${date(it.dayKey)}\",\"seconds\":${it.ms / 1000}}" }
        append("],\"apps\":[")
        rows.joinTo(this, ",") { "{\"date\":\"${date(it.dayKey)}\",\"package\":\"${esc(it.pkg)}\",\"seconds\":${it.fgMs / 1000},\"sessions\":${it.sessions}}" }
        append("]}")
    }

    fun esc(s: String) = buildString {
        for (c in s) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
    }
}
