package app.nabd.core

import org.junit.Assert.*
import org.junit.Test

class ExportTest {
    private val rows = listOf(ExportRow(20261226, "com.a.b", 90_500, 3), ExportRow(20261227, "x,\"y", 1_000, 1))

    @Test fun csvHeaderAndRows() {
        val lines = Export.csv(rows).trimEnd().split("\r\n")
        assertEquals("date,package,foreground_seconds,sessions", lines[0])
        assertEquals("2026-12-26,com.a.b,90,3", lines[1])
    }
    @Test fun csvQuotesSpecialCharacters() = assertEquals("\"x,\"\"y\"", Export.field("x,\"y"))
    @Test fun csvNeutralizesFormulas() { assertEquals("'=1+1", Export.field("=1+1")); assertEquals("'@cmd", Export.field("@cmd")) }
    @Test fun csvEmptyHasOnlyHeader() = assertEquals(1, Export.csv(emptyList()).trimEnd().split("\r\n").size)
    @Test fun jsonShape() {
        val j = Export.json(listOf(ScreenTotal(20261226, 7_200_000)), rows.take(1), "2026-12-27T10:00:00Z")
        assertEquals("{\"schema\":1,\"exportedAt\":\"2026-12-27T10:00:00Z\",\"screenTotals\":[{\"date\":\"2026-12-26\",\"seconds\":7200}]," +
            "\"apps\":[{\"date\":\"2026-12-26\",\"package\":\"com.a.b\",\"seconds\":90,\"sessions\":3}]}", j)
    }
    @Test fun jsonEscapes() {
        assertEquals("a\\\"b\\\\c\\n", Export.esc("a\"b\\c\n"))
        assertEquals("\\u0001", Export.esc("\u0001"))
    }
    @Test fun jsonEmptyArrays() = assertTrue(Export.json(emptyList(), emptyList(), "t").endsWith("\"screenTotals\":[],\"apps\":[]}"))
}
