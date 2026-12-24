package dev.multix.tvhome.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The home screen's D-pad order, checked as pure geometry: clock in the middle, the two
 * buttons under it, the dock at the bottom and the gear at the top right. If this test
 * fails, a remote cannot reach one of the controls.
 */
class FocusTest {
    // left, top, right, bottom in pixels, like the real screen.
    private val gear = floatArrayOf(1100f, 40f, 1180f, 100f)
    private val clock = floatArrayOf(100f, 100f, 400f, 400f)
    private val speed = floatArrayOf(100f, 450f, 300f, 510f)
    private val clean = floatArrayOf(320f, 450f, 520f, 510f)
    private val dock = floatArrayOf(0f, 600f, 1280f, 700f)

    private val all = listOf(gear, clock, speed, clean, dock)

    private fun go(from: FloatArray, dir: Int) = Focus.best(from, all.filter { it !== from }, dir, 8f)

    @Test
    fun downFromClockReachesTheSpeedButton() {
        assertEquals(speed, all.filter { it !== clock }[go(clock, Focus.DOWN)!!])
    }

    @Test
    fun rightFromSpeedReachesClean() {
        assertEquals(clean, all.filter { it !== speed }[go(speed, Focus.RIGHT)!!])
    }

    @Test
    fun leftFromCleanReachesSpeed() {
        assertEquals(speed, all.filter { it !== clean }[go(clean, Focus.LEFT)!!])
    }

    @Test
    fun upFromSpeedReachesTheClock() {
        assertEquals(clock, all.filter { it !== speed }[go(speed, Focus.UP)!!])
    }

    @Test
    fun downFromTheButtonsReachesTheDock() {
        assertEquals(dock, all.filter { it !== speed }[go(speed, Focus.DOWN)!!])
        assertEquals(dock, all.filter { it !== clean }[go(clean, Focus.DOWN)!!])
    }

    @Test
    fun upFromDockReachesTheButtonsNotTheVoid() {
        val list = all.filter { it !== dock }
        val hit = list[go(dock, Focus.UP)!!]
        assertEquals(true, hit === speed || hit === clean)
    }

    @Test
    fun nothingToTheLeftOfTheSpeedButton() {
        assertNull(go(speed, Focus.LEFT))
    }

    @Test
    fun sameLineDoesNotBlockItself() {
        // A candidate whose edge is 5px behind still counts with slack, which is what keeps
        // the two buttons on one line from blocking each other.
        val a = floatArrayOf(0f, 0f, 100f, 40f)
        val b = floatArrayOf(95f, 0f, 195f, 40f)
        val i = Focus.best(a, listOf(b), Focus.RIGHT, 8f)
        assertEquals(0, i)
    }
}
