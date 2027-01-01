package com.mancingperkoro.game

import com.mancingperkoro.game.world.GameData
import com.mancingperkoro.game.world.Maps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MapsTest {
    @Test
    fun fiveAreasHaveDifferentLevelsAndIds() {
        assertEquals(5, GameData.areas.size)
        assertEquals(5, GameData.areas.map { it.id }.toSet().size)
        assertEquals(1, GameData.areas.first().minLevel)
        assertEquals(10, GameData.areas.last().minLevel)
        assertTrue(GameData.areas.last().fish.contains("hiu"))
        assertTrue(GameData.area("kolam-3")!!.fish.contains("badut"))
    }

    @Test
    fun pondWaterIsBlockedButDockIsWalkableAndAllowsCasting() {
        assertFalse(Maps.walkable("kolam-1", 500f, 400f))
        assertTrue(Maps.walkable("kolam-1", 800f, 800f))
        assertTrue(Maps.canCastFrom("kolam-1", 800f, 800f))
        assertFalse(Maps.canCastFrom("kolam-1", 100f, 100f))
        assertFalse(Maps.canCastFrom("kota", 800f, 560f))
    }

    @Test
    fun everyMapHasSpawnAndGates() {
        for (id in listOf("kolam-1", "kolam-2", "kolam-3", "kolam-4", "kolam-5", "kota", "ladang", "rumah")) {
            assertTrue("$id spawn walkable", Maps.walkable(id, Maps.spawnX(id), Maps.spawnY(id)))
            assertTrue("$id gates", Maps.gates(id).isNotEmpty())
        }
        // Town has a gate to the farm, house and back to the pond, plus shop doors.
        assertTrue(Maps.kotaGates.any { it.toMap == "ladang" })
        assertTrue(Maps.kotaGates.any { it.toMap == "rumah" })
        assertTrue(Maps.kotaGates.count { it.action == "shop" } >= 6)
        assertTrue(Maps.kotaGates.any { it.action == "pondgate" })
        assertTrue(Maps.ladangGates.any { it.toMap == "kota" })
        assertTrue(Maps.rumahGates.any { it.toMap == "kota" })
    }

    @Test
    fun houseWallsBlockMovementAndFurnitureSlotsExist() {
        assertFalse(Maps.walkable("rumah", 800f, 100f))
        assertTrue(Maps.walkable("rumah", 800f, 500f))
        assertEquals(6, Maps.houseSlots.size)
        assertNotNull(GameData.entry("furniture", "kasur"))
    }
}
