package app.nabd.core

import org.junit.Assert.*
import org.junit.Test

class ExclusionsTest {
    private val labels = mapOf("a.chrome" to "Chrome", "a.fb" to "فيسبوك", "a.clock" to "clock", "a.wa" to "WhatsApp")
    private fun items(known: List<String>, ex: Set<String>) = Exclusions.items(known, ex) { labels[it] ?: it }

    @Test fun excludedFirstThenAlphabeticalIgnoringCase() {
        val r = items(listOf("a.wa", "a.chrome", "a.clock"), setOf("a.wa"))
        assertEquals(listOf("a.wa", "a.chrome", "a.clock"), r.map { it.pkg })     // WhatsApp مستبعد ثم Chrome < clock
    }
    @Test fun excludedAppWithoutHistoryStillListed() =
        assertEquals(listOf("a.fb"), items(emptyList(), setOf("a.fb")).map { it.pkg })
    @Test fun duplicatesRemoved() = assertEquals(1, items(listOf("a.fb", "a.fb"), setOf("a.fb")).size)
    @Test fun flagsMatch() {
        val r = items(listOf("a.fb", "a.wa"), setOf("a.fb")).associate { it.pkg to it.excluded }
        assertEquals(mapOf("a.fb" to true, "a.wa" to false), r)
    }
    @Test fun equalLabelsOrderedByPackage() {
        val r = Exclusions.items(listOf("z.x", "a.x"), emptySet()) { "Same" }
        assertEquals(listOf("a.x", "z.x"), r.map { it.pkg })
    }
    @Test fun empty() = assertTrue(items(emptyList(), emptySet()).isEmpty())
}
