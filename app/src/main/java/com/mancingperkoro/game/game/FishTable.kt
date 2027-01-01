package com.mancingperkoro.game.game

import com.mancingperkoro.game.model.FishCatch
import java.util.Random
import kotlin.math.max

data class FishSpecies(
    val id: String,
    val name: String,
    val asset: String,
    val minLevel: Int,
    val weight: Int,
    val minKg: Double,
    val maxKg: Double,
    val minPrice: Int,
    val maxPrice: Int,
    val xp: Int,
    val rarity: String
)

/** Fish available in the Perkoro pond. Mirrored in server/src/game.js. */
object FishTable {
    val species: List<FishSpecies> = listOf(
        FishSpecies("ubur", "Ubur-ubur", "fish_ubur.png", 1, 10, 0.2, 0.9, 6, 12, 5, "Umum"),
        FishSpecies("guppy", "Guppy Kecil", "fish_guppy.png", 1, 30, 0.05, 0.25, 14, 22, 8, "Umum"),
        FishSpecies("tompel", "Ikan Tompel", "fish_tompel.png", 1, 26, 0.3, 0.9, 26, 40, 14, "Umum"),
        FishSpecies("merah", "Ikan Merah", "fish_merah.png", 2, 16, 0.4, 1.2, 42, 64, 20, "Umum"),
        FishSpecies("cendro", "Ikan Cendro", "fish_cendro.png", 3, 10, 0.5, 1.4, 58, 84, 26, "Umum"),
        FishSpecies("badut", "Ikan Badut", "fish_badut.png", 4, 6, 0.6, 1.6, 90, 130, 40, "Langka"),
        FishSpecies("todak", "Ikan Todak", "fish_todak.png", 6, 3, 2.0, 6.5, 180, 260, 75, "Langka"),
        FishSpecies("gabus", "Ikan Gabus Galak", "fish_gabus.png", 8, 2, 2.5, 7.5, 240, 340, 95, "Langka"),
        FishSpecies("hiu", "Hiu Kolam Perkoro", "fish_hiu.png", 10, 1, 8.0, 22.0, 500, 820, 160, "Legendaris")
    )

    fun assetFor(speciesId: String): String =
        species.firstOrNull { it.id == speciesId }?.asset ?: "fish_guppy.png"

    fun roll(level: Int, rng: Random): FishCatch {
        val pool = species.filter { it.minLevel <= level }
        val weights = pool.map { it.weight * (1f + max(0, level - it.minLevel) * 0.05f) }
        val total = weights.sum()
        var pick = rng.nextFloat() * total
        var chosen = pool.last()
        for (i in pool.indices) {
            pick -= weights[i]
            if (pick <= 0f) {
                chosen = pool[i]
                break
            }
        }
        val weightKg = chosen.minKg + rng.nextDouble() * (chosen.maxKg - chosen.minKg)
        val value = chosen.minPrice + rng.nextInt(chosen.maxPrice - chosen.minPrice + 1)
        return FishCatch(
            species = chosen.id,
            name = chosen.name,
            weightKg = Math.round(weightKg * 100.0) / 100.0,
            value = value,
            xp = chosen.xp,
            rarity = chosen.rarity
        )
    }
}
