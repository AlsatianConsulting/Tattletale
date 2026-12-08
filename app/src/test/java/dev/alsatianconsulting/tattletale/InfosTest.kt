package dev.alsatianconsulting.tattletale

import org.junit.Assert.assertTrue
import org.junit.Test

class InfosTest {
    private val all: List<Pair<String, Info>> = Infos::class.java.declaredFields
        .filter { it.type == Info::class.java }
        .map { f -> f.isAccessible = true; f.name to f.get(Infos) as Info }

    @Test
    fun everyInfoSaysEverything() {
        assertTrue("found ${all.size}", all.size >= 40)
        all.forEach { (name, i) ->
            listOf(i.what, i.correlates, i.resets, i.uses, i.why).forEach {
                assertTrue("$name has a blank part", it.isNotBlank())
                assertTrue("$name: '$it' should end a sentence", it.trimEnd().last() in ".)")
            }
        }
    }

    @Test
    fun identifiersSayWhatResetsThem() {
        all.filter { it.second.tracking == Tracking.Identifier }.forEach { (name, i) ->
            assertTrue("$name: an identifier must say what changes it", i.resets.length > 5)
        }
    }

    @Test
    fun aMissingValueShowsAsADash() {
        assertTrue(item("x", null).value == "—")
        assertTrue(item("x", "  ").value == "—")
        assertTrue(item("x", 3).value == "3")
    }
}
