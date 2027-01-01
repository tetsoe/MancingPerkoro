package com.mancingperkoro.game

import com.mancingperkoro.game.world.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldTest {
    @Test
    fun spawnPointIsWalkableAndCanCast() {
        assertTrue(World.isWalkable(World.SPAWN_X, World.SPAWN_Y))
        assertFalse(World.canCastFrom(World.SPAWN_X, World.SPAWN_Y))
    }

    @Test
    fun dockIsWalkableOverWaterAndAllowsCasting() {
        assertTrue(World.inPond(850f, 700f))
        assertTrue(World.isWalkable(850f, 700f))
        assertTrue(World.canCastFrom(850f, 700f))
        assertTrue(World.canCastFrom(850f, 640f))
    }

    @Test
    fun waterIsNotWalkable() {
        assertTrue(World.inPond(850f, 500f))
        assertFalse(World.isWalkable(850f, 500f))
        assertFalse(World.isWalkable(600f, 560f))
    }

    @Test
    fun landAroundPondIsWalkable() {
        assertTrue(World.isWalkable(300f, 1000f))
        assertTrue(World.isWalkable(1400f, 1000f))
        assertTrue(World.isWalkable(850f, 1120f))
    }

    @Test
    fun worldEdgesBlockMovement() {
        assertFalse(World.isWalkable(20f, 800f))
        assertFalse(World.isWalkable(1690f, 800f))
        assertFalse(World.isWalkable(850f, 1280f))
        assertFalse(World.isWalkable(850f, 100f))
    }

    @Test
    fun movedSlidesAlongPondEdgeInsteadOfEntering() {
        // Stand at the pond edge and try to walk straight into the water.
        val startX = 850f
        val startY = 880f
        assertTrue(World.isWalkable(startX, startY))
        var x = startX
        var y = startY
        repeat(60) {
            val next = World.moved(x, y, 0f, -6f)
            x = next.first
            y = next.second
            assertTrue("must never end up in the pond at $x,$y", World.isWalkable(x, y))
        }
        assertEquals(startX, x, 0.001f)
        assertTrue(y <= startY)
    }

    @Test
    fun movedCanWalkOntoTheDock() {
        var x = 850f
        var y = 1010f
        repeat(80) {
            val next = World.moved(x, y, 0f, -5f)
            x = next.first
            y = next.second
        }
        assertTrue(y < 900f)
        assertTrue(World.onDock(x, y))
        assertTrue(World.canCastFrom(x, y))
    }

    @Test
    fun bobberLandsInThePondAndNearTheDockEnd() {
        assertTrue(World.inPond(World.BOB_X, World.BOB_Y))
        assertTrue(World.BOB_Y < World.DOCK_Y0)
        assertEquals(World.DOCK_X0 + 64f, World.BOB_X, 0.01f)
    }
}
