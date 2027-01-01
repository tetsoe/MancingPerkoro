package com.mancingperkoro.game

import com.mancingperkoro.game.game.FishingEngine
import com.mancingperkoro.game.game.FishTable
import com.mancingperkoro.game.game.Phase
import com.mancingperkoro.game.model.FishCatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class FishingEngineTest {
    private fun idle() = FishingEngine(Random(7))

    @Test
    fun castMovesFromIdleToWaiting() {
        val e = idle()
        assertEquals(Phase.IDLE, e.phase)
        assertTrue(e.cast(1))
        assertEquals(Phase.CASTING, e.phase)
        assertFalse("cannot cast twice", e.cast(1))
        e.update(0.5f, 1)
        assertEquals(Phase.WAITING, e.phase)
    }

    @Test
    fun waitingFishBitesThenEscapesWhenIgnored() {
        val e = idle()
        e.cast(1)
        e.update(0.5f, 1)
        var guard = 0
        while (e.phase == Phase.WAITING && guard++ < 500) e.update(0.05f, 1)
        assertEquals(Phase.BITE, e.phase)
        guard = 0
        while (e.phase == Phase.BITE && guard++ < 500) e.update(0.05f, 1)
        assertEquals(Phase.ESCAPED, e.phase)
        assertNotNull(e.failReason)
        assertFalse(e.isBusy)
    }

    @Test
    fun tappingOnBiteLandsTheFish() {
        val e = idle()
        e.cast(1)
        e.update(0.5f, 1)
        var guard = 0
        while (e.phase == Phase.WAITING && guard++ < 500) e.update(0.05f, 1)
        assertEquals(Phase.BITE, e.phase)
        assertTrue(e.action())
        assertEquals(Phase.REELING, e.phase)
        var taps = 1
        while (e.phase == Phase.REELING && taps < 40) {
            e.update(0.05f, 1)
            if (e.phase == Phase.REELING) {
                e.action()
                taps++
            }
        }
        assertEquals(Phase.CAUGHT, e.phase)
        val fish = FishTable.roll(1, Random(3))
        e.markCatch(fish)
        assertEquals(fish, e.lastCatch)
        e.reset()
        assertEquals(Phase.IDLE, e.phase)
        assertNull(e.lastCatch)
    }

    @Test
    fun slowReelingLosesTheFish() {
        val e = idle()
        e.cast(1)
        e.update(0.5f, 1)
        var guard = 0
        while (e.phase == Phase.WAITING && guard++ < 500) e.update(0.05f, 1)
        e.action()
        assertEquals(Phase.REELING, e.phase)
        guard = 0
        while (e.phase == Phase.REELING && guard++ < 500) e.update(0.05f, 1)
        assertEquals(Phase.ESCAPED, e.phase)
        assertTrue(e.failReason!!.contains("kabur"))
    }

    @Test
    fun actionDoesNothingWhileIdleOrWaiting() {
        val e = idle()
        assertFalse(e.action())
        e.cast(1)
        e.update(0.5f, 1)
        assertFalse(e.action())
        assertEquals(Phase.WAITING, e.phase)
    }

    @Test
    fun biteWindowShrinksWithLevelButStaysFair() {
        val e = idle()
        assertTrue(e.biteWindow(1) > e.biteWindow(10))
        assertTrue(e.biteWindow(50) >= 0.95f)
    }

    @Test
    fun fishIsMarkedOnlyWhenCatchIsStored() {
        val e = idle()
        assertNull(e.lastCatch)
        e.markCatch(FishCatch("guppy", "Guppy Kecil", 0.1, 15, 8, "Umum"))
        assertNotNull(e.lastCatch)
    }
}
