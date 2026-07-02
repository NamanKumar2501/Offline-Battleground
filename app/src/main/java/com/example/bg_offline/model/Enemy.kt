package com.example.bg_offline.model

import com.example.bg_offline.engine.GameConfig

/**
 * AI-controlled opponent. Holds combat state plus the finite-state-machine
 * fields the [com.example.bg_offline.ai.EnemyBrain] reads and writes.
 */
class Enemy(var x: Float, var y: Float, val id: Int) {

    enum class State { PATROL, CHASE, ATTACK, SEARCH, HIDE }

    var hp = GameConfig.ENEMY_MAX_HP
    var alive = true
    var facing = 0f

    val weapon = Weapon(WeaponType.ASSAULT_RIFLE)

    var state = State.PATROL

    // Movement target the steering uses.
    var targetX = x
    var targetY = y

    // Last place the player was seen — used to keep searching after losing LOS.
    var lastSeenX = 0f
    var lastSeenY = 0f
    var searchTimer = 0f
    var repositionTimer = 0f
    var voiceTimer = 0f

    // Animation / feedback.
    var walkPhase = 0f
    var muzzleFlash = 0f
    var hitFlash = 0f
    var deathTimer = 0f
    var moving = false

    /** Returns true if this hit killed the enemy. */
    fun applyDamage(amount: Float): Boolean {
        if (!alive) return false
        hitFlash = 0.18f
        hp -= amount
        // Getting shot makes an unaware enemy investigate.
        if (state == State.PATROL) state = State.SEARCH
        if (hp <= 0f) {
            hp = 0f
            alive = false
            deathTimer = 0.9f
            return true
        }
        return false
    }
}
