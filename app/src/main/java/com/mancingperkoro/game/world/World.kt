package com.mancingperkoro.game.world

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Static geometry of the Perkoro fishing spot, in world units.
 * The view squashes world Y to get the classic angled 2.5D look.
 */
object World {
    const val WIDTH = 1700f
    const val HEIGHT = 1300f

    const val POND_CX = 850f
    const val POND_CY = 560f
    const val POND_RX = 560f
    const val POND_RY = 300f

    // Wooden dock that reaches from the south shore into the pond.
    const val DOCK_X0 = 786f
    const val DOCK_X1 = 914f
    const val DOCK_Y0 = 590f
    const val DOCK_Y1 = 1000f

    // Where the bobber lands.
    const val BOB_X = 850f
    const val BOB_Y = 425f

    const val SPAWN_X = 850f
    const val SPAWN_Y = 1055f

    // Walking limits.
    private const val MIN_X = 80f
    private const val MAX_X = WIDTH - 80f
    private const val MIN_Y = 310f
    private const val MAX_Y = HEIGHT - 70f

    fun pondRatio(x: Float, y: Float): Float {
        val nx = (x - POND_CX) / POND_RX
        val ny = (y - POND_CY) / POND_RY
        return sqrt(nx * nx + ny * ny)
    }

    fun inPond(x: Float, y: Float, pad: Float = 0f): Boolean {
        val nx = (x - POND_CX) / (POND_RX + pad)
        val ny = (y - POND_CY) / (POND_RY + pad)
        return nx * nx + ny * ny < 1f
    }

    fun onDock(x: Float, y: Float): Boolean =
        x >= DOCK_X0 + 14f && x <= DOCK_X1 - 14f && y >= DOCK_Y0 && y <= DOCK_Y1

    fun isWalkable(x: Float, y: Float): Boolean {
        if (x < MIN_X || x > MAX_X || y < MIN_Y || y > MAX_Y) return false
        if (onDock(x, y)) return true
        return !inPond(x, y, pad = 14f)
    }

    /** Tries to move by (dx, dy) and slides along obstacles. */
    fun moved(x: Float, y: Float, dx: Float, dy: Float): Pair<Float, Float> {
        val nx = x + dx
        val ny = y + dy
        if (isWalkable(nx, ny)) return nx to ny
        if (isWalkable(nx, y)) return nx to y
        if (isWalkable(x, ny)) return x to ny
        return x to y
    }

    /** True when the player is close enough to cast a line. */
    fun canCastFrom(x: Float, y: Float): Boolean {
        if (onDock(x, y)) return true
        val edge = abs(pondRatio(x, y) - 1f) * minOf(POND_RX, POND_RY)
        return edge < 95f
    }
}
