package com.example.bg_offline.model

/**
 * Static world props. Some block movement and bullets (trees, rocks, houses,
 * buildings), water blocks movement only, bushes are pure cover (hidden places)
 * and explosive barrels detonate when destroyed.
 */
class Obstacle(
    val kind: Kind,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
) {
    enum class Kind { TREE, ROCK, HOUSE, BUILDING, WATER, BUSH, BARREL, ROAD }

    var hp = when (kind) {
        Kind.BARREL -> 35f
        else -> 0f
    }
    var destroyed = false

    val blocksMovement: Boolean get() = when (kind) {
        Kind.TREE, Kind.ROCK, Kind.HOUSE, Kind.BUILDING, Kind.WATER -> true
        Kind.BARREL -> !destroyed
        else -> false
    }

    val blocksBullets: Boolean get() = when (kind) {
        Kind.TREE, Kind.ROCK, Kind.HOUSE, Kind.BUILDING -> true
        Kind.BARREL -> !destroyed
        else -> false
    }

    /** Bushes hide entities visually and break line-of-sight for AI. */
    val concealing: Boolean get() = kind == Kind.BUSH

    val left get() = x
    val top get() = y
    val right get() = x + w
    val bottom get() = y + h
    val cx get() = x + w / 2f
    val cy get() = y + h / 2f

    fun contains(px: Float, py: Float): Boolean =
        px >= left && px <= right && py >= top && py <= bottom
}
