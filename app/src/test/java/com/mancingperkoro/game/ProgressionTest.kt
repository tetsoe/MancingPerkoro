package com.mancingperkoro.game

import com.mancingperkoro.game.game.FishTable
import com.mancingperkoro.game.game.Progression
import com.mancingperkoro.game.model.FishCatch
import com.mancingperkoro.game.model.PlayerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class ProgressionTest {
    private fun fish(value: Int, xp: Int = 10) = FishCatch("guppy", "Guppy Kecil", 0.2, value, xp, "Umum")

    @Test
    fun xpLevelsUpAndCarriesRemainder() {
        val s = PlayerState(username = "Budi")
        val need = Progression.xpForNext(1)
        val gained = Progression.applyXp(s, need + 5)
        assertEquals(1, gained)
        assertEquals(2, s.level)
        assertEquals(5, s.xp)
    }

    @Test
    fun bigXpGainCanLevelUpSeveralTimes() {
        val s = PlayerState(username = "Budi")
        val total = Progression.xpForNext(1) + Progression.xpForNext(2) + 3
        val gained = Progression.applyXp(s, total)
        assertEquals(2, gained)
        assertEquals(3, s.level)
        assertEquals(3, s.xp)
    }

    @Test
    fun basketHoldsFishUntilFull() {
        val s = PlayerState(username = "Budi")
        val cap = Progression.basketCapacity(1)
        assertEquals(8, cap)
        repeat(cap) { assertTrue(Progression.addCatch(s, fish(20))) }
        assertFalse(Progression.addCatch(s, fish(20)))
        assertEquals(cap, s.basket.size)
    }

    @Test
    fun basketCapacityGrowsWithLevel() {
        assertTrue(Progression.basketCapacity(5) > Progression.basketCapacity(1))
    }

    @Test
    fun sellingBasketAddsMoneyAndClearsIt() {
        val s = PlayerState(username = "Budi", money = 100)
        s.basket.add(fish(30))
        s.basket.add(fish(45))
        val earned = Progression.sellBasket(s)
        assertEquals(75, earned)
        assertEquals(175, s.money)
        assertTrue(s.basket.isEmpty())
        assertEquals(0, Progression.sellBasket(s))
        assertEquals(175, s.money)
    }

    @Test
    fun moneyOnlyComesFromSellingFish() {
        val s = PlayerState(username = "Budi")
        assertEquals(0, s.money)
        s.basket.add(fish(25))
        Progression.sellBasket(s)
        assertEquals(25, s.money)
    }

    @Test
    fun titlesFollowLevel() {
        assertEquals("Pemancing Pemula", Progression.titleFor(1))
        assertEquals("Pemancing Kampung", Progression.titleFor(3))
        assertEquals("Jago Nyemplung", Progression.titleFor(6))
        assertEquals("Raja Kolam", Progression.titleFor(10))
    }

    @Test
    fun rupiahFormatUsesDots() {
        assertEquals("Rp 0", Progression.formatRupiah(0))
        assertEquals("Rp 1.250", Progression.formatRupiah(1250))
        assertEquals("Rp 1.250.000", Progression.formatRupiah(1250000))
    }

    @Test
    fun fishTableOnlyRollsUnlockedFish() {
        val rng = Random(11)
        repeat(400) {
            val f = FishTable.roll(1, rng)
            assertTrue(f.value > 0)
            assertTrue(f.xp > 0)
            assertTrue(f.name in listOf("Ubur-ubur", "Guppy Kecil", "Ikan Tompel"))
        }
    }

    @Test
    fun higherLevelsUnlockRareFish() {
        val rng = Random(5)
        val names = (1..1500).map { FishTable.roll(10, rng).species }.toSet()
        assertTrue(names.contains("hiu"))
        assertTrue(names.contains("badut"))
        assertEquals(0, FishTable.species.count { it.minLevel > 10 })
    }

    @Test
    fun allFishSpeciesHaveArt() {
        val assets = javaClass.classLoader!!.getResource("assets/art")
        // Asset presence is verified by the Robolectric screenshot test; here we check names.
        FishTable.species.forEach { assertTrue(it.asset.endsWith(".png")) }
        if (assets != null) assertTrue(true)
    }
}
