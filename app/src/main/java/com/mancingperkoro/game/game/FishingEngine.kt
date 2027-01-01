package com.mancingperkoro.game.game

import com.mancingperkoro.game.model.FishCatch
import java.util.Random
import kotlin.math.min

enum class Phase { IDLE, CASTING, WAITING, BITE, REELING, CAUGHT, ESCAPED }

/**
 * Fishing state machine: cast -> wait -> bite -> reel. Pure logic, no Android types.
 *
 * CASTING  : short throw animation.
 * WAITING  : bobber floats, a fish may bite at any moment.
 * BITE     : short window to press the action button.
 * REELING  : tap fast to fill the bar before the fish escapes.
 * CAUGHT   : fish landed, waiting for the catch to be stored.
 * ESCAPED  : fish got away.
 */
class FishingEngine(private val rng: Random = Random()) {
    var phase: Phase = Phase.IDLE
        private set
    var phaseTime: Float = 0f
        private set
    var reelProgress: Float = 0f
        private set
    var failReason: String? = null
        private set
    var lastCatch: FishCatch? = null
        private set

    val isBusy: Boolean
        get() = phase == Phase.CASTING || phase == Phase.WAITING || phase == Phase.BITE || phase == Phase.REELING

    fun biteWindow(level: Int): Float = maxOf(0.95f, 1.65f - level * 0.04f)

    fun cast(level: Int): Boolean {
        if (isBusy) return false
        phase = Phase.CASTING
        phaseTime = CAST_TIME
        reelProgress = 0f
        failReason = null
        lastCatch = null
        waitTime = 1.5f + rng.nextFloat() * maxOf(1.2f, 3.4f - min(level, 10) * 0.08f)
        return true
    }

    private var waitTime: Float = 2f

    fun update(dt: Float, level: Int) {
        when (phase) {
            Phase.CASTING -> {
                phaseTime -= dt
                if (phaseTime <= 0f) {
                    phase = Phase.WAITING
                    phaseTime = waitTime
                }
            }
            Phase.WAITING -> {
                phaseTime -= dt
                if (phaseTime <= 0f) {
                    phase = Phase.BITE
                    phaseTime = biteWindow(level)
                }
            }
            Phase.BITE -> {
                phaseTime -= dt
                if (phaseTime <= 0f) fail("Ikan nya lepas, bro. Sabar ya, coba lempar lagi.")
            }
            Phase.REELING -> {
                reelProgress -= dt * REEL_DRAIN
                if (reelProgress <= 0f) fail("Wah, ikannya kabur! Tariknya kurang cepet.")
                else if (reelProgress > 1f) reelProgress = 1f
            }
            else -> Unit
        }
    }

    /** Action button pressed. Returns true when the press did something. */
    fun action(): Boolean {
        return when (phase) {
            Phase.BITE -> {
                phase = Phase.REELING
                reelProgress = 0.28f
                phaseTime = 0f
                true
            }
            Phase.REELING -> {
                reelProgress = min(1f, reelProgress + REEL_TAP)
                if (reelProgress >= 1f) {
                    phase = Phase.CAUGHT
                    reelProgress = 1f
                }
                true
            }
            else -> false
        }
    }

    fun markCatch(fish: FishCatch) {
        lastCatch = fish
    }

    fun reset() {
        if (isBusy) return
        phase = Phase.IDLE
        phaseTime = 0f
        reelProgress = 0f
        lastCatch = null
    }

    private fun fail(reason: String) {
        phase = Phase.ESCAPED
        failReason = reason
        reelProgress = 0f
        phaseTime = 0f
    }

    companion object {
        const val CAST_TIME = 0.45f
        const val REEL_TAP = 0.14f
        const val REEL_DRAIN = 0.34f
    }
}
