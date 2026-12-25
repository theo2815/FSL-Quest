package ph.fslquest.signcheck

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The dark room (dark-room-message-2; FR-51), the same cases as the website's live.test.ts: frames of 50 ms, each with its light. */
class RoomLightTest {
    private val line = Json.parseToJsonElement(File("../../shared/rules/numbers.json").readText())
        .jsonObject.getValue("signCheck").jsonObject.getValue("tooDarkBelow").jsonPrimitive.double
    private val room = RoomLight(line)
    private val told = mutableListOf<Pair<Int, Boolean>>() // each change, with its time

    private fun lit(from: Int, to: Int, light: (Int) -> Double) {
        for ((i, t) in (from until to step 50).withIndex()) {
            val now = room.frame(light(i), t.toDouble())
            if (now != (told.lastOrNull()?.second ?: false)) told += t to now
        }
    }

    @Test
    fun `a picture that stays too dark says so after about a second, and once`() {
        lit(0, 9000) { line - 0.05 }
        assertEquals(listOf(1000 to true), told)
    }

    @Test
    fun `it goes about half a second after there is enough light, and a flash of light does not end it`() {
        lit(0, 2000) { line - 0.05 }
        lit(2000, 2150) { 0.6 } // a flash
        lit(2150, 4000) { line - 0.05 }
        lit(4000, 5000) { 0.6 }
        assertEquals(listOf(1000 to true, 4500 to false), told)
    }

    @Test
    fun `light that moves around the line never makes it blink`() {
        lit(0, 10_000) { line + if (it % 2 == 1) 0.01 else -0.01 }
        assertEquals(emptyList<Any>(), told)
        lit(10_000, 40_000) { line + if (it / 30 % 2 == 1) 0.01 else -0.01 } // 1.5 s under, 1.5 s over
        lit(40_000, 50_000) { line + if (it % 2 == 1) 0.01 else -0.01 }
        assertEquals(listOf(11_000 to true), told)
    }

    @Test
    fun `a dark start of a camera that then finds its light says nothing`() {
        lit(0, 800) { line - 0.1 }
        lit(800, 3000) { 0.5 }
        assertEquals(emptyList<Any>(), told)
    }
}
