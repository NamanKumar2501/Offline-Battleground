package com.example.bg_offline.model

import com.example.bg_offline.engine.GameConfig

/**
 * The single human-controlled character. Holds health/armor, the weapon
 * inventory and lightweight animation state used by the renderer.
 */
class Player(var x: Float, var y: Float) {

    var hp = GameConfig.PLAYER_MAX_HP
    var armor = 0f
    var facing = 0f                 // radians, where the player looks/aims
    var alive = true

    // Inventory: all four weapons, switchable at any time.
    val weapons = WeaponType.LOADOUT.map { Weapon(it) }.toMutableList()
    var currentIndex = 0
    val weapon get() = weapons[currentIndex]

    // ---- Animation / feedback state (read by the renderer) ----
    var moving = false
    var sprinting = false
    var walkPhase = 0f              // drives leg/recoil bobbing
    var muzzleFlash = 0f           // counts down after each shot
    var hitFlash = 0f             // red flash when taking damage
    var deathTimer = 0f          // plays the death animation
    var jumpTimer = 0f          // small hop arc

    // ---- Run stats ----
    var kills = 0
    var headshots = 0
    var shotsFired = 0
    var shotsHit = 0

    fun switchTo(index: Int) {
        if (index in weapons.indices) currentIndex = index
    }

    fun nextWeapon() {
        currentIndex = (currentIndex + 1) % weapons.size
    }

    /** Returns true if the hit was lethal. Armor soaks a portion of damage. */
    fun applyDamage(amount: Float): Boolean {
        if (!alive) return false
        hitFlash = 0.25f
        var dmg = amount
        if (armor > 0f) {
            val absorbed = minOf(armor, dmg * 0.5f)
            armor -= absorbed
            dmg -= absorbed
        }
        hp -= dmg
        if (hp <= 0f) {
            hp = 0f
            alive = false
            deathTimer = 1.2f
            return true
        }
        return false
    }

    fun heal(amount: Float) {
        hp = (hp + amount).coerceAtMost(GameConfig.PLAYER_MAX_HP)
    }

    fun addArmor(amount: Float) {
        armor = (armor + amount).coerceAtMost(GameConfig.PLAYER_MAX_ARMOR)
    }

    val accuracy: Float
        get() = if (shotsFired == 0) 0f else shotsHit.toFloat() / shotsFired
}
