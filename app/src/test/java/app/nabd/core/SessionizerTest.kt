package app.nabd.core

import org.junit.Assert.*
import org.junit.Test

class SessionizerTest {
    private fun sp(p: String, a: Long, b: Long) = Span(p, a * 1000, b * 1000, 20261226)
    private fun starts(r: List<Pair<Span, Boolean>>) = r.map { it.second }

    @Test fun rapidActivitySwitchesAreOneSession() =
        assertEquals(listOf(true, false, false), starts(Sessionizer.mark(listOf(sp("a", 0, 10), sp("a", 10, 20), sp("a", 25, 40)), emptyMap())))
    @Test fun gapOverLimitStartsNewSession() =
        assertEquals(listOf(true, true), starts(Sessionizer.mark(listOf(sp("a", 0, 10), sp("a", 100, 110)), emptyMap())))
    @Test fun exactlyAtLimitStaysSame() =
        assertEquals(listOf(true, false), starts(Sessionizer.mark(listOf(sp("a", 0, 10), sp("a", 70, 80)), emptyMap())))
    @Test fun appsAreIndependent() =
        assertEquals(listOf(true, true, false), starts(Sessionizer.mark(listOf(sp("a", 0, 10), sp("b", 5, 8), sp("a", 12, 20)), emptyMap())))
    @Test fun continuesFromPreviousBatch() {
        assertEquals(listOf(false), starts(Sessionizer.mark(listOf(sp("a", 100, 110)), mapOf("a" to 95_000L))))
        assertEquals(listOf(true), starts(Sessionizer.mark(listOf(sp("a", 1000, 1010)), mapOf("a" to 95_000L))))
    }
    @Test fun unsortedInputIsOrderedFirst() =
        assertEquals(listOf(true, false), starts(Sessionizer.mark(listOf(sp("a", 20, 30), sp("a", 0, 10)), emptyMap())))
}
