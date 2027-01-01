package com.mancingperkoro.game.game

import com.mancingperkoro.game.model.FishCatch
import com.mancingperkoro.game.model.PlayerState

/** Level, XP, basket and selling rules. Mirrored in server/src/game.js. */
object Progression {
    fun xpForNext(level: Int): Int = 60 + (level - 1) * 45

    fun titleFor(level: Int): String = when {
        level >= 10 -> "Raja Kolam"
        level >= 6 -> "Jago Nyemplung"
        level >= 3 -> "Pemancing Kampung"
        else -> "Pemancing Pemula"
    }

    fun basketCapacity(level: Int): Int = 8 + (level - 1) * 2

    /** Adds XP and returns how many levels the player gained. */
    fun applyXp(state: PlayerState, gained: Int): Int {
        state.xp += gained
        var levels = 0
        while (state.xp >= xpForNext(state.level)) {
            state.xp -= xpForNext(state.level)
            state.level += 1
            levels += 1
        }
        return levels
    }

    /** Returns false when the basket is full. */
    fun addCatch(state: PlayerState, fish: FishCatch): Boolean {
        if (state.basket.size >= basketCapacity(state.level)) return false
        state.basket.add(fish)
        return true
    }

    /** Sells every fish in the basket and returns the money earned. */
    fun sellBasket(state: PlayerState): Int {
        val total = state.basketValue()
        state.basket.clear()
        state.money += total
        return total
    }

    fun formatRupiah(amount: Int): String {
        val raw = amount.toString()
        val sb = StringBuilder()
        for ((i, c) in raw.withIndex()) {
            if (i > 0 && (raw.length - i) % 3 == 0) sb.append('.')
            sb.append(c)
        }
        return "Rp $sb"
    }
}
